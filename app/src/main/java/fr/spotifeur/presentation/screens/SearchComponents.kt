package fr.spotifeur.presentation.screens

import fr.spotifeur.presentation.components.SmartImageListTargetSize
import fr.spotifeur.utils.formatSongCount
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import fr.spotifeur.presentation.components.label
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImagePainter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassEmptyState
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSpacing
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTonalButton
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DockedSearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.util.Log
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusModifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import androidx.compose.ui.res.stringResource
import fr.spotifeur.data.model.SearchFilterType
import fr.spotifeur.presentation.components.AutoScrollingText
import fr.spotifeur.R
import fr.spotifeur.data.model.Song
import fr.spotifeur.data.model.Album
import fr.spotifeur.data.model.Artist
import fr.spotifeur.data.model.Playlist
import fr.spotifeur.ui.theme.GoogleSansRounded
import fr.spotifeur.ui.theme.LocalSpotifeurDarkTheme
import fr.spotifeur.presentation.viewmodel.ColorSchemePair
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.presentation.components.SmartImage
import fr.spotifeur.presentation.components.ShimmerBox
import fr.spotifeur.presentation.components.AutoScrollingTextOnDemand
import fr.spotifeur.presentation.components.subcomps.AutoSizingTextToFill
import fr.spotifeur.presentation.components.subcomps.TightWrapText
import fr.spotifeur.presentation.components.MiniPlayerHeight
import fr.spotifeur.utils.formatDuration
import fr.spotifeur.ui.theme.ExpTitleTypography

@Composable
fun SearchResultSectionHeader(title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Text(
            text = title,
            style = GlassTypography.sectionTitle,
            color = GlassTokens.TextPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(GlassTokens.SubtleBorderBrush)
        )
    }
}

@Composable
fun EmptySearchResults(searchQuery: String, @Suppress("UNUSED_PARAMETER") colorScheme: ColorScheme) {
    GlassEmptyState(
        title = if (searchQuery.isNotBlank()) {
            stringResource(R.string.search_no_results_for_query, searchQuery)
        } else {
            stringResource(R.string.search_nothing_found)
        },
        subtitle = stringResource(R.string.search_try_different_or_filters),
        icon = Icons.Rounded.Search,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchResultAlbumItem(
    album: Album,
    onOpenClick: () -> Unit,
    onPlayClick: () -> Unit,
    isSelected: Boolean = false,
    selectionIndex: Int? = null,
    isSelectionMode: Boolean = false,
    onLongPress: () -> Unit = {},
    onSelectionToggle: () -> Unit = {}
) {
    val motion = LocalGlassMotion.current
    val itemShape = GlassShapes.md
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.98f else 1f,
        animationSpec = motion.spec(GlassMotionSprings.snappy()),
        label = "albumSelectionScale"
    )

    GlassCard(
        onClick = {
            if (isSelectionMode) {
                onSelectionToggle()
            } else {
                onOpenClick()
            }
        },
        onLongClick = onLongPress,
        modifier = Modifier
            .fillMaxWidth()
            .scale(selectionScale),
        shape = itemShape,
        tier = if (isSelected) GlassTier.Accent else GlassTier.Subtle,
        borderWidth = if (isSelected) 1.5.dp else 1.dp,
        borderBrush = if (isSelected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmartImage(
                    model = album.albumArtUriString,
                    contentDescription = stringResource(R.string.common_album_art_for_title, album.title),
                    targetSize = SmartImageListTargetSize,
                    shape = GlassShapes.sm,
                    modifier = Modifier
                        .size(56.dp)
                        .border(0.75.dp, GlassTokens.SubtleBorderBrush, GlassShapes.sm)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = album.title,
                        style = GlassTypography.cardTitle,
                        color = GlassTokens.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = album.artist,
                        style = GlassTypography.cardSubtitle,
                        color = GlassTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                val playAlbumCd = stringResource(R.string.common_play_album)
                GlassCircleIconButton(
                    onClick = onPlayClick,
                    contentDescription = playAlbumCd,
                    size = 40.dp,
                    tier = GlassTier.Accent,
                    borderBrush = GlassTokens.VioletBorderBrush,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            AnimatedVisibility(
                visible = isSelectionMode && isSelected,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                    scaleIn(initialScale = 0.8f, animationSpec = motion.spec(GlassMotionSprings.snappy())),
                exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                    scaleOut(targetScale = 0.8f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(
                            color = GlassTokens.VioletPrimary,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = selectionIndex?.toString() ?: "✓",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlassTokens.TextOnAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchResultArtistItem(
    artist: Artist,
    onOpenClick: () -> Unit,
    onPlayClick: () -> Unit,
    onLongPress: () -> Unit = {},
) {
    GlassCard(
        onClick = onOpenClick,
        onLongClick = onLongPress,
        modifier = Modifier.fillMaxWidth(),
        shape = GlassShapes.md,
        tier = GlassTier.Subtle,
        borderBrush = GlassTokens.SubtleBorderBrush,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!artist.effectiveImageUrl.isNullOrBlank()) {
                SmartImage(
                    model = artist.effectiveImageUrl,
                    contentDescription = artist.name,
                    targetSize = SmartImageListTargetSize,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(56.dp)
                        .border(0.75.dp, GlassTokens.SubtleBorderBrush, CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(GlassTokens.FillAccent, CircleShape)
                        .border(0.75.dp, GlassTokens.VioletBorderBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_artist_24),
                        contentDescription = stringResource(R.string.common_artist),
                        modifier = Modifier.size(28.dp),
                        tint = GlassTokens.VioletHighlight
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = GlassTypography.cardTitle,
                    color = GlassTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.common_artist),
                    style = GlassTypography.cardSubtitle,
                    color = GlassTokens.TextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            GlassCircleIconButton(
                onClick = onPlayClick,
                contentDescription = artist.name,
                size = 40.dp,
                tier = GlassTier.Accent,
                borderBrush = GlassTokens.VioletBorderBrush,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = GlassTokens.TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchResultPlaylistItem(
    playlist: Playlist,
    onOpenClick: () -> Unit,
    onPlayClick: () -> Unit,
    isSelected: Boolean = false,
    selectionIndex: Int? = null,
    isSelectionMode: Boolean = false,
    onLongPress: () -> Unit = {},
    onSelectionToggle: () -> Unit = {}
) {
    val motion = LocalGlassMotion.current
    val itemShape = GlassShapes.md
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.98f else 1f,
        animationSpec = motion.spec(GlassMotionSprings.snappy()),
        label = "playlistSelectionScale"
    )

    GlassCard(
        onClick = {
            if (isSelectionMode) {
                onSelectionToggle()
            } else {
                onOpenClick()
            }
        },
        onLongClick = onLongPress,
        modifier = Modifier
            .fillMaxWidth()
            .scale(selectionScale),
        shape = itemShape,
        tier = if (isSelected) GlassTier.Accent else GlassTier.Subtle,
        borderWidth = if (isSelected) 1.5.dp else 1.dp,
        borderBrush = if (isSelected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmartImage(
                    model = playlist.coverImageUri,
                    contentDescription = null,
                    shape = GlassShapes.sm,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .border(0.75.dp, GlassTokens.SubtleBorderBrush, GlassShapes.sm)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = GlassTypography.cardTitle,
                        color = GlassTokens.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = playlist.description.ifBlank { stringResource(R.string.search_history_kind_playlist) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = GlassTypography.cardSubtitle,
                        color = GlassTokens.TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                GlassCircleIconButton(
                    onClick = onPlayClick,
                    contentDescription = playlist.name,
                    size = 40.dp,
                    tier = GlassTier.Accent,
                    borderBrush = GlassTokens.VioletBorderBrush,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            AnimatedVisibility(
                visible = isSelectionMode && isSelected,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                    scaleIn(initialScale = 0.8f, animationSpec = motion.spec(GlassMotionSprings.snappy())),
                exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                    scaleOut(targetScale = 0.8f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(
                            color = GlassTokens.VioletPrimary,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = selectionIndex?.toString() ?: "✓",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlassTokens.TextOnAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun SearchFilterChip(
    filterType: SearchFilterType,
    currentFilter: SearchFilterType,
    onSelect: (SearchFilterType) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = filterType == currentFilter
    val motion = LocalGlassMotion.current
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val chipTextColor by animateColorAsState(
        targetValue = if (selected) GlassTokens.TextPrimary else GlassTokens.TextSecondary,
        animationSpec = motion.spec(GlassMotionSpecs.FastColor),
        label = "searchFilterText_${filterType.name}",
    )

    val labelResId = when (filterType) {
        SearchFilterType.ALL -> R.string.common_all
        SearchFilterType.SONGS -> R.string.library_tab_songs
        SearchFilterType.ALBUMS -> R.string.library_tab_albums
        SearchFilterType.ARTISTS -> R.string.library_tab_artists
        SearchFilterType.PLAYLISTS -> R.string.library_tab_playlists
    }

    GlassSurface(
        modifier = modifier
            .glassPressScale(interaction)
            .clip(GlassShapes.pill)
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) { onSelect(filterType) },
        shape = GlassShapes.pill,
        tier = if (selected) GlassTier.Accent else GlassTier.Subtle,
        borderWidth = if (selected) 1.dp else 0.75.dp,
        borderBrush = if (selected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
        includeSheen = selected,
        animateFill = true,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                    expandHorizontally(animationSpec = motion.spec(GlassMotionSprings.snappy())),
                exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                    shrinkHorizontally(animationSpec = motion.spec(GlassMotionSprings.snappy())),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.common_selected),
                    tint = GlassTokens.VioletHighlight,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = stringResource(labelResId),
                style = GlassTypography.chipLabel,
                color = chipTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * What was opened or played from search, with its picture, kind and a button to remove it.
 * A tap leaves the entry where it is. The current track ([playingTrackId]) is highlighted like
 * the playing row of the track lists, the entry last tapped ([selectedKey], see [historyKey])
 * with the selected colours. A swipe to the right runs [swipeAction] of the entry, if any.
 */
@Composable
fun SearchResultHistoryList(
    items: List<Music>,
    selectedKey: String?,
    playingTrackId: String?,
    savedIds: Set<String>,
    swipeAction: (Music) -> fr.spotifeur.presentation.components.TrackSwipeAction?,
    onOpen: (Music) -> Unit,
    onSwipe: (Music, fr.spotifeur.presentation.components.TrackSwipeAction) -> Unit,
    onDelete: (Music) -> Unit,
    onClearAll: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.search_recent_searches),
                style = GlassTypography.sectionTitle,
                color = GlassTokens.TextPrimary
            )
            GlassTonalButton(
                onClick = onClearAll,
                modifier = Modifier.height(36.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            ) {
                Text(
                    text = stringResource(R.string.search_action_clear_all),
                    style = GlassTypography.chipLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val motion = LocalGlassMotion.current
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding),
        ) {
            items(items, key = { "history_${historyKey(it)}" }, contentType = { "search_history" }) { item ->
                val playing = item.kind == MusicKind.Track && item.id == playingTrackId
                val selected = playing || historyKey(item) == selectedKey
                // Opaque even when not highlighted: a swipe slides the row over the action behind it.
                val container by animateColorAsState(
                    targetValue = when {
                        playing -> Color(0xFF281A4B)
                        selected -> Color(0xFF1F1638)
                        else -> GlassTokens.CharcoalDeep
                    },
                    animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                    label = "historyContainer",
                )
                val action = swipeAction(item)
                val actionLabel = action?.let {
                    if (it == fr.spotifeur.presentation.components.TrackSwipeAction.LIKE && item.kind != MusicKind.Track) {
                        stringResource(if (item.id in savedIds) R.string.saved_remove else R.string.saved_add)
                    } else it.label()
                }
                val shape = GlassShapes.md
                val rowInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                fr.spotifeur.presentation.components.SwipeActionBox(
                    right = action,
                    left = null,
                    shape = shape,
                    modifier = Modifier.fillMaxWidth().glassPressScale(rowInteraction),
                    onAction = { onSwipe(item, it) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(container)
                            .border(
                                width = if (playing || selected) 1.25.dp else 0.75.dp,
                                brush = if (playing || selected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                                shape = shape
                            )
                            .semantics {
                                this.selected = selected
                                if (action != null && actionLabel != null) {
                                    customActions = listOf(CustomAccessibilityAction(actionLabel) { onSwipe(item, action); true })
                                }
                            }
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null,
                            ) { onOpen(item) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        fr.spotifeur.presentation.components.SmartImage(
                            model = item.imageUrl,
                            contentDescription = null,
                            shape = if (item.kind == MusicKind.Artist) CircleShape else GlassShapes.xs,
                            modifier = Modifier
                                .size(50.dp)
                                .border(
                                    0.75.dp,
                                    GlassTokens.SubtleBorderBrush,
                                    if (item.kind == MusicKind.Artist) CircleShape else GlassShapes.xs
                                ),
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                text = item.title,
                                style = GlassTypography.cardTitle,
                                color = GlassTokens.TextPrimary,
                                fontWeight = if (playing) FontWeight.Bold else if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            val kind = stringResource(when (item.kind) {
                                MusicKind.Track -> R.string.search_history_kind_track
                                MusicKind.Album -> R.string.search_history_kind_album
                                MusicKind.Artist -> R.string.search_history_kind_artist
                                else -> R.string.search_history_kind_playlist
                            })
                            val detail = item.subtitle.takeIf { it.isNotBlank() && item.kind != MusicKind.Artist }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Where the result comes from, as in the result list. A multi-service playlist has no single source.
                                val source = when {
                                    item.id.startsWith(fr.spotifeur.data.LOCAL_PLAYLIST_PREFIX) -> null
                                    item.id.startsWith(fr.spotifeur.data.youtube.YTM_PLAYLIST_PREFIX) -> fr.spotifeur.data.MusicSource.YouTubeMusic
                                    else -> fr.spotifeur.data.musicSourceOf(item.id)
                                }
                                if (source != null && fr.spotifeur.presentation.components.LocalSourceBadges.current) {
                                    fr.spotifeur.presentation.components.SourceBadge(
                                        source,
                                        Modifier.padding(end = 6.dp),
                                        GlassTokens.TextSecondary
                                    )
                                }
                                Text(
                                    text = listOfNotNull(kind, detail).joinToString(" • "),
                                    style = GlassTypography.cardSubtitle,
                                    color = GlassTokens.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onDelete(item) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.search_cd_delete_search_history_item),
                                tint = GlassTokens.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Identifies a search history entry; the same id can come back under another kind. */
fun historyKey(item: Music): String = "${item.kind}_${item.id}"

/**
 * What a swipe to the right does on a recent search, from the "Swipe right" setting of track
 * rows. Queue and "play next" work for every kind, as in the menus (an album, artist or playlist
 * brings its tracks). A like is for tracks, and for Spotify albums and artists, which the library
 * can save; anything else gets no gesture.
 */
fun historySwipeAction(
    setting: fr.spotifeur.presentation.components.TrackSwipeAction?,
    item: Music,
): fr.spotifeur.presentation.components.TrackSwipeAction? = when (setting) {
    fr.spotifeur.presentation.components.TrackSwipeAction.ADD_TO_QUEUE,
    fr.spotifeur.presentation.components.TrackSwipeAction.PLAY_NEXT -> setting
    fr.spotifeur.presentation.components.TrackSwipeAction.LIKE -> setting.takeIf {
        item.kind == MusicKind.Track ||
            ((item.kind == MusicKind.Album || item.kind == MusicKind.Artist) && fr.spotifeur.data.musicSourceOf(item.id) == fr.spotifeur.data.MusicSource.Spotify)
    }
    // Removal belongs to editable playlists.
    else -> null
}
