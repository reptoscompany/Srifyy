package fr.spotifeur.presentation.components.subcomps

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import coil.size.Size
import fr.spotifeur.data.model.Song
import fr.spotifeur.utils.formatDuration
import fr.spotifeur.presentation.components.AutoScrollingText
import fr.spotifeur.presentation.components.ShimmerBox
import androidx.compose.ui.res.stringResource
import fr.spotifeur.R
import fr.spotifeur.presentation.components.SmartImage
import fr.spotifeur.presentation.components.TrackDownloadIndicator
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShimmerBox
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.LocalGlassMotion

/** Resolves the audio quality to show on a row; returns null while the setting is off. */
val LocalTrackQuality = androidx.compose.runtime.staticCompositionLocalOf<(Song) -> String?> { { null } }

@Immutable
private data class EnhancedSongAnimationTarget(
    val isHighlighted: Boolean = false,
    val isSelected: Boolean = false
)

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
}

/**
 * Enhanced song list item with multi-selection support.
 * 
 * @param song The song to display
 * @param isPlaying Whether this song is currently playing
 * @param isCurrentSong Whether this is the current song in the queue (may be paused)
 * @param isLoading Whether to show loading shimmer state
 * @param showAlbumArt Whether to show the album art
 * @param albumArtSize Size of the album art thumbnail when shown
 * @param customShape Optional custom shape for the surface
 * @param isSelected Whether this item is selected in multi-selection mode
 * @param isSelectionMode Whether multi-selection mode is active
 * @param onLongPress Callback for long press gesture; without one, a long press opens the ⋮ menu
 * @param onMoreOptionsClick Callback for more options button
 * @param onClick Callback for tap gesture
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancedSongListItem(
    modifier: Modifier = Modifier,
    song: Song,
    isPlaying: Boolean,
    isCurrentSong: Boolean = false,
    isLoading: Boolean = false,
    showAlbumArt: Boolean = true,
    albumArtSize: Dp = 50.dp,
    customShape: androidx.compose.ui.graphics.Shape? = null,
    containerColorOverride: Color? = null,
    isSelected: Boolean = false,
    selectionIndex: Int? = null,
    isSelectionMode: Boolean = false,
    showMoreOptionsButton: Boolean = true,
    /** Shows where the track comes from, when the source badges setting is on. */
    showSourceBadge: Boolean = false,
    /** Allows the swipe action "Remove from playlist" on this row. */
    onSwipeRemove: (() -> Unit)? = null,
    swipeEnabled: Boolean = true,
    /** Replaces the artist line, such as a play count on an artist page. */
    supportingText: String? = null,
    trackNumber: Int? = null,
    showDuration: Boolean = false,
    useGlass: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onMoreOptionsClick: (Song) -> Unit,
    onClick: () -> Unit
) {
    val longPress: () -> Unit = onLongPress ?: { onMoreOptionsClick(song) }
    val compact = fr.spotifeur.presentation.components.LocalCompactLists.current
    val albumArtSize = if (compact && albumArtSize == 50.dp) 38.dp else albumArtSize
    val rowPadding = if (compact) 6.dp else 12.dp
    val albumArtTargetSizePx = with(LocalDensity.current) { albumArtSize.roundToPx() }
    val motion = LocalGlassMotion.current
    val isHighlighted = isCurrentSong && !isLoading
    val transition = updateTransition(
        targetState = EnhancedSongAnimationTarget(
            isHighlighted = isHighlighted,
            isSelected = isSelected
        ),
        label = "EnhancedSongListItemTransition"
    )

    // Share one transition across the item and derive the visual properties from a
    // couple of progress values instead of animating each color/radius independently.
    val highlightProgress by transition.animateFloat(
        transitionSpec = { motion.spec(GlassMotionSpecs.StandardFloat) },
        label = "highlightProgress"
    ) { state ->
        if (state.isHighlighted) 1f else 0f
    }
    val selectionVisualProgress by transition.animateFloat(
        transitionSpec = { motion.spec(GlassMotionSpecs.FastFloat) },
        label = "selectionVisualProgress"
    ) { state ->
        if (state.isSelected) 1f else 0f
    }
    val selectionScaleProgress by transition.animateFloat(
        transitionSpec = { motion.spec(GlassMotionSprings.snappy()) },
        label = "selectionScaleProgress"
    ) { state ->
        if (state.isSelected) 1f else 0f
    }

    val animatedCornerRadius = lerpDp(if (compact) 16.dp else 22.dp, 50.dp, highlightProgress)
    val animatedAlbumCornerRadius = lerpDp(10.dp, 50.dp, highlightProgress)
    val selectionScale = lerpFloat(1f, 0.98f, selectionScaleProgress)
    val selectionBorderWidth = lerpDp(0.dp, 2.5.dp, selectionVisualProgress)

    val surfaceShape = remember(animatedCornerRadius, customShape, isHighlighted) {
        if (customShape != null && !isHighlighted) {
            customShape
        } else {
            RoundedCornerShape(animatedCornerRadius)
        }
    }

    val albumShape = remember(animatedAlbumCornerRadius) {
        RoundedCornerShape(animatedAlbumCornerRadius)
    }

    val colors = MaterialTheme.colorScheme
    val baseContainerColor = containerColorOverride ?: if (useGlass) GlassTokens.FillSubtle else colors.surfaceContainerLow
    // The playing row is the accent itself, light on a dark page and dark on a light one.
    val playbackContainerColor = lerpColor(
        baseContainerColor,
        if (useGlass) GlassTokens.FillAccent else colors.primary,
        highlightProgress
    )
    val containerColor = lerpColor(
        playbackContainerColor,
        if (useGlass) GlassTokens.FillElevated else colors.secondaryContainer,
        selectionVisualProgress
    )

    val baseContentColor = if (useGlass) GlassTokens.TextPrimary else colors.onSurface
    val playbackContentColor = lerpColor(
        baseContentColor,
        if (useGlass) GlassTokens.TextPrimary else colors.onPrimary,
        highlightProgress
    )
    val contentColor = lerpColor(
        playbackContentColor,
        if (useGlass) GlassTokens.TextPrimary else colors.onSecondaryContainer,
        selectionVisualProgress
    )

    val selectionBorderColor = lerpColor(
        if (useGlass) GlassTokens.VioletPrimary.copy(alpha = 0f) else colors.primary.copy(alpha = 0f),
        if (useGlass) GlassTokens.VioletPrimary else colors.primary,
        selectionVisualProgress
    )
    val mvContainerColor = lerpColor(
        if (useGlass) GlassTokens.TextPrimary else colors.onSurface,
        if (useGlass) GlassTokens.TextPrimary else colors.primary,
        highlightProgress
    )
    val mvContentColor = lerpColor(
        if (useGlass) GlassTokens.FillPill else colors.surfaceContainerHigh,
        if (useGlass) GlassTokens.VioletPrimary.copy(alpha = 0.28f) else colors.onPrimary,
        highlightProgress
    )
    val selectionOverlayColor = lerpColor(
        Color.Transparent,
        (if (useGlass) GlassTokens.VioletPrimary else colors.primary).copy(alpha = 0.7f),
        selectionVisualProgress
    )
    val selectionOverlayContentColor = lerpColor(
        Color.Transparent,
        if (useGlass) GlassTokens.TextOnAccent else colors.onPrimary,
        selectionVisualProgress
    )
    val showSelectionDecoration = selectionVisualProgress > 0.001f

    if (isLoading) {
        // Shimmer Placeholder Layout
        val shimmerSurface: @Composable (@Composable () -> Unit) -> Unit = { innerContent ->
            if (useGlass) {
                GlassSurface(
                    modifier = modifier
                        .fillMaxWidth()
                        .clip(surfaceShape),
                    shape = surfaceShape,
                    tier = GlassTier.Subtle,
                    includeSheen = false,
                ) { innerContent() }
            } else {
                Surface(
                    modifier = modifier
                        .fillMaxWidth()
                        .clip(surfaceShape),
                    shape = surfaceShape,
                    color = containerColorOverride ?: colors.surfaceContainerLow,
                ) { innerContent() }
            }
        }
        shimmerSurface {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = rowPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (trackNumber != null) {
                    Text(
                        text = trackNumber.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isHighlighted) {
                            if (useGlass) GlassTokens.VioletHighlight else contentColor
                        } else {
                            if (useGlass) GlassTokens.TextSecondary else contentColor.copy(alpha = 0.65f)
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(if (compact) 24.dp else 28.dp),
                    )
                    Spacer(modifier = Modifier.width(if (compact) 8.dp else 10.dp))
                }
                if (showAlbumArt) {
                    if (useGlass) {
                        GlassShimmerBox(
                            modifier = Modifier.size(albumArtSize),
                            shape = CircleShape,
                        )
                    } else {
                        ShimmerBox(
                            modifier = Modifier
                                .size(albumArtSize)
                                .clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (showAlbumArt) 0.dp else 4.dp)
                ) {
                    if (useGlass) {
                        GlassShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(20.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        GlassShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .height(16.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        GlassShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.3f)
                                .height(16.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                    } else {
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.3f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                if (useGlass) {
                    GlassShimmerBox(
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                    )
                } else {
                    ShimmerBox(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    } else {
        // Actual Song Item Layout
        fr.spotifeur.presentation.components.TrackSwipeBox(song, surfaceShape, modifier.fillMaxWidth(),
            enabled = swipeEnabled && !isSelectionMode, onRemove = onSwipeRemove) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .scale(selectionScale)
                .clip(surfaceShape)
                .then(
                    if (showSelectionDecoration) {
                        Modifier.border(
                            width = selectionBorderWidth,
                            color = selectionBorderColor,
                            shape = surfaceShape
                        )
                    } else if (useGlass) {
                        Modifier.border(
                            width = if (isHighlighted) 1.25.dp else 0.75.dp,
                            brush = if (isHighlighted) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                            shape = surfaceShape
                        )
                    } else {
                        Modifier
                    }
                )
                .pointerInput(isSelectionMode) {
                    detectTapGestures(
                        onTap = { 
                            if (isSelectionMode) {
                                // In selection mode, tap toggles selection
                                longPress()
                            } else {
                                onClick() 
                            }
                        },
                        onLongPress = {
                            longPress()
                        }
                    )
                },
            shape = surfaceShape,
            color = containerColor,
            contentColor = contentColor,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = rowPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (trackNumber != null) {
                    Text(
                        text = trackNumber.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isHighlighted) {
                            if (useGlass) GlassTokens.VioletHighlight else contentColor
                        } else {
                            if (useGlass) GlassTokens.TextSecondary else contentColor.copy(alpha = 0.65f)
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(if (compact) 24.dp else 28.dp),
                    )
                    Spacer(modifier = Modifier.width(if (compact) 8.dp else 10.dp))
                }
                if (showAlbumArt) {
                    Box(
                        modifier = Modifier
                            .size(albumArtSize)
                            .background(
                                if (useGlass) GlassTokens.CharcoalSurface else MaterialTheme.colorScheme.surfaceVariant,
                                albumShape
                            )
                    ) {
                        SmartImage(
                            model = song.albumArtUriString,
                            contentDescription = song.title,
                            shape = albumShape,
                            targetSize = Size(albumArtTargetSizePx, albumArtTargetSizePx),
                            modifier = Modifier.fillMaxSize()
                        )
                        
                        // Selection check overlay on album art
                        if (showSelectionDecoration) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        color = selectionOverlayColor,
                                        shape = albumShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectionIndex != null && selectionIndex >= 0) {
                                    Text(
                                        text = selectionIndex.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = selectionOverlayContentColor
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = stringResource(R.string.common_selected),
                                        tint = selectionOverlayContentColor,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(if (compact) 12.dp else 14.dp))
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                ) {
                    if (isHighlighted && !isSelectionMode) {
                        AutoScrollingText(
                            text = song.title,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = contentColor
                            ),
                            gradientEdgeColor = if (useGlass) GlassTokens.CharcoalDeep else containerColor,
                        )

                    } else {
                        Text(
                            text = song.title,
                            style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            color = contentColor,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(if (compact) 1.dp else 4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val secondaryTextColor = if (useGlass) GlassTokens.TextSecondary else contentColor.copy(alpha = 0.7f)
                        if (showSourceBadge && fr.spotifeur.presentation.components.LocalSourceBadges.current) {
                            fr.spotifeur.presentation.components.SourceBadge(song.source, Modifier.padding(end = 6.dp), secondaryTextColor)
                        }
                        TrackDownloadIndicator(song.id, song.title, useGlass = useGlass)
                        Text(
                            text = supportingText ?: LocalTrackQuality.current(song)?.let { "${song.displayArtist} · $it" } ?: song.displayArtist,
                            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            color = secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                val showPlayingIndicator = isCurrentSong && !isSelectionMode
                val showTrailingAction = showMoreOptionsButton && !isSelectionMode
                val durationLabel = if (showDuration && song.duration > 0L) formatDuration(song.duration) else null

                if (showPlayingIndicator) {
                     PlayingEqIcon(
                         modifier = Modifier
                             .padding(start = 8.dp)
                             .size(width = 18.dp, height = 16.dp),
                         color = if (useGlass) GlassTokens.VioletHighlight else contentColor,
                         isPlaying = isPlaying
                     )
                }

                if (durationLabel != null) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (useGlass) GlassTokens.TextSecondary else contentColor.copy(alpha = 0.68f),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                if (showPlayingIndicator || showTrailingAction || durationLabel != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                }

                if (showTrailingAction) {
                    FilledIconButton(
                        onClick = { onMoreOptionsClick(song) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = mvContentColor,
                            contentColor = mvContainerColor
                        ),
                        modifier = Modifier
                            .size(36.dp)
                            .padding(end = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.common_more_options_for, song.title),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
        }
    }
}
