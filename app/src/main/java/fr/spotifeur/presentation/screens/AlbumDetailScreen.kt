package fr.spotifeur.presentation.screens

import fr.spotifeur.data.source
import androidx.compose.material.icons.rounded.Share
import fr.spotifeur.presentation.utils.shareMusic
import fr.spotifeur.presentation.utils.spotifyShareUrl
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import fr.spotifeur.data.MusicKind
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassEmptyState
import fr.spotifeur.ui.glass.GlassMotionDurations
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTonalButton
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle
import fr.spotifeur.utils.formatSongCount
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImagePainter
import coil.size.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.FilledTonalIconButton
import androidx.navigation.NavHostController
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.Music
import fr.spotifeur.data.model.toSong
import fr.spotifeur.presentation.components.SmartImage
import fr.spotifeur.presentation.components.SongOptionsHost
import fr.spotifeur.presentation.components.subcomps.EnhancedSongListItem
import fr.spotifeur.presentation.navigation.openMusic
import fr.spotifeur.ui.theme.LocalSpotifeurDarkTheme
import fr.spotifeur.utils.shapes.RoundedStarShape
import androidx.compose.foundation.lazy.itemsIndexed
import fr.spotifeur.R
import fr.spotifeur.data.model.Song
import fr.spotifeur.data.model.Album
import fr.spotifeur.presentation.viewmodel.PlayerViewModel


@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumDetailScreen(
    model: SpotifeurModel,
    navController: NavHostController,
    albumId: Long,
) {
    val ui = model.ui
    val playerViewModel = ui
    val item = remember(albumId) { ui.entity(albumId) }
    if (item == null) {
        LaunchedEffect(Unit) { navController.popBackStack() }
        return
    }
    val details by model.details.collectAsStateWithLifecycle()
    val pins by model.pins.collectAsStateWithLifecycle()
    val saved by model.favorites.collectAsStateWithLifecycle()
    val stablePlayerState by ui.stablePlayerState.collectAsStateWithLifecycle()
    LaunchedEffect(item.id) { model.loadDetail(item) }
    val detail = details[item.id]
    val current = detail?.content?.item ?: item
    var selectedSong by remember { mutableStateOf<Song?>(null) }
    val songs = remember(detail?.content?.tracks, saved) {
        detail?.content?.tracks.orEmpty().map { it.toSong(it.id in saved) }
    }
    val albumArtists = remember(detail?.content?.related) {
        detail?.content?.related.orEmpty().filter { it.kind == MusicKind.Artist }
    }
    CollectionDetailLayout(current, detail?.content?.total ?: songs.size, ui, navController, rememberLazyListState()) {
        item(key = "album_actions") {
            // YouTube Music albums cannot be saved to Spotify or seed a Spotify radio.
            val spotifyAlbum = current.source == fr.spotifeur.data.MusicSource.Spotify
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassButton(
                        onClick = { songs.firstOrNull()?.let { first -> ui.playSongs(songs, first, current.title) } },
                        enabled = songs.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.song_info_action_play),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassTonalButton(
                        onClick = { ui.shuffleItem(current) },
                        enabled = songs.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.common_shuffle),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (albumArtists.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        albumArtists.forEach { artistEntity ->
                            val pillInteraction = remember { MutableInteractionSource() }
                            GlassSurface(
                                shape = GlassShapes.pill,
                                tier = GlassTier.Subtle,
                                borderBrush = GlassTokens.SubtleBorderBrush,
                                modifier = Modifier
                                    .glassPressScale(pillInteraction)
                                    .clickable(
                                        interactionSource = pillInteraction,
                                        indication = null,
                                    ) { navController.openMusic(ui, artistEntity) }
                            ) {
                                Text(
                                    text = artistEntity.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GlassTokens.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                DetailActionsRow(
                    current,
                    spotifyAlbum,
                    current.id in saved,
                    pins.any { it.id == current.id },
                    { model.toggleFavorite(current) },
                    { ui.togglePin(current) },
                    { ui.startRadio(current) { navController.openMusic(ui, it) } },
                    ui,
                    showRadio = spotifyAlbum
                )
                fr.spotifeur.presentation.components.CollectionDownloadProgress(ui, current)
            }
        }
        if (detail?.error != null) {
            item(key = "album_error") {
                GlassEmptyState(
                    title = current.title,
                    subtitle = detail.error,
                    isError = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }
        if (songs.isEmpty() && detail?.loading != false) {
            item(key = "album_loading") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = GlassTokens.VioletHighlight,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                }
            }
        } else if (songs.isEmpty() && detail?.error == null) {
            item(key = "album_empty") {
                GlassEmptyState(
                    title = current.title,
                    subtitle = stringResource(R.string.no_tracks_for, current.title),
                    icon = Icons.Rounded.Album,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }
        itemsIndexed(songs, key = { index, song -> "album:$index:${song.id}" }) { index, song ->
            val isCurrent = stablePlayerState.currentSong?.id == song.id
            EnhancedSongListItem(
                song = song,
                isCurrentSong = isCurrent,
                isPlaying = isCurrent && stablePlayerState.isPlaying,
                showAlbumArt = false,
                trackNumber = index + 1,
                showDuration = true,
                useGlass = true,
                onMoreOptionsClick = { selectedSong = it },
                onLongPress = { selectedSong = song },
                onClick = { ui.playSongs(songs, song, current.title) }
            )
        }
    }
    SongOptionsHost(ui, navController, selectedSong, songs, current.title) { selectedSong = null }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollapsingAlbumTopBar(
    album: Album,
    songsCount: Int,
    collapseFraction: Float,
    headerHeight: Dp,
    headerImageRequestSize: Size,
    onHeaderArtworkState: ((AsyncImagePainter.State) -> Unit)? = null,
    onBackPressed: () -> Unit,
    onPlayClick: () -> Unit
) {
    val motion = LocalGlassMotion.current
    val surfaceColor = GlassTokens.CanvasObsidian
    val statusBarColor = Color.Black.copy(alpha = 0.56f)

    // Animation Values
    val fabScale = 1f - collapseFraction
    val backgroundAlpha = collapseFraction
    val headerContentAlpha = 1f - (collapseFraction * 2).coerceAtMost(1f)
    val showExpandedArtwork = headerContentAlpha > 0.01f
    val headerArtworkScale = if (motion.reducedMotion) 1f else lerp(1.06f, 1f, collapseFraction)
    val headerOverlayBrush = remember(surfaceColor, headerContentAlpha) {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                surfaceColor.copy(alpha = 0.34f * headerContentAlpha),
                surfaceColor.copy(alpha = 0.88f * headerContentAlpha),
                surfaceColor.copy(alpha = headerContentAlpha)
            )
        )
    }
    val statusBarBrush = remember(statusBarColor) {
        Brush.verticalGradient(
            colors = listOf(
                statusBarColor,
                Color.Transparent
            )
        )
    }

    // Title animation
    val titleScale = lerp(1f, 0.75f, collapseFraction)
    val titlePaddingStart = lerp(24.dp, 58.dp, collapseFraction)
    val titleMaxLines = if (collapseFraction < 0.5f) 2 else 1
    val titleVerticalBias = lerp(1f, -1f, collapseFraction)
    val animatedTitleAlignment =
        BiasAlignment(horizontalBias = -1f, verticalBias = titleVerticalBias)
    val titleContainerHeight = lerp(88.dp, 56.dp, collapseFraction)
    val yOffsetCorrection = lerp((titleContainerHeight / 2) - 64.dp, 0.dp, collapseFraction)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(headerHeight)
            .clipToBounds()
    ) {
        SpotifeurStatusBarStyle(
            color = Color.Transparent,
            useDarkIcons = false,
            navigationColor = Color.Transparent,
            useDarkNavigationIcons = false
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .background(surfaceColor.copy(alpha = backgroundAlpha))
        ) {
            if (showExpandedArtwork) {
                SmartImage(
                    model = album.albumArtUriString,
                    contentDescription = stringResource(R.string.album_cover_for, album.title),
                    contentScale = ContentScale.Crop,
                    targetSize = headerImageRequestSize,
                    allowHardware = true,
                    crossfadeDurationMillis = motion.duration(GlassMotionDurations.Fast),
                    alpha = headerContentAlpha,
                    onState = onHeaderArtworkState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = headerArtworkScale
                            scaleY = headerArtworkScale
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(headerOverlayBrush)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .background(statusBarBrush)
                    .align(Alignment.TopCenter)
            )

            // Top bar content (buttons, title, etc.)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                GlassCircleIconButton(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 4.dp),
                    onClick = onBackPressed,
                    contentDescription = stringResource(R.string.common_back),
                    size = 40.dp,
                    tier = GlassTier.Elevated,
                    containerColor = GlassTokens.FillElevatedFallback,
                    borderBrush = GlassTokens.SpecularBorderBrush,
                    contentColor = GlassTokens.TextPrimary
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(animatedTitleAlignment)
                        .height(titleContainerHeight)
                        .fillMaxWidth()
                        .offset(y = yOffsetCorrection)
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = titlePaddingStart, end = 120.dp)
                            .graphicsLayer {
                                scaleX = titleScale
                                scaleY = titleScale
                            },
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = album.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 26.sp,
                                textGeometricTransform = TextGeometricTransform(scaleX = 1.08f),
                            ),
                            fontWeight = FontWeight.Bold,
                            color = GlassTokens.TextPrimary,
                            maxLines = titleMaxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (album.artist.isNotBlank()) {
                                stringResource(
                                    R.string.album_detail_meta_line,
                                    album.artist,
                                    formatSongCount(songsCount)
                                )
                            } else {
                                formatSongCount(songsCount)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = GlassTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LargeExtendedFloatingActionButton(
                    onClick = onPlayClick,
                    containerColor = GlassTokens.VioletPrimary,
                    contentColor = GlassTokens.TextOnAccent,
                    shape = DetailFabShape,
                    // Shadows of concave outlines are re-tessellated by the renderer on every
                    // frame: with this 360-point star it saturates it and freezes the UI.
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .graphicsLayer {
                            scaleX = fabScale
                            scaleY = fabScale
                            alpha = fabScale
                        }
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.common_shuffle_play_album))
                }
            }
        }
    }
}

internal val DetailFabShape = RoundedStarShape(sides = 8, curve = 0.05, rotation = 0f)

/** Buttons of an album or artist page, laid out as chosen in Settings. */
@Composable
internal fun DetailActionsRow(
    item: Music,
    canSave: Boolean,
    isSaved: Boolean,
    isPinned: Boolean,
    onSave: () -> Unit,
    onPin: () -> Unit,
    onRadio: () -> Unit,
    ui: PlayerViewModel,
    showRadio: Boolean = true,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val actions = buildList {
        add(downloadAction(ui, item))
        if (canSave) add(ActionSpec(fr.spotifeur.data.preferences.DetailAction.SAVE,
            if (isSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            stringResource(if (isSaved) R.string.saved_remove else R.string.saved_add), onSave, selected = isSaved))
        add(ActionSpec(fr.spotifeur.data.preferences.DetailAction.PIN,
            if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
            stringResource(if (isPinned) R.string.pin_remove else R.string.pin_add_home), onPin, selected = isPinned))
        if (showRadio) add(ActionSpec(fr.spotifeur.data.preferences.DetailAction.RADIO, Icons.Rounded.Radio, stringResource(R.string.radio_related), onRadio))
        if (item.spotifyShareUrl() != null) add(ActionSpec(fr.spotifeur.data.preferences.DetailAction.SHARE, Icons.Rounded.Share,
            stringResource(R.string.share_item, item.title), { context.shareMusic(item) }))
    }
    DetailActionBar(fr.spotifeur.data.preferences.DetailPage.ALBUM, actions, ui)
}

