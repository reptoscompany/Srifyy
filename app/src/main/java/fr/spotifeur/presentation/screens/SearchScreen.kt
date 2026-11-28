package fr.spotifeur.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import fr.spotifeur.presentation.components.LocalTrackSwipe
import fr.spotifeur.presentation.components.TrackSwipeAction
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import fr.spotifeur.data.model.SearchFilterType
import fr.spotifeur.data.model.Song
import fr.spotifeur.data.model.toAlbum
import fr.spotifeur.data.model.toArtist
import fr.spotifeur.data.model.toPlaylist
import fr.spotifeur.data.model.toSong
import fr.spotifeur.presentation.components.MiniPlayerHeight
import fr.spotifeur.presentation.components.MusicOptionsHost
import fr.spotifeur.presentation.components.SongOptionsHost
import fr.spotifeur.presentation.components.resolveMainScreenBottomGradientHeight
import fr.spotifeur.presentation.components.subcomps.EnhancedSongListItem
import fr.spotifeur.presentation.navigation.Screen
import fr.spotifeur.presentation.navigation.navigateSafely
import fr.spotifeur.presentation.navigation.openMusic
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassEmptyState
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle
import kotlinx.coroutines.flow.distinctUntilChanged

private fun SearchFilterType.kind(): MusicKind? = when (this) {
    SearchFilterType.ALL -> null
    SearchFilterType.SONGS -> MusicKind.Track
    SearchFilterType.ALBUMS -> MusicKind.Album
    SearchFilterType.ARTISTS -> MusicKind.Artist
    SearchFilterType.PLAYLISTS -> MusicKind.Playlist
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    model: SpotifeurModel,
    navController: NavHostController,
    paddingValues: PaddingValues,
    onSearchBarActiveChange: (Boolean) -> Unit,
) {
    val ui = model.ui
    val discovery by model.discovery.collectAsStateWithLifecycle()
    val history by ui.searchHistory.collectAsStateWithLifecycle()
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val navBarCompactMode by ui.navBarCompactMode.collectAsStateWithLifecycle()
    val saved by model.favorites.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf(discovery.query) }
    var filter by rememberSaveable { mutableStateOf(SearchFilterType.ALL) }
    var selected by remember { mutableStateOf<Song?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val statusBarTopInset = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val colorScheme = MaterialTheme.colorScheme
    val appSettings by ui.settings.collectAsStateWithLifecycle()
    val showSources = appSettings.showSearchSources
    // With the choice hidden, every search reads all sources.
    LaunchedEffect(showSources) {
        if (!showSources && discovery.source != fr.spotifeur.SearchSource.All) model.setSearchSource(fr.spotifeur.SearchSource.All)
    }
    val results = remember(discovery.results, filter) {
        val kind = filter.kind()
        discovery.results.filter { kind == null || it.kind == kind }
    }
    val songs = remember(results, saved) { results.filter { it.kind == MusicKind.Track }.map { it.toSong(it.id in saved) } }
    val listState = rememberLazyListState()
    // Recent searches follow the "Swipe right" setting of track rows.
    val swipeRight = LocalTrackSwipe.current?.right
    // The recent search last tapped: highlighted, and left where it is in the list.
    var selectedHistoryKey by rememberSaveable { mutableStateOf<String?>(null) }
    val rememberResult: (Music) -> Unit = {
        // A result opened from a new search goes to the top of the recent searches.
        ui.rememberSearchResult(it)
        selectedHistoryKey = null
    }
    val open: (Music) -> Unit = {
        rememberResult(it)
        navController.openMusic(ui, it)
    }
    val playFromHistory: (Music) -> Unit = { item ->
        selectedHistoryKey = historyKey(item)
        if (item.kind == MusicKind.Track) item.toSong(item.id in saved).let { song -> ui.playSongs(listOf(song), song, item.title) }
        else navController.openMusic(ui, item)
    }
    var optionsFor by remember { mutableStateOf<Music?>(null) }
    val showOptions: (Music) -> Unit = {
        // The long-click handler of the card already vibrates.
        optionsFor = it
    }
    LaunchedEffect(listState, results.size, discovery.hasMore) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last -> if (discovery.hasMore && last >= listState.layoutInfo.totalItemsCount - 6) model.searchNext() }
    }

    SpotifeurStatusBarStyle(
        color = GlassTokens.CanvasBlack,
        useDarkIcons = false,
        navigationColor = Color.Transparent,
        useDarkNavigationIcons = false,
    )

    val bottomPadding = paddingValues.calculateBottomPadding() + MiniPlayerHeight + 24.dp

    GlassBackdrop(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = statusBarTopInset + 10.dp, end = 16.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        model.search(it)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) onSearchBarActiveChange(false) },
                    placeholder = stringResource(R.string.search_placeholder),
                    shape = GlassShapes.pill,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search_cd_search_icon),
                            tint = GlassTokens.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            val clearInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    model.search("")
                                },
                                interactionSource = clearInteraction,
                                modifier = Modifier
                                    .size(32.dp)
                                    .glassPressScale(clearInteraction)
                                    .clip(CircleShape)
                                    .background(GlassTokens.FillAccent)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.search_cd_clear_search_query),
                                    tint = GlassTokens.TextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            model.search(searchQuery, false)
                            keyboard?.hide()
                        }
                    ),
                )
                val settingsCd = stringResource(R.string.library_cd_open_settings)
                GlassCircleIconButton(
                    onClick = { navController.navigateSafely(Screen.Settings.route) },
                    contentDescription = settingsCd,
                    size = 48.dp,
                    tier = GlassTier.Elevated,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rounded_settings_24),
                        contentDescription = null,
                        tint = GlassTokens.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            val motion = LocalGlassMotion.current
            AnimatedContent(
                targetState = searchQuery.isBlank(),
                transitionSpec = {
                    fadeIn(motion.spec(GlassMotionSpecs.StandardFloat)) togetherWith
                        fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
                },
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                label = "searchScreenMode",
            ) { isBlankQuery ->
                Column(Modifier.fillMaxSize()) {
                    if (isBlankQuery) {
                        if (history.isNotEmpty()) {
                            SearchResultHistoryList(
                                items = history,
                                selectedKey = selectedHistoryKey,
                                playingTrackId = stable.currentSong?.id,
                                savedIds = saved,
                                swipeAction = { historySwipeAction(swipeRight, it) },
                                onOpen = playFromHistory,
                                onSwipe = { item, action ->
                                    when (action) {
                                        // As the menus: a track, or the tracks of an album, artist or playlist.
                                        TrackSwipeAction.ADD_TO_QUEUE -> ui.addItemToQueue(item)
                                        TrackSwipeAction.PLAY_NEXT -> ui.addItemNext(item)
                                        TrackSwipeAction.LIKE -> ui.toggleSavedWithMessage(item)
                                        else -> Unit
                                    }
                                },
                                onDelete = ui::forgetSearch,
                                onClearAll = ui::clearSearchHistory,
                                bottomPadding = bottomPadding,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = bottomPadding),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassEmptyState(
                                    title = stringResource(R.string.search_discover_title),
                                    subtitle = stringResource(R.string.search_discover_subtitle),
                                    icon = Icons.Rounded.Search,
                                )
                            }
                        }
                    } else {
                        // Everything at once by default; one catalogue, or the device, when the choice is shown (Settings -> Behavior).
                        val sources = fr.spotifeur.SearchSource.entries.filter { it != fr.spotifeur.SearchSource.Spotify || discovery.spotifyEnabled }
                        AnimatedVisibility(
                            visible = showSources,
                            enter = fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) +
                                expandVertically(animationSpec = motion.spec(GlassMotionSprings.standard())),
                            exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                                shrinkVertically(animationSpec = motion.spec(GlassMotionSprings.standard())),
                        ) {
                            GlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                shape = GlassShapes.pill,
                                tier = GlassTier.Subtle,
                                includeSheen = false,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    sources.forEach { source ->
                                        val sourceSelected = discovery.activeSource == source
                                        val sourceInteraction = remember { MutableInteractionSource() }
                                        val pillBg by animateColorAsState(
                                            targetValue = if (sourceSelected) GlassTokens.FillAccent else Color.Transparent,
                                            animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                                            label = "searchSourceBg_${source.name}",
                                        )
                                        val pillTextColor by animateColorAsState(
                                            targetValue = if (sourceSelected) GlassTokens.TextPrimary else GlassTokens.TextSecondary,
                                            animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                                            label = "searchSourceText_${source.name}",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .glassPressScale(sourceInteraction)
                                                .clip(GlassShapes.pill)
                                                .background(pillBg, GlassShapes.pill)
                                                .then(
                                                    if (sourceSelected) {
                                                        Modifier.border(1.dp, GlassTokens.VioletBorderBrush, GlassShapes.pill)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable(
                                                    interactionSource = sourceInteraction,
                                                    indication = null,
                                                ) { model.setSearchSource(source) }
                                                .padding(horizontal = 8.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    when (source) {
                                                        fr.spotifeur.SearchSource.All -> R.string.search_source_all
                                                        fr.spotifeur.SearchSource.Spotify -> R.string.search_source_spotify
                                                        fr.spotifeur.SearchSource.YouTubeMusic -> R.string.search_source_youtube_short
                                                        fr.spotifeur.SearchSource.Local -> R.string.search_source_device
                                                    }
                                                ),
                                                style = GlassTypography.chipLabel,
                                                fontWeight = if (sourceSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = pillTextColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SearchFilterType.entries.forEach { type ->
                                SearchFilterChip(type, filter, { filter = it })
                            }
                        }
                        val resultStateKey = when {
                            discovery.error != null && results.isEmpty() -> 0
                            results.isEmpty() && discovery.loading -> 1
                            results.isEmpty() -> 2
                            else -> 3
                        }
                        AnimatedContent(
                            targetState = resultStateKey,
                            transitionSpec = {
                                fadeIn(motion.spec(GlassMotionSpecs.StandardFloat)) togetherWith
                                    fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "searchResultBodyState",
                        ) { stateKey ->
                            when (stateKey) {
                                0 -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = bottomPadding),
                                    contentAlignment = Alignment.Center
                                ) {
                                    GlassEmptyState(
                                        title = stringResource(R.string.search_nothing_found),
                                        subtitle = discovery.error.orEmpty(),
                                        icon = Icons.Rounded.Search,
                                        isError = true,
                                    )
                                }
                                1 -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = 48.dp),
                                    contentAlignment = Alignment.TopCenter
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
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    EmptySearchResults(searchQuery = searchQuery, colorScheme = colorScheme)
                                }
                                else -> LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        top = 4.dp,
                                        bottom = bottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    // "All": one list, most relevant first, kinds and sources mixed, as Spotify's own search.
                                    // A kind filter: that kind only, in the same order.
                                    items(results, key = { "${it.kind}-${it.id}" }, contentType = { it.kind }) { item ->
                                        when (item.kind) {
                                            MusicKind.Track -> {
                                                val song = item.toSong(item.id in saved)
                                                val current = stable.currentSong?.id == song.id
                                                EnhancedSongListItem(
                                                    song = song,
                                                    isPlaying = current && stable.isPlaying,
                                                    isCurrentSong = current,
                                                    onMoreOptionsClick = { selected = it },
                                                    onLongPress = { selected = song },
                                                    onClick = {
                                                        rememberResult(item)
                                                        ui.playSongs(songs, song, searchQuery)
                                                    },
                                                    showSourceBadge = true,
                                                    useGlass = true,
                                                )
                                            }
                                            MusicKind.Album -> SearchResultAlbumItem(
                                                album = item.toAlbum(),
                                                onOpenClick = { open(item) },
                                                onPlayClick = { ui.shuffleItem(item) },
                                                onLongPress = { showOptions(item) },
                                            )
                                            MusicKind.Artist -> SearchResultArtistItem(
                                                artist = item.toArtist(),
                                                onOpenClick = { open(item) },
                                                onPlayClick = { ui.shuffleItem(item) },
                                                onLongPress = { showOptions(item) },
                                            )
                                            else -> SearchResultPlaylistItem(
                                                playlist = item.toPlaylist(),
                                                onOpenClick = { open(item) },
                                                onPlayClick = { ui.shuffleItem(item) },
                                                onLongPress = { showOptions(item) },
                                            )
                                        }
                                    }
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
                .background(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.2f to Color.Transparent,
                            0.78f to GlassTokens.CanvasBlack.copy(alpha = 0.88f),
                            1.0f to GlassTokens.CanvasBlack
                        )
                    )
                )
        )
    }
    SongOptionsHost(ui, navController, selected, songs, searchQuery) { selected = null }
    MusicOptionsHost(ui, navController, optionsFor) { optionsFor = null }
}
