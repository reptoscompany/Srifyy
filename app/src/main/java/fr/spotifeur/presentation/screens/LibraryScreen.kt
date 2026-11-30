package fr.spotifeur.presentation.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.HomeLibrary
import fr.spotifeur.data.LocalLibrary
import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import fr.spotifeur.data.model.LibraryTabId
import fr.spotifeur.data.model.Song
import fr.spotifeur.data.model.SortOption
import fr.spotifeur.data.model.toAlbum
import fr.spotifeur.data.model.toArtist
import fr.spotifeur.data.model.toPlaylist
import fr.spotifeur.data.model.toSong
import fr.spotifeur.presentation.components.AlbumGridItemRedesigned
import fr.spotifeur.presentation.components.AlbumListItem
import fr.spotifeur.presentation.components.ArtistListItem
import fr.spotifeur.presentation.components.LibrarySortBottomSheet
import fr.spotifeur.presentation.components.MiniPlayerHeight
import fr.spotifeur.presentation.components.MusicOptionsHost
import fr.spotifeur.presentation.components.PlaylistItem
import fr.spotifeur.presentation.components.SongOptionsHost
import fr.spotifeur.presentation.components.resolveMainScreenBottomGradientHeight
import fr.spotifeur.presentation.components.subcomps.EnhancedSongListItem
import fr.spotifeur.presentation.components.subcomps.LibraryActionRow
import fr.spotifeur.presentation.navigation.Screen
import fr.spotifeur.presentation.navigation.navigateSafely
import fr.spotifeur.presentation.navigation.openMusic
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassEmptyState
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTopBar
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle
import fr.spotifeur.utils.formatSongCount
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val accountTabs = listOf(LibraryTabId.PLAYLISTS, LibraryTabId.LIKED, LibraryTabId.ALBUMS, LibraryTabId.ARTISTS, LibraryTabId.LOCAL, LibraryTabId.DOWNLOADS)
/** Without a Spotify account there are no liked songs, saved albums or followed artists. */
private val guestTabs = listOf(LibraryTabId.PLAYLISTS, LibraryTabId.LOCAL, LibraryTabId.DOWNLOADS)
private val LibraryBottomFadeBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.Transparent,
        0.2f to Color.Transparent,
        0.78f to GlassTokens.CanvasBlack.copy(alpha = 0.88f),
        1.0f to GlassTokens.CanvasBlack
    )
)

private fun sortOptions(tab: LibraryTabId): List<SortOption> = when (tab) {
    LibraryTabId.PLAYLISTS -> listOf(SortOption.SongDefaultOrder, SortOption.PlaylistNameAZ, SortOption.PlaylistNameZA)
    LibraryTabId.ALBUMS -> listOf(
        SortOption.SongDefaultOrder, SortOption.AlbumTitleAZ, SortOption.AlbumTitleZA,
        SortOption.AlbumArtist, SortOption.AlbumArtistDesc,
        SortOption.AlbumReleaseYear, SortOption.AlbumReleaseYearAsc,
    )
    LibraryTabId.ARTISTS -> listOf(SortOption.SongDefaultOrder, SortOption.ArtistNameAZ, SortOption.ArtistNameZA)
    // Saved tracks are paged from Spotify: sorting would only reorder what is already loaded.
    LibraryTabId.LIKED, LibraryTabId.DOWNLOADS -> emptyList()
    LibraryTabId.LOCAL -> listOf(SortOption.SongTitleAZ, SortOption.SongTitleZA, SortOption.SongArtist, SortOption.SongArtistDesc, SortOption.SongAlbum, SortOption.SongAlbumDesc, SortOption.SongDuration, SortOption.SongDurationAsc)
}

private fun List<Music>.sortedFor(option: SortOption): List<Music> = when (option) {
    SortOption.PlaylistNameAZ, SortOption.AlbumTitleAZ, SortOption.ArtistNameAZ -> sortedBy { it.title.lowercase() }
    SortOption.PlaylistNameZA, SortOption.AlbumTitleZA, SortOption.ArtistNameZA -> sortedByDescending { it.title.lowercase() }
    SortOption.AlbumArtist -> sortedBy { it.subtitle.lowercase() }
    SortOption.AlbumArtistDesc -> sortedByDescending { it.subtitle.lowercase() }
    SortOption.AlbumReleaseYear -> sortedByDescending { it.note.toIntOrNull() ?: 0 }
    SortOption.AlbumReleaseYearAsc -> sortedBy { it.note.toIntOrNull() ?: Int.MAX_VALUE }
    SortOption.SongTitleAZ -> sortedBy { it.title.lowercase() }
    SortOption.SongTitleZA -> sortedByDescending { it.title.lowercase() }
    SortOption.SongArtist -> sortedBy { it.subtitle.lowercase() }
    SortOption.SongArtistDesc -> sortedByDescending { it.subtitle.lowercase() }
    SortOption.SongAlbum -> sortedBy { it.album.lowercase() }
    SortOption.SongAlbumDesc -> sortedByDescending { it.album.lowercase() }
    SortOption.SongDuration -> sortedByDescending { it.durationMs }
    SortOption.SongDurationAsc -> sortedBy { it.durationMs }
    else -> this
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(model: SpotifeurModel, navController: NavHostController, paddingValues: PaddingValues) {
    val ui = model.ui
    val library by model.library.collectAsStateWithLifecycle()
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val discovery by model.discovery.collectAsStateWithLifecycle()
    val libraryTabs = if (discovery.spotifyEnabled) accountTabs else guestTabs
    var savedTab by rememberSaveable { mutableStateOf(0) }
    val pagerState = rememberPagerState(initialPage = savedTab.coerceIn(0, libraryTabs.lastIndex)) { libraryTabs.size }
    val requestedTab by ui.requestedLibraryTab.collectAsStateWithLifecycle()
    LaunchedEffect(requestedTab) {
        val requested = libraryTabs.indexOfFirst { it.storageKey == requestedTab }
        if (requested >= 0) { pagerState.scrollToPage(requested); ui.requestedLibraryTab.value = null }
    }
    val scope = rememberCoroutineScope()
    val currentTab = libraryTabs[pagerState.currentPage.coerceIn(0, libraryTabs.lastIndex)]
    var importing by remember { mutableStateOf(false) }
    var sortKeys by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var albumsAsList by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var creatingPlaylist by remember { mutableStateOf(false) }
    val localPlaylists by model.localPlaylists.collectAsStateWithLifecycle()
    val youTubePlaylists by model.youTubePlaylists.collectAsStateWithLifecycle()
    val youTubeLoading by model.youTubeLoading.collectAsStateWithLifecycle()
    val localTracks by model.localTracks.collectAsStateWithLifecycle()
    val localTitle = stringResource(R.string.library_tab_local)
    val downloads by ui.downloads.collectAsStateWithLifecycle()
    val downloadsTitle = stringResource(R.string.library_tab_downloads)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.distinctUntilChanged().collect { savedTab = it }
    }

    val options = remember(currentTab) { sortOptions(currentTab) }
    val selectedSort = options.firstOrNull { it.storageKey == sortKeys[currentTab.storageKey] } ?: options.firstOrNull()
    fun sortOf(tab: LibraryTabId): SortOption =
        sortOptions(tab).firstOrNull { it.storageKey == sortKeys[tab.storageKey] } ?: SortOption.SongDefaultOrder

    val open: (Music) -> Unit = { navController.openMusic(ui, it) }
    var optionsFor by remember { mutableStateOf<Music?>(null) }
    val pin: (Music) -> Unit = {
        // The long-click handler of the card already vibrates.
        optionsFor = it
    }

    SpotifeurStatusBarStyle(
        color = GlassTokens.CanvasBlack,
        useDarkIcons = false,
        navigationColor = Color.Transparent,
        useDarkNavigationIcons = false,
    )

    val navBarCompactMode by ui.navBarCompactMode.collectAsStateWithLifecycle()
    val bottomPadding = paddingValues.calculateBottomPadding() + MiniPlayerHeight + 24.dp

    GlassBackdrop(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            GlassTopBar(
                isScrolled = false,
                title = {
                    Text(
                        text = stringResource(R.string.library_screen_title),
                        style = GlassTypography.displayGreeting.copy(fontSize = 30.sp),
                        color = GlassTokens.TextPrimary,
                    )
                },
                actions = {
                    val historyCd = stringResource(R.string.history_title)
                    val settingsCd = stringResource(R.string.library_cd_open_settings)
                    GlassCircleIconButton(
                        onClick = { navController.navigateSafely(Screen.History.route) },
                        contentDescription = historyCd,
                        size = 42.dp,
                        tier = GlassTier.Standard,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = GlassTokens.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    GlassCircleIconButton(
                        onClick = { navController.navigateSafely(Screen.Settings.route) },
                        contentDescription = settingsCd,
                        size = 42.dp,
                        tier = GlassTier.Standard,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rounded_settings_24),
                            contentDescription = null,
                            tint = GlassTokens.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
            PrimaryScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = Color.Transparent,
                edgePadding = 16.dp,
                indicator = {},
                divider = {}
            ) {
                libraryTabs.forEachIndexed { index, tab ->
                    TabAnimation(
                        index = index,
                        title = tab.storageKey,
                        selectedIndex = pagerState.currentPage,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        useGlass = true,
                    ) {
                        Text(
                            text = stringResource(tab.titleRes).uppercase(),
                            style = GlassTypography.chipLabel,
                            fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(1.dp)
                    .background(GlassTokens.SubtleBorderBrush)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LibraryActionRow(
                    modifier = Modifier.fillMaxWidth(),
                    onMainActionClick = {
                        if (currentTab == LibraryTabId.PLAYLISTS) { creatingPlaylist = true; return@LibraryActionRow }
                        if (currentTab == LibraryTabId.DOWNLOADS) {
                            ui.playSongsShuffled(downloads.values.filter { it.isComplete }.map { it.track.toSong() }, downloadsTitle)
                            return@LibraryActionRow
                        }
                        if (currentTab == LibraryTabId.LOCAL) {
                            ui.playSongsShuffled(localTracks.map { it.toSong() }, localTitle)
                            return@LibraryActionRow
                        }
                        val content = library.content ?: return@LibraryActionRow
                        when (currentTab) {
                            LibraryTabId.LIKED -> ui.playSongsShuffled(content.savedTracks.map { it.toSong() }, ui.likedSongs.title)
                            LibraryTabId.ALBUMS -> content.albums.randomOrNull()?.let(ui::shuffleItem)
                            LibraryTabId.ARTISTS -> content.artists.randomOrNull()?.let(ui::shuffleItem)
                            else -> Unit
                        }
                    },
                    iconRotation = 0f,
                    showSortButton = options.isNotEmpty(),
                    onSortClick = { showSortSheet = true },
                    isPlaylistTab = currentTab == LibraryTabId.PLAYLISTS,
                    showImportButton = true,
                    onImportM3uClick = { importing = true },
                    isShuffleEnabled = stable.isShuffleEnabled,
                )
            }
            val content = library.content
            val motion = LocalGlassMotion.current
            val libraryBodyState = when {
                currentTab == LibraryTabId.DOWNLOADS && content == null -> 0
                content == null && library.loading -> 1
                content == null -> 2
                else -> 3
            }
            PullToRefreshBox(
                isRefreshing = (library.loading || youTubeLoading) && content != null,
                onRefresh = model::refreshLibrary,
                modifier = Modifier.fillMaxSize(),
            ) {
                AnimatedContent(
                    targetState = libraryBodyState,
                    transitionSpec = {
                        fadeIn(motion.spec(GlassMotionSpecs.StandardFloat)) togetherWith
                            fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
                    },
                    label = "libraryBodyState",
                ) { bodyState ->
                    when (bodyState) {
                        0 -> DownloadsTab(ui, navController, downloadsTitle, bottomPadding)
                        1 -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = bottomPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassSurface(
                                shape = CircleShape,
                                tier = GlassTier.Elevated,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = GlassTokens.VioletPrimary,
                                        trackColor = GlassTokens.FillSubtle,
                                        strokeWidth = 3.dp
                                    )
                                }
                            }
                        }
                        2 -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = bottomPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassEmptyState(
                                title = stringResource(R.string.library_screen_title),
                                subtitle = library.error ?: stringResource(R.string.lib_unavailable),
                                icon = Icons.Rounded.LibraryMusic,
                                isError = library.error != null,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                        }
                        else -> {
                            val loadedContent = content ?: return@AnimatedContent
                            val playlistSort = sortOf(LibraryTabId.PLAYLISTS)
                            val sortedPlaylists = remember(localPlaylists, youTubePlaylists, loadedContent.playlists, playlistSort) {
                                (localPlaylists.map { it.asMusic() } + youTubePlaylists + loadedContent.playlists)
                                    .distinctBy(Music::id)
                                    .sortedFor(playlistSort)
                            }
                            val albumSort = sortOf(LibraryTabId.ALBUMS)
                            val sortedAlbums = remember(loadedContent.albums, albumSort) {
                                loadedContent.albums.sortedFor(albumSort)
                            }
                            val artistSort = sortOf(LibraryTabId.ARTISTS)
                            val sortedArtists = remember(loadedContent.artists, artistSort) {
                                loadedContent.artists.sortedFor(artistSort)
                            }
                            val localSort = sortOf(LibraryTabId.LOCAL)
                            val sortedLocalTracks = remember(localTracks, localSort) {
                                localTracks.sortedFor(localSort)
                            }
                            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                                when (libraryTabs[page]) {
                                    LibraryTabId.PLAYLISTS -> PlaylistsTab(
                                        playlists = sortedPlaylists,
                                        bottom = bottomPadding,
                                        open = open,
                                        onLongPress = pin,
                                        onCreatePlaylist = { creatingPlaylist = true },
                                    )
                                    LibraryTabId.LIKED -> LikedTab(model, ui, navController, loadedContent, bottomPadding)
                                    LibraryTabId.ALBUMS -> AlbumsTab(sortedAlbums, albumsAsList, ui, bottomPadding, open, pin)
                                    LibraryTabId.ARTISTS -> ArtistsTab(sortedArtists, bottomPadding, open, pin)
                                    LibraryTabId.DOWNLOADS -> DownloadsTab(ui, navController, downloadsTitle, bottomPadding)
                                    LibraryTabId.LOCAL -> LocalTab(model, ui, navController, sortedLocalTracks, localTitle, bottomPadding)
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(resolveMainScreenBottomGradientHeight(navBarCompactMode))
                .background(brush = LibraryBottomFadeBrush)
        )
    }

    MusicOptionsHost(ui, navController, optionsFor) { optionsFor = null }
    if (importing) fr.spotifeur.presentation.components.ImportPlaylistDialog(model, onDismiss = { importing = false }) { imported ->
        importing = false
        navController.openMusic(ui, imported)
    }
    if (creatingPlaylist) fr.spotifeur.presentation.components.SpotifyPlaylistEditor(model, onDismiss = { creatingPlaylist = false },
        onSaved = { created -> created?.let { ui.register(it); navController.openMusic(ui, it) } })

    if (showSortSheet && options.isNotEmpty()) {
        LibrarySortBottomSheet(
            title = stringResource(R.string.library_cd_sort_options),
            options = options,
            selectedOption = selectedSort,
            onDismiss = { showSortSheet = false },
            onOptionSelected = { option -> sortKeys = sortKeys + (currentTab.storageKey to option.storageKey) },
            showViewToggle = currentTab == LibraryTabId.ALBUMS,
            viewSectionTitle = stringResource(R.string.view_section),
            viewToggleLabel = stringResource(R.string.view_as_list),
            viewToggleChecked = albumsAsList,
            onViewToggleChange = { albumsAsList = it },
        )
    }
}

@Composable
private fun PlaylistsTab(
    playlists: List<Music>,
    bottom: Dp,
    open: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
    onCreatePlaylist: () -> Unit = {},
) {
    if (playlists.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, bottom = bottom),
            contentAlignment = Alignment.Center,
        ) {
            GlassEmptyState(
                title = stringResource(R.string.library_tab_playlists),
                subtitle = stringResource(R.string.library_cd_create_new_playlist),
                icon = Icons.Rounded.LibraryMusic,
                actionLabel = stringResource(R.string.library_action_new),
                onAction = onCreatePlaylist,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(fr.spotifeur.presentation.components.listSpacing()),
    ) {
        items(playlists, key = Music::id, contentType = { "playlist_row" }) { item ->
            PlaylistItem(
                playlist = item.toPlaylist(),
                onClick = { open(item) },
                onLongPress = { onLongPress(item) },
            )
        }
    }
}

@Composable
private fun AlbumsTab(
    albums: List<Music>,
    asList: Boolean,
    ui: PlayerViewModel,
    bottom: Dp,
    open: (Music) -> Unit,
    onLongPress: (Music) -> Unit,
) {
    val motion = LocalGlassMotion.current
    AnimatedContent(
        targetState = asList,
        transitionSpec = {
            fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) togetherWith
                fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
        },
        label = "albumsViewToggle",
    ) { showAsList ->
        if (showAsList) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(fr.spotifeur.presentation.components.listSpacing()),
            ) {
                items(albums, key = Music::id, contentType = { "album_row" }) { item ->
                    AlbumListItem(
                        album = item.toAlbum(),
                        albumColorSchemePairFlow = ui.getAlbumColorSchemeFlow(item.imageUrl.orEmpty()),
                        onClick = { open(item) },
                        onLongPress = { onLongPress(item) },
                        useGlass = true,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(if (fr.spotifeur.presentation.components.LocalCompactLists.current) 8.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(if (fr.spotifeur.presentation.components.LocalCompactLists.current) 8.dp else 14.dp),
            ) {
                items(albums, key = Music::id, contentType = { "album_grid" }) { item ->
                    AlbumGridItemRedesigned(
                        album = item.toAlbum(),
                        albumColorSchemePairFlow = ui.getAlbumColorSchemeFlow(item.imageUrl.orEmpty()),
                        onClick = { open(item) },
                        onLongPress = { onLongPress(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistsTab(artists: List<Music>, bottom: Dp, open: (Music) -> Unit, onLongPress: (Music) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(fr.spotifeur.presentation.components.listSpacing()),
    ) {
        items(artists, key = Music::id, contentType = { "artist_row" }) { item ->
            ArtistListItem(artist = item.toArtist(), onClick = { open(item) }, onLongPress = { onLongPress(item) }, useGlass = true)
        }
    }
}

@Composable
private fun LikedTab(
    model: SpotifeurModel,
    ui: PlayerViewModel,
    navController: NavHostController,
    content: HomeLibrary,
    bottom: Dp,
) {
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val saved by model.favorites.collectAsStateWithLifecycle()
    val songs = remember(content.savedTracks, saved) { content.savedTracks.map { it.toSong(it.id in saved) } }
    var selected by remember { mutableStateOf<Song?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(listState, content.savedTracksLoaded, content.savedTrackUris.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (last >= songs.size - 12 && content.savedTracksLoaded < content.savedTrackUris.size) model.loadMoreSavedTracks()
            }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(fr.spotifeur.presentation.components.listSpacing()),
    ) {
        itemsIndexed(songs, key = { index, song -> "$index-${song.id}" }, contentType = { _, _ -> "liked_song" }) { _, song ->
            val current = stable.currentSong?.id == song.id
            EnhancedSongListItem(
                song = song,
                isPlaying = current && stable.isPlaying,
                isCurrentSong = current,
                useGlass = true,
                onMoreOptionsClick = { selected = it },
                onLongPress = { selected = song },
                onClick = { ui.playSongs(songs, song, ui.likedSongs.title) },
            )
        }
    }
    SongOptionsHost(ui, navController, selected, songs, ui.likedSongs.title) { selected = null }
}

@Composable
private fun LocalTab(
    model: SpotifeurModel,
    ui: PlayerViewModel,
    navController: NavHostController,
    tracks: List<Music>,
    title: String,
    bottom: Dp,
) {
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(model.localLibrary.hasPermission()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        if (granted) model.refreshLocalTracks()
    }
    val songs = remember(tracks) { tracks.map { it.toSong() } }
    var selected by remember { mutableStateOf<Song?>(null) }
    when {
        !allowed -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, bottom = bottom),
            contentAlignment = Alignment.Center,
        ) {
            GlassEmptyState(
                title = title,
                subtitle = stringResource(R.string.local_permission_title),
                icon = Icons.Rounded.FolderOpen,
                actionLabel = stringResource(R.string.local_permission_action),
                onAction = { request.launch(LocalLibrary.PERMISSION) },
            )
        }
        songs.isEmpty() -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, bottom = bottom),
            contentAlignment = Alignment.Center,
        ) {
            GlassEmptyState(
                title = title,
                subtitle = stringResource(R.string.local_empty),
                icon = Icons.Rounded.FolderOpen,
            )
        }
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(fr.spotifeur.presentation.components.listSpacing()),
        ) {
            items(songs, key = { it.id }, contentType = { "local_song" }) { song ->
                val current = stable.currentSong?.id == song.id
                EnhancedSongListItem(
                    song = song,
                    isPlaying = current && stable.isPlaying,
                    isCurrentSong = current,
                    useGlass = true,
                    onMoreOptionsClick = { selected = it },
                    onLongPress = { selected = song },
                    onClick = { ui.playSongs(songs, song, title) },
                )
            }
        }
    }
    SongOptionsHost(ui, navController, selected, songs, title) { selected = null }
}

@Composable
private fun DownloadsTab(
    ui: PlayerViewModel,
    navController: NavHostController,
    title: String,
    bottom: Dp,
) {
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val requests by ui.downloadCollections.collectAsStateWithLifecycle()
    val entries = remember(requests) { requests.values.sortedBy { it.collection.item.title.lowercase() } }
    val singles = remember(entries) { entries.filter { it.collection.item.kind == MusicKind.Track } }
    val songs = remember(singles) { singles.filter { it.isComplete }.map { it.collection.item.toSong() } }
    val groups = remember(entries) {
        listOf(
            R.string.downloads_playlists to entries.filter { it.collection.item.kind != MusicKind.Track && it.collection.item.kind != MusicKind.Album },
            R.string.downloads_albums to entries.filter { it.collection.item.kind == MusicKind.Album },
        )
    }
    var selected by remember { mutableStateOf<Song?>(null) }
    var options by remember { mutableStateOf<Music?>(null) }
    if (entries.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, bottom = bottom),
            contentAlignment = Alignment.Center,
        ) {
            GlassEmptyState(
                title = title,
                subtitle = stringResource(R.string.downloads_empty),
                icon = Icons.Rounded.Download,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(fr.spotifeur.presentation.components.listSpacing()),
    ) {
        groups.forEach { (heading, group) ->
            if (group.isNotEmpty()) item(key = "heading:$heading", contentType = "downloads_heading") {
                Text(
                    text = stringResource(heading),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    style = GlassTypography.sectionTitle,
                    color = GlassTokens.TextPrimary,
                )
            }
            items(group, key = { it.collection.item.id }, contentType = { "download_collection" }) { entry ->
                val item = entry.collection.item
                Column {
                    if (item.kind == MusicKind.Album) AlbumListItem(
                        album = item.toAlbum().copy(songCount = entry.total),
                        albumColorSchemePairFlow = ui.getAlbumColorSchemeFlow(item.imageUrl.orEmpty()),
                        onClick = { navController.openMusic(ui, item) },
                        onLongPress = { options = item },
                        useGlass = true,
                    )
                    else PlaylistItem(playlist = item.toPlaylist().copy(description = formatSongCount(entry.total)),
                        onClick = { navController.openMusic(ui, item) }, onLongPress = { options = item })
                    fr.spotifeur.presentation.components.CollectionDownloadProgress(ui, item)
                }
            }
        }
        if (singles.isNotEmpty()) item(key = "single_heading", contentType = "downloads_heading") {
            Text(
                text = stringResource(R.string.downloads_singles),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                style = GlassTypography.sectionTitle,
                color = GlassTokens.TextPrimary,
            )
        }
        items(singles, key = { it.collection.item.id }, contentType = { "download_song" }) { entry ->
            val song = entry.collection.item.toSong()
            val current = stable.currentSong?.id == song.id
            Column {
                EnhancedSongListItem(
                    song = song,
                    isPlaying = current && stable.isPlaying,
                    isCurrentSong = current,
                    useGlass = true,
                    onMoreOptionsClick = { selected = it },
                    onLongPress = { selected = song },
                    onClick = { if (entry.isComplete) ui.playSongs(songs, song, title) },
                )
                fr.spotifeur.presentation.components.CollectionDownloadProgress(ui, entry.collection.item)
            }
        }
    }
    SongOptionsHost(ui, navController, selected, songs, title) { selected = null }
    MusicOptionsHost(ui, navController, options) { options = null }
}
