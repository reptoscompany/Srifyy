package fr.spotifeur.presentation.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import fr.spotifeur.data.MusicSource
import fr.spotifeur.data.model.LibraryTabId
import fr.spotifeur.data.model.toSong
import fr.spotifeur.data.preferences.CollagePattern
import fr.spotifeur.data.preferences.HomeShelf
import fr.spotifeur.data.preferences.ShelfStyle
import fr.spotifeur.data.source
import fr.spotifeur.presentation.components.AlbumArtCollage
import fr.spotifeur.presentation.components.MiniPlayerHeight
import fr.spotifeur.presentation.components.MusicOptionsHost
import fr.spotifeur.presentation.components.SmartImage
import fr.spotifeur.presentation.components.SmartImageCompactListTargetSize
import fr.spotifeur.presentation.components.resolveMainScreenBottomGradientHeight
import fr.spotifeur.presentation.navigation.Screen
import fr.spotifeur.presentation.navigation.navigateSafely
import fr.spotifeur.presentation.navigation.navigateToTopLevelSafely
import fr.spotifeur.presentation.navigation.openMusic
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassBottomSheet
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassEmptyState
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale
import fr.spotifeur.ui.theme.GoogleSansRounded
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle
import fr.spotifeur.utils.formatSongCount
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableColumn
import java.util.Calendar

private const val COLLAGE_ITEMS = 6
private const val COLLAGE_MINIMUM = 3
private val HeaderBarHeight = 64.dp

private val HomeBottomVignetteBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.Transparent,
        0.25f to Color.Transparent,
        0.85f to Color.Black.copy(alpha = 0.85f),
        1.0f to Color.Black,
    )
)

private val HomeBrandDotBrush = Brush.radialGradient(
    listOf(GlassTokens.VioletHighlight, GlassTokens.VioletAccent)
)

private val MixCardBorderBrush = Brush.linearGradient(
    listOf(
        GlassTokens.VioletAccent.copy(alpha = 0.36f),
        Color.White.copy(alpha = 0.08f),
    )
)

private val MixCoverScrimBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    1.0f to Color(0xFF1A0D30).copy(alpha = 0.65f),
)

private val HomeHeaderIdleBrush = Brush.verticalGradient(
    0.0f to GlassTokens.CanvasBlack.copy(alpha = 0.72f),
    0.75f to Color.Transparent,
    1.0f to Color.Transparent,
)

private val HomeHeaderScrolledBrush = Brush.verticalGradient(
    0.0f to GlassTokens.CanvasBlack.copy(alpha = 0.94f),
    0.75f to Color(0xFF0A0910).copy(alpha = 0.85f),
    1.0f to Color.Transparent,
)

/**
 * SRIFYY Home screen redesigned with an Apple-inspired Liquid Glass visual language over a
 * deep obsidian canvas, preserving all live library, history, pin, and recommendation sources.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(model: SpotifeurModel, navController: NavHostController, paddingValues: PaddingValues) {
    val ui = model.ui
    val pins by model.pins.collectAsStateWithLifecycle()
    val downloads by ui.downloadCollections.collectAsStateWithLifecycle()
    val settings by ui.settings.collectAsStateWithLifecycle()
    val disableBlur by ui.disableBlurAllOver.collectAsStateWithLifecycle()
    val localPlaylists by model.localPlaylists.collectAsStateWithLifecycle()
    val youTubePlaylists by model.youTubePlaylists.collectAsStateWithLifecycle()
    val youTubeAccount by model.youTubeAccount.collectAsStateWithLifecycle()
    val recent by model.recent.collectAsStateWithLifecycle()
    val historyEntries by model.listeningHistory.entries.collectAsStateWithLifecycle()
    val localFiles by model.localTracks.collectAsStateWithLifecycle()
    val library by model.library.collectAsStateWithLifecycle()
    val online by model.online.collectAsStateWithLifecycle()
    val hasSong by ui.stablePlayerStateHasSong()
    val navBarCompactMode by ui.navBarCompactMode.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { model.listeningHistory.load() }
    }

    val downloadsTitle = stringResource(R.string.home_downloads)
    val localBadge = stringResource(R.string.badge_local)
    val playlistsTitle = stringResource(R.string.home_featured_playlists)
    val albumsTitle = stringResource(R.string.home_albums)
    val artistsTitle = stringResource(R.string.home_artists)
    val pinsTitle = stringResource(R.string.home_pins)
    val recentTitle = stringResource(R.string.home_recently_played)
    val multiTitle = stringResource(R.string.home_multi_service)
    val spotifyPlaylistsTitle = stringResource(R.string.home_spotify_playlists)
    val youtubePlaylistsTitle = stringResource(R.string.home_youtube_playlists)
    val localFilesTitle = stringResource(R.string.home_local_files)
    val shelfTitles = remember(
        pinsTitle,
        recentTitle,
        multiTitle,
        spotifyPlaylistsTitle,
        youtubePlaylistsTitle,
        localFilesTitle,
    ) {
        mapOf(
            HomeShelf.PINS to pinsTitle,
            HomeShelf.RECENT to recentTitle,
            HomeShelf.MULTI_SERVICE to multiTitle,
            HomeShelf.SPOTIFY_PLAYLISTS to spotifyPlaylistsTitle,
            HomeShelf.YOUTUBE_PLAYLISTS to youtubePlaylistsTitle,
            HomeShelf.LOCAL_FILES to localFilesTitle,
        )
    }

    val content = library.content
    val multi = remember(localPlaylists, localBadge) {
        localPlaylists.map { it.asMusic().copy(subtitle = "$localBadge · ${it.asMusic().subtitle}") }
    }
    val allPlaylists = remember(multi, youTubePlaylists, content) {
        (multi + youTubePlaylists + content?.playlists.orEmpty()).distinctBy(Music::id)
    }

    val recentTracks = remember(recent, historyEntries) {
        (recent.filter { it.kind == MusicKind.Track } + historyEntries.map { it.track })
            .distinctBy(Music::id)
            .take(14)
    }
    val recentAlbums = remember(recent, content) {
        (recent.filter { it.kind == MusicKind.Album } + content?.albums.orEmpty())
            .distinctBy(Music::id)
            .take(16)
    }

    var spotifySuggestions by remember { mutableStateOf<List<Music>>(emptyList()) }
    LaunchedEffect(content?.playlists, content?.savedTracks, online) {
        if (!online) return@LaunchedEffect
        val seedPlaylist = content?.playlists?.firstOrNull {
            it.id.startsWith("spotify:playlist:")
        } ?: return@LaunchedEffect
        val seeds = content.savedTracks.take(5)
        if (seeds.isEmpty()) return@LaunchedEffect
        val loaded = try {
            model.playlistSuggestions(seedPlaylist, seeds)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        if (loaded.isNotEmpty()) spotifySuggestions = loaded
    }

    val recommendedTracks = remember(spotifySuggestions, content, recentTracks, localFiles) {
        val recentTopIds = recentTracks.take(4).mapTo(HashSet(), Music::id)
        val librarySaved = content?.savedTracks.orEmpty().filterNot { it.id in recentTopIds }
        val localPool = localFiles.filterNot { it.id in recentTopIds }
        (spotifySuggestions + librarySaved + localPool)
            .filter { it.kind == MusicKind.Track }
            .distinctBy(Music::id)
            .take(16)
    }

    val personalizedMixes = remember(pins, recentTracks, content) {
        val candidates = pins + recentTracks + content?.artists.orEmpty() +
            content?.albums.orEmpty() + content?.savedTracks.orEmpty()
        candidates
            .filter { item ->
                item.kind in setOf(MusicKind.Track, MusicKind.Album, MusicKind.Artist) &&
                    (item.id.startsWith("spotify:") || item.id.startsWith("ytm:"))
            }
            .distinctBy(Music::id)
            .take(8)
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val scrollThresholdPx = remember(density) { with(density) { 120.dp.toPx() } }
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > scrollThresholdPx }
    }
    var reordering by rememberSaveable { mutableStateOf(false) }
    val open: (Music) -> Unit = remember(navController, ui) { { navController.openMusic(ui, it) } }
    var optionsFor by remember { mutableStateOf<Music?>(null) }
    val showOptions: (Music) -> Unit = remember { { optionsFor = it } }
    val openLibrary: () -> Unit = remember(navController) { { navController.navigateToTopLevelSafely(Screen.Library.route) } }
    val openSearch: () -> Unit = remember(navController) { { navController.navigateToTopLevelSafely(Screen.Search.route) } }
    val openTab: (LibraryTabId) -> () -> Unit = remember(ui, openLibrary) {
        { tab ->
            { ui.requestedLibraryTab.value = tab.storageKey; openLibrary() }
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val completeDownloads = remember(downloads) { downloads.values.filter { it.isComplete }.map { it.collection.item } }

    SpotifeurStatusBarStyle(
        color = GlassTokens.CanvasBlack,
        useDarkIcons = false,
        navigationColor = Color.Transparent,
        useDarkNavigationIcons = false,
    )

    val configuration = LocalConfiguration.current
    val responsiveColumns = if (configuration.screenWidthDp >= 600) 3 else 2
    val horizontalGutter = if (configuration.screenWidthDp >= 600) 22.dp else 16.dp

    GlassBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {

        PullToRefreshBox(
            isRefreshing = library.loading && content != null,
            onRefresh = model::refreshLibrary,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = statusBarTop + HeaderBarHeight + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 44.dp + if (hasSong) MiniPlayerHeight else 0.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                item(key = "greeting_hero", contentType = "greeting_hero") {
                    GreetingHeroSection(
                        listenerName = youTubeAccount?.name,
                        isOffline = !online,
                        likedCount = content?.savedTrackCount ?: 0,
                        downloadCount = completeDownloads.size,
                        playlistCount = allPlaylists.size,
                        horizontalGutter = horizontalGutter,
                        onLikedClick = {
                            val tracks = content?.savedTracks.orEmpty()
                            val first = tracks.firstOrNull()
                            if (first == null) open(ui.likedSongs)
                            else ui.playSongs(tracks.map { it.toSong() }, first.toSong(), ui.likedSongs.title)
                        },
                        onDownloadsClick = openTab(LibraryTabId.DOWNLOADS),
                        onPlaylistsClick = openTab(LibraryTabId.PLAYLISTS),
                        onHistoryClick = { navController.navigateSafely(Screen.History.route) },
                    )
                }

                if (content == null && library.loading) {
                    item(key = "library_loading") {
                        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }
                }

                library.error?.let { message ->
                    item(key = "library_error") {
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalGutter)
                                .clickable(onClick = model::refreshLibrary),
                            shape = GlassShapes.md,
                            containerColor = GlassTokens.FillError,
                            borderBrush = GlassTokens.ErrorBorderBrush,
                        ) {
                            Text(
                                text = message,
                                modifier = Modifier.padding(16.dp),
                                color = GlassTokens.TextPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                // Spotlight Hero for Liked Songs or top featured playlist
                val showLikedHero = settings.homeLayout.any { it.shelf == HomeShelf.LIKED && it.visible }
                if (showLikedHero && content != null && content.savedTrackCount > 0) {
                    item(key = "liked_spotlight", contentType = "liked") {
                        LikedSongsGlassSpotlight(
                            count = content.savedTrackCount,
                            artworks = content.savedTracks.mapNotNull(Music::imageUrl).distinct().take(3),
                            disableBlur = disableBlur,
                            onOpen = { open(ui.likedSongs) },
                            onLongPress = { showOptions(ui.likedSongs) },
                            onPlay = {
                                val first = content.savedTracks.firstOrNull()
                                if (first == null) open(ui.likedSongs)
                                else ui.playSongs(content.savedTracks.map { it.toSong() }, first.toSong(), ui.likedSongs.title)
                            },
                        )
                    }
                }

                // Recently Played Music (Tracks + Albums)
                if (recentTracks.isNotEmpty() || recentAlbums.isNotEmpty()) {
                    item(key = "recently_played_section", contentType = "recently_played") {
                        RecentlyPlayedSection(
                            recentTracks = recentTracks,
                            recentAlbums = recentAlbums,
                            ui = ui,
                            disableBlur = disableBlur,
                            columns = responsiveColumns,
                            onTrackClick = { track ->
                                if (recentTracks.size > 1) ui.playSongs(recentTracks.map { it.toSong() }, track.toSong(), shelfTitles[HomeShelf.RECENT].orEmpty())
                                else ui.playItem(track)
                            },
                            onItemLongPress = showOptions,
                            onAlbumClick = open,
                            onSeeAllClick = { navController.navigateSafely(Screen.History.route) },
                        )
                    }
                }

                // Horizontal Track Recommendations ("Picked for you")
                if (recommendedTracks.isNotEmpty()) {
                    item(key = "recommended_tracks_section", contentType = "recommendations") {
                        val recommendationsTitle = stringResource(R.string.home_recommendations)
                        RecommendationsRowSection(
                            title = recommendationsTitle,
                            tracks = recommendedTracks,
                            ui = ui,
                            disableBlur = disableBlur,
                            onTrackClick = { track ->
                                ui.playSongs(recommendedTracks.map { it.toSong() }, track.toSong(), recommendationsTitle)
                            },
                            onTrackLongPress = showOptions,
                        )
                    }
                }

                // Personalized Listening Mixes (instant radio from real user seeds)
                if (personalizedMixes.isNotEmpty() && online) {
                    item(key = "personalized_mixes_section", contentType = "mixes") {
                        PersonalizedMixesSection(
                            seeds = personalizedMixes,
                            ui = ui,
                            disableBlur = disableBlur,
                            onMixClick = { seed -> ui.startRadio(seed, open) },
                            onMixLongPress = showOptions,
                        )
                    }
                }

                // User-configured shelves (respecting Settings -> Home order, visibility & style, rendered in Liquid Glass)
                var featuredPlaylistsShown = false
                settings.homeLayout
                    .filter { it.visible && it.shelf != HomeShelf.LIKED && it.shelf != HomeShelf.RECENT }
                    .forEach { config ->
                        val title = when (config.shelf) {
                            HomeShelf.DOWNLOADS -> downloadsTitle
                            HomeShelf.PLAYLISTS -> playlistsTitle
                            HomeShelf.ALBUMS -> albumsTitle
                            HomeShelf.ARTISTS -> artistsTitle
                            else -> shelfTitles[config.shelf].orEmpty()
                        }
                        val (items, openAll) = when (config.shelf) {
                            HomeShelf.PINS -> pins to null
                            HomeShelf.DOWNLOADS -> completeDownloads to openTab(LibraryTabId.DOWNLOADS)
                            HomeShelf.PLAYLISTS -> {
                                featuredPlaylistsShown = true
                                allPlaylists to openTab(LibraryTabId.PLAYLISTS)
                            }
                            HomeShelf.MULTI_SERVICE -> multi to openTab(LibraryTabId.PLAYLISTS)
                            HomeShelf.SPOTIFY_PLAYLISTS -> content?.playlists.orEmpty() to openTab(LibraryTabId.PLAYLISTS)
                            HomeShelf.YOUTUBE_PLAYLISTS -> youTubePlaylists to openTab(LibraryTabId.PLAYLISTS)
                            HomeShelf.ALBUMS -> content?.albums.orEmpty() to openTab(LibraryTabId.ALBUMS)
                            HomeShelf.ARTISTS -> content?.artists.orEmpty() to openTab(LibraryTabId.ARTISTS)
                            HomeShelf.LOCAL_FILES -> localFiles to openTab(LibraryTabId.LOCAL)
                            HomeShelf.RECENT, HomeShelf.LIKED -> emptyList<Music>() to null
                        }
                        val effectiveStyle = if (config.shelf == HomeShelf.PLAYLISTS && config.style == ShelfStyle.CAROUSEL) {
                            ShelfStyle.LARGE
                        } else {
                            config.style
                        }
                        when {
                            config.shelf == HomeShelf.PINS && config.style == ShelfStyle.COLLAGE -> if (pins.isNotEmpty()) {
                                item(key = "pins_collage", contentType = "pins_collage") {
                                    PinsCollage(
                                        pins = pins.take(config.count),
                                        patternKey = settings.collagePattern,
                                        autoRotate = settings.collageAutoRotate,
                                        ui = ui,
                                        disableBlur = disableBlur,
                                        columns = responsiveColumns,
                                        open = open,
                                        showOptions = showOptions,
                                        onReorder = { reordering = true },
                                    )
                                }
                            }
                            else -> homeShelf(
                                key = config.shelf.key,
                                title = title.takeIf { config.showTitle },
                                items = items.take(config.count),
                                style = effectiveStyle,
                                ui = ui,
                                disableBlur = disableBlur,
                                columns = responsiveColumns,
                                onClick = { item ->
                                    val tracks = items.filter { it.kind == MusicKind.Track }
                                    if (item.kind == MusicKind.Track && tracks.size > 1) ui.playSongs(tracks.map { it.toSong() }, item.toSong(), title)
                                    else if (item.kind == MusicKind.Track) ui.playItem(item)
                                    else open(item)
                                },
                                onLongPress = showOptions,
                                openAll = openAll,
                            )
                        }
                    }

                // If user hid the playlists shelf in Settings -> Home, surface Featured Playlists when playlists exist
                if (!featuredPlaylistsShown && allPlaylists.isNotEmpty()) {
                    homeShelf(
                        key = "featured_playlists_fallback",
                        title = playlistsTitle,
                        items = allPlaylists.take(12),
                        style = ShelfStyle.LARGE,
                        ui = ui,
                        disableBlur = disableBlur,
                        columns = responsiveColumns,
                        onClick = open,
                        onLongPress = showOptions,
                        openAll = openTab(LibraryTabId.PLAYLISTS),
                    )
                }

                // Graceful empty Home fallback when no tracks/playlists/pins/history exist yet
                val hasAnyContent = pins.isNotEmpty() || recentTracks.isNotEmpty() || recentAlbums.isNotEmpty() ||
                    allPlaylists.isNotEmpty() || completeDownloads.isNotEmpty() || localFiles.isNotEmpty() ||
                    (content != null && (content.savedTrackCount > 0 || content.artists.isNotEmpty()))
                if (!hasAnyContent && !library.loading) {
                    item(key = "home_empty_state") {
                        GlassEmptyState(
                            title = stringResource(R.string.home_empty_title),
                            subtitle = stringResource(R.string.home_empty_subtitle),
                            actionLabel = stringResource(R.string.home_empty_cta),
                            onAction = openSearch,
                            modifier = Modifier
                                .padding(horizontal = horizontalGutter)
                                .clickable(onClick = openSearch),
                        )
                    }
                }
            }
        }

        // Translucent Liquid Glass top header pinned cleanly over scrolled content
        LiquidGlassHomeHeader(
            isScrolled = isScrolled,
            onHistoryClick = { navController.navigateSafely(Screen.History.route) },
            onSettingsClick = { navController.navigateSafely(Screen.Settings.route) },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Bottom vignette behind floating mini-player & navigation bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(resolveMainScreenBottomGradientHeight(navBarCompactMode))
                .background(brush = HomeBottomVignetteBrush)
        )
        }
    }

    if (reordering) PinsReorderSheet(pins, ui, model, onDismiss = { reordering = false })
    MusicOptionsHost(ui, navController, optionsFor) { optionsFor = null }
}

@Composable
private fun LiquidGlassHomeHeader(
    isScrolled: Boolean,
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = LocalGlassMotion.current
    val scrolledProgress by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = motion.spec(GlassMotionSpecs.FastFloat),
        label = "homeHeaderAlpha",
    )
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(HomeHeaderIdleBrush)
                if (scrolledProgress > 0.001f) {
                    drawRect(HomeHeaderScrolledBrush, alpha = scrolledProgress)
                }
            }
            .padding(top = statusBarTop, start = 16.dp, end = 16.dp)
            .height(HeaderBarHeight),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassSurface(
                shape = CircleShape,
                tier = GlassTier.Pill,
                containerColor = GlassTokens.FillPill.copy(alpha = if (isScrolled) 0.84f else 0.64f),
                borderWidth = 1.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(HomeBrandDotBrush)
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        fontFamily = GoogleSansRounded,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = GlassTokens.TextPrimary,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleIconButton(
                    onClick = onHistoryClick,
                    contentDescription = stringResource(R.string.history_title),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.history_title),
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                GlassCircleIconButton(
                    onClick = onSettingsClick,
                    contentDescription = stringResource(R.string.common_settings),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_settings_24),
                        contentDescription = stringResource(R.string.common_settings),
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (scrolledProgress > 0.05f) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = scrolledProgress * 0.14f))
            )
        }
    }
}

@Composable
private fun GreetingHeroSection(
    listenerName: String?,
    isOffline: Boolean,
    likedCount: Int,
    downloadCount: Int,
    playlistCount: Int,
    horizontalGutter: androidx.compose.ui.unit.Dp,
    onLikedClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    onPlaylistsClick: () -> Unit,
    onHistoryClick: () -> Unit,
) {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = stringResource(
        when (hour) {
            in 5..11 -> R.string.home_greeting_morning
            in 12..16 -> R.string.home_greeting_afternoon
            in 17..21 -> R.string.home_greeting_evening
            else -> R.string.home_greeting_night
        }
    )
    val subtitle = if (!listenerName.isNullOrBlank()) {
        stringResource(R.string.home_greeting_named, listenerName)
    } else {
        stringResource(R.string.home_greeting_subtitle)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = horizontalGutter),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = subtitle,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = GlassTokens.VioletAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isOffline) {
                    GlassSurface(
                        shape = CircleShape,
                        tier = GlassTier.Pill,
                        containerColor = Color(0xFF211A30).copy(alpha = 0.72f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.CloudOff, null, Modifier.size(12.dp), tint = GlassTokens.TextSecondary)
                            Text(
                                text = stringResource(R.string.home_offline_badge),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = GlassTokens.TextSecondary,
                            )
                        }
                    }
                }
            }
            Text(
                text = greeting,
                style = GlassTypography.displayGreeting,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalGutter),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            if (likedCount > 0) {
                item(key = "chip_liked") {
                    GlassPillChip(
                        label = stringResource(R.string.liked_title),
                        icon = Icons.Rounded.Favorite,
                        accent = true,
                        onClick = onLikedClick,
                    )
                }
            }
            if (playlistCount > 0) {
                item(key = "chip_playlists") {
                    GlassPillChip(
                        label = stringResource(R.string.library_tab_playlists),
                        icon = Icons.Rounded.Shuffle,
                        accent = false,
                        onClick = onPlaylistsClick,
                    )
                }
            }
            if (downloadCount > 0) {
                item(key = "chip_downloads") {
                    GlassPillChip(
                        label = stringResource(R.string.home_downloads),
                        icon = Icons.Rounded.PlayArrow,
                        accent = false,
                        onClick = onDownloadsClick,
                    )
                }
            }
            item(key = "chip_history") {
                GlassPillChip(
                    label = stringResource(R.string.history_title),
                    icon = Icons.Rounded.History,
                    accent = false,
                    onClick = onHistoryClick,
                )
            }
        }
    }
}

@Composable
private fun GlassPillChip(
    label: String,
    icon: ImageVector,
    accent: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    GlassSurface(
        modifier = Modifier
            .glassPressScale(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = CircleShape,
        tier = if (accent) GlassTier.Accent else GlassTier.Pill,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) GlassTokens.VioletAccent else GlassTokens.TextSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = GlassTypography.chipLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentlyPlayedSection(
    recentTracks: List<Music>,
    recentAlbums: List<Music>,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    columns: Int,
    onTrackClick: (Music) -> Unit,
    onItemLongPress: (Music) -> Unit,
    onAlbumClick: (Music) -> Unit,
    onSeeAllClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeader(
            title = stringResource(R.string.home_recently_played),
            onOpen = onSeeAllClick,
        )
        if (recentTracks.isNotEmpty()) {
            if (recentAlbums.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.home_recent_tracks),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontFamily = GoogleSansRounded,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = GlassTokens.TextSecondary,
                )
            }
            val previewTracks = recentTracks.take(if (columns >= 3) 6 else 4)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                previewTracks.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        row.forEach { track ->
                            RecentTrackGlassPill(
                                track = track,
                                ui = ui,
                                disableBlur = disableBlur,
                                modifier = Modifier.weight(1f),
                                onClick = { onTrackClick(track) },
                                onLongClick = { onItemLongPress(track) },
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (recentAlbums.isNotEmpty()) {
            Text(
                text = stringResource(R.string.home_recent_albums),
                modifier = Modifier.padding(horizontal = 16.dp),
                fontFamily = GoogleSansRounded,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = GlassTokens.TextSecondary,
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(recentAlbums, key = Music::id, contentType = { "recent_album" }) { album ->
                    ShelfCoverCard(
                        item = album,
                        ui = ui,
                        modifier = Modifier.width(156.dp),
                        onClick = { onAlbumClick(album) },
                        onLongClick = { onItemLongPress(album) },
                        disableBlur = disableBlur,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentTrackGlassPill(
    track: Music,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val sourceColor = when (track.source) {
        MusicSource.Spotify -> Color(0xFF6EE7B7)
        MusicSource.YouTubeMusic -> GlassTokens.VioletAccent
        MusicSource.Local -> Color(0xFF93C5FD)
    }

    GlassCard(
        onClick = onClick,
        onLongClick = onLongClick,
        onClickLabel = track.title,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(18.dp),
    ) {
        BlurredCover(track.imageUrl, ui = ui, disableBlur = disableBlur)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HomeArtwork(
                item = track,
                ui = ui,
                shape = GlassShapes.xs,
                modifier = Modifier.size(48.dp),
                compactTarget = true,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = track.title,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = GlassTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(sourceColor))
                    Text(
                        text = track.subtitle.ifBlank { track.kind.label },
                        fontFamily = GoogleSansRounded,
                        fontSize = 11.5.sp,
                        color = GlassTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendationsRowSection(
    title: String,
    tracks: List<Music>,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    onTrackClick: (Music) -> Unit,
    onTrackLongPress: (Music) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = title, onOpen = null)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(tracks, key = Music::id, contentType = { "recommended_track" }) { track ->
                RecommendedTrackGlassCard(
                    track = track,
                    ui = ui,
                    disableBlur = disableBlur,
                    onClick = { onTrackClick(track) },
                    onLongClick = { onTrackLongPress(track) },
                )
            }
        }
    }
}

@Composable
private fun RecommendedTrackGlassCard(
    track: Music,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        onLongClick = onLongClick,
        onClickLabel = track.title,
        modifier = Modifier
            .width(248.dp)
            .height(78.dp),
        shape = GlassShapes.md,
    ) {
        BlurredCover(track.imageUrl, ui = ui, disableBlur = disableBlur)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomeArtwork(
                item = track,
                ui = ui,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(56.dp),
                compactTarget = true,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = track.title,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = GlassTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.subtitle.ifBlank { track.album.ifBlank { track.kind.label } },
                    fontFamily = GoogleSansRounded,
                    fontSize = 12.sp,
                    color = GlassTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp), tint = GlassTokens.TextPrimary)
            }
        }
    }
}

@Composable
private fun PersonalizedMixesSection(
    seeds: List<Music>,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    onMixClick: (Music) -> Unit,
    onMixLongPress: (Music) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = stringResource(R.string.home_personalized_mixes), onOpen = null)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(seeds, key = { "mix_${it.id}" }, contentType = { "mix" }) { seed ->
                PersonalizedMixGlassCard(
                    seed = seed,
                    ui = ui,
                    disableBlur = disableBlur,
                    onClick = { onMixClick(seed) },
                    onLongClick = { onMixLongPress(seed) },
                )
            }
        }
    }
}

@Composable
private fun PersonalizedMixGlassCard(
    seed: Music,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        onLongClick = onLongClick,
        onClickLabel = seed.title,
        modifier = Modifier.width(168.dp),
        shape = RoundedCornerShape(24.dp),
        borderBrush = MixCardBorderBrush,
    ) {
        BlurredCover(seed.imageUrl, ui = ui, disableBlur = disableBlur)
        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(17.dp))
            ) {
                HomeArtwork(
                    item = seed,
                    ui = ui,
                    shape = RoundedCornerShape(17.dp),
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MixCoverScrimBrush)
                )
                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = CircleShape,
                    tier = GlassTier.Pill,
                    containerColor = Color(0xFF1A102E).copy(alpha = 0.72f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(11.dp), tint = GlassTokens.VioletAccent)
                        Text(
                            text = stringResource(R.string.home_mix_cta),
                            fontFamily = GoogleSansRounded,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GlassTokens.TextPrimary,
                        )
                    }
                }
            }
            Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                Text(
                    text = stringResource(R.string.home_mix_subtitle, seed.title),
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = GlassTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = seed.subtitle.ifBlank { seed.kind.label },
                    fontFamily = GoogleSansRounded,
                    fontSize = 12.sp,
                    color = GlassTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PlayerViewModel.stablePlayerStateHasSong() = remember(this) {
    derivedHasSong
}.collectAsStateWithLifecycle()

private fun LazyListScope.homeShelf(
    key: String,
    title: String?,
    items: List<Music>,
    style: ShelfStyle,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    columns: Int,
    onClick: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
    openAll: (() -> Unit)?,
) {
    if (items.isEmpty()) return
    item(key = key, contentType = "shelf_${style.key}") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) SectionHeader(title, openAll)
            ShelfItems(
                items = items,
                style = style,
                ui = ui,
                onClick = onClick,
                onLongClick = onLongPress,
                disableBlur = disableBlur,
                columns = columns,
            ) { item, modifier ->
                PinnedPill(item, ui, modifier, disableBlur, { onClick(item) }, { onLongPress(item) })
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, onOpen: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = GlassTypography.sectionTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onOpen != null) {
            val interaction = remember { MutableInteractionSource() }
            GlassSurface(
                modifier = Modifier
                    .glassPressScale(interaction)
                    .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
                shape = CircleShape,
                tier = GlassTier.Pill,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_see_all),
                        fontFamily = GoogleSansRounded,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = GlassTokens.VioletAccent,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = title,
                        tint = GlassTokens.VioletAccent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PinsCollage(
    pins: List<Music>,
    patternKey: String,
    autoRotate: Boolean,
    ui: PlayerViewModel,
    disableBlur: Boolean,
    columns: Int,
    open: (Music) -> Unit,
    showOptions: (Music) -> Unit,
    onReorder: () -> Unit,
) {
    val songs = remember(pins) { pins.take(COLLAGE_ITEMS).map { it.toSong() }.toImmutableList() }
    val pattern = remember(patternKey, autoRotate) {
        if (autoRotate) CollagePattern.entries.random() else CollagePattern.fromStorageKey(patternKey)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (songs.size >= COLLAGE_MINIMUM) {
            AlbumArtCollage(
                modifier = Modifier.fillMaxWidth(),
                songs = songs,
                padding = 16.dp,
                height = 360.dp,
                pattern = pattern,
                onSongClick = { song -> pins.firstOrNull { it.id == song.id }?.let(open) },
            )
        }
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            pins.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { item ->
                        PinnedPill(item, ui, Modifier.weight(1f), disableBlur, { open(item) }, { showOptions(item) })
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (pins.size > 1) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.CenterEnd) {
                GlassCircleIconButton(
                    onClick = onReorder,
                    contentDescription = stringResource(R.string.pins_reorder),
                ) {
                    Icon(Icons.Rounded.SwapVert, stringResource(R.string.pins_reorder), tint = GlassTokens.VioletAccent)
                }
            }
        }
    }
}

private val PinPillHeight = 64.dp
private val PinPillArtSize = 48.dp

@Composable
private fun PinnedPill(
    item: Music,
    ui: PlayerViewModel,
    modifier: Modifier,
    disableBlur: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        onLongClick = onLongClick,
        onClickLabel = item.title,
        modifier = modifier.height(PinPillHeight),
        shape = RoundedCornerShape(20.dp),
    ) {
        BlurredCover(item.imageUrl, ui = ui, disableBlur = disableBlur)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HomeArtwork(
                item = item,
                ui = ui,
                shape = CircleShape,
                modifier = Modifier.size(PinPillArtSize),
                compactTarget = true,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = item.title,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = GlassTokens.TextPrimary,
                )
                Text(
                    text = item.subtitle.ifBlank { item.kind.label },
                    fontFamily = GoogleSansRounded,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = GlassTokens.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun LikedSongsGlassSpotlight(
    count: Int,
    artworks: List<String>,
    disableBlur: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onPlay: () -> Unit,
) {
    GlassCard(
        onClick = onOpen,
        onLongClick = onLongPress,
        onClickLabel = stringResource(R.string.liked_title),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = GlassShapes.xl,
        borderBrush = GlassTokens.SpotlightBorderBrush,
    ) {
        BlurredCover(artworks.firstOrNull(), disableBlur = disableBlur, allowLiveBlur = true)
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(74.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(GlassTokens.LikedArtworkBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (artworks.isNotEmpty()) {
                    SmartImage(
                        model = artworks.first(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(Modifier.fillMaxSize().background(Color(0xFF1A0D30).copy(alpha = 0.42f)))
                }
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = Color.White,
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.liked_title),
                    fontFamily = GoogleSansRounded,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlassTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatSongCount(count),
                    fontFamily = GoogleSansRounded,
                    fontSize = 13.5.sp,
                    color = GlassTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val playInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .glassPressScale(playInteraction)
                    .clip(CircleShape)
                    .background(GlassTokens.PrimaryButtonBrush)
                    .clickable(
                        interactionSource = playInteraction,
                        indication = null,
                        onClickLabel = stringResource(R.string.liked_play),
                        onClick = onPlay,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.liked_play),
                    tint = GlassTokens.TextOnAccent,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinsReorderSheet(pins: List<Music>, ui: PlayerViewModel, model: SpotifeurModel, onDismiss: () -> Unit) {
    GlassBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.reorder),
    ) {
        ReorderableColumn(
            list = pins,
            onSettle = { from, to -> model.movePin(from, to) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) { _, item, _ ->
            key(item.id) {
                ReorderableItem {
                    GlassSurface(
                        tier = GlassTier.Standard,
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SmartImage(
                                model = item.imageUrl,
                                contentDescription = null,
                                shape = GlassShapes.xs,
                                contentScale = ContentScale.Crop,
                                targetSize = SmartImageCompactListTargetSize,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                item.title,
                                Modifier.weight(1f).padding(horizontal = 12.dp),
                                color = GlassTokens.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = { ui.togglePin(item) }) {
                                Icon(Icons.Outlined.PushPin, stringResource(R.string.pin_remove), tint = GlassTokens.VioletAccent)
                            }
                            IconButton(onClick = {}, modifier = Modifier.draggableHandle()) {
                                Icon(Icons.Rounded.DragHandle, stringResource(R.string.reorder), tint = GlassTokens.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
