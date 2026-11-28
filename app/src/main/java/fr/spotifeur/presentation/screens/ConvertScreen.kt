package fr.spotifeur.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.ConversionMatching
import fr.spotifeur.data.ConversionRow
import fr.spotifeur.data.MatchState
import fr.spotifeur.data.Music
import fr.spotifeur.data.PlaylistConversion
import fr.spotifeur.data.PlaylistKind
import fr.spotifeur.data.source
import fr.spotifeur.presentation.components.SmartImage
import fr.spotifeur.presentation.components.SmartImageCompactListTargetSize
import fr.spotifeur.presentation.components.SourceBadge
import fr.spotifeur.presentation.navigation.openMusic
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassBottomSheet
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle
import fr.spotifeur.utils.formatDuration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun playlistKindName(kind: PlaylistKind): String = stringResource(when (kind) {
    PlaylistKind.Spotify -> R.string.search_source_spotify
    PlaylistKind.YouTubeMusic -> R.string.search_source_youtube
    PlaylistKind.MultiService -> R.string.badge_local
})

@Composable
private fun PlaylistKindIcon(kind: PlaylistKind, modifier: Modifier = Modifier, tint: Color = GlassTokens.VioletHighlight) = when (kind) {
    PlaylistKind.Spotify -> Icon(painterResource(R.drawable.ic_source_spotify), null, modifier, tint = tint)
    PlaylistKind.YouTubeMusic -> Icon(painterResource(R.drawable.ic_source_youtube_music), null, modifier, tint = tint)
    PlaylistKind.MultiService -> Icon(Icons.Rounded.LibraryMusic, null, modifier, tint = tint)
}

/** "Convert to…": the destinations a playlist can go to, with the account each one needs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConvertTargetSheet(model: SpotifeurModel, item: Music, onDismiss: () -> Unit, onPick: (PlaylistKind) -> Unit) {
    val google by model.youTubeAccount.collectAsStateWithLifecycle()
    val discovery by model.discovery.collectAsStateWithLifecycle()
    val targets = remember(item.id, google, discovery.spotifyEnabled) { model.conversionTargets(item) }
    GlassBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.convert_to),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            targets.forEach { (kind, available) ->
                GlassCard(
                    onClick = { onPick(kind) },
                    enabled = available,
                    shape = GlassShapes.md,
                    tier = if (available) GlassTier.Standard else GlassTier.Subtle,
                    borderBrush = if (available) GlassTokens.SpecularBorderBrush else GlassTokens.SubtleBorderBrush,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlaylistKindIcon(kind, Modifier.size(28.dp))
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text(playlistKindName(kind), style = MaterialTheme.typography.titleMedium, color = GlassTokens.TextPrimary)
                            Text(
                                text = stringResource(when {
                                    kind == PlaylistKind.MultiService -> R.string.convert_target_multi
                                    !available && kind == PlaylistKind.Spotify -> R.string.convert_needs_spotify
                                    !available -> R.string.convert_needs_google
                                    kind == PlaylistKind.Spotify -> R.string.convert_target_spotify
                                    else -> R.string.convert_target_youtube
                                }),
                                style = MaterialTheme.typography.bodySmall,
                                color = GlassTokens.TextSecondary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.size(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConvertScreen(model: SpotifeurModel, navController: NavHostController, playlistId: String, targetKey: String) {
    val ui = model.ui
    val source = remember(playlistId) { ui.entity(playlistId) }
    val target = remember(targetKey) { PlaylistKind.fromKey(targetKey) }
    if (source == null || target == null) {
        LaunchedEffect(Unit) { navController.popBackStack() }
        return
    }
    LaunchedEffect(playlistId, target) { model.startConversion(source, target) }
    val conversion by model.conversion.collectAsStateWithLifecycle()
    val session = conversion?.takeIf { it.source.id == playlistId && it.target == target }
    fun leave() { model.endConversion(); navController.popBackStack() }
    BackHandler { leave() }
    SpotifeurStatusBarStyle(
        color = Color.Transparent,
        useDarkIcons = false,
        navigationColor = Color.Transparent,
        useDarkNavigationIcons = false,
    )
    GlassBackdrop(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = GlassTokens.TextPrimary,
                        navigationIconContentColor = GlassTokens.TextPrimary,
                    ),
                    title = {
                        Column {
                            Text(stringResource(R.string.convert_title), fontWeight = FontWeight.Bold, color = GlassTokens.TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = source.title,
                                    modifier = Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GlassTokens.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = GlassTokens.VioletHighlight,
                                    modifier = Modifier.padding(horizontal = 6.dp).size(14.dp),
                                )
                                PlaylistKindIcon(target, Modifier.size(14.dp))
                                Text(
                                    text = playlistKindName(target),
                                    modifier = Modifier.padding(start = 4.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GlassTokens.TextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        GlassCircleIconButton(
                            onClick = ::leave,
                            contentDescription = stringResource(R.string.action_cancel),
                            size = 40.dp,
                            tier = GlassTier.Subtle,
                            borderBrush = GlassTokens.SpecularBorderBrush,
                            modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    },
                )
            },
        ) { inner ->
            if (session == null) {
                Box(Modifier.padding(inner).fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = GlassTokens.VioletHighlight,
                        trackColor = Color.White.copy(alpha = 0.14f),
                    )
                }
            } else ConversionContent(model, navController, session, inner)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConversionContent(model: SpotifeurModel, navController: NavHostController, session: PlaylistConversion, inner: PaddingValues) {
    val state by session.state.collectAsState()
    val createFailed = stringResource(R.string.convert_failed)
    val youTubeRefused = stringResource(R.string.youtube_refused)
    val createdMessage = stringResource(R.string.convert_done)
    var onlyReview by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.created) {
        val created = state.created ?: return@LaunchedEffect
        model.showMessage(createdMessage.format(created.title))
        model.endConversion()
        navController.popBackStack()
        navController.openMusic(model.ui, created)
    }
    LaunchedEffect(state.toReview) { if (state.toReview == 0) onlyReview = false }
    val rows = if (onlyReview) state.rows.filter { it.needsReview } else state.rows
    // The mini player floats over the bottom of the screen while something is loaded.
    val hasSong by model.ui.derivedHasSong.collectAsStateWithLifecycle()
    Column(Modifier.padding(inner).fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "header") {
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassTextField(
                        value = state.name,
                        onValueChange = session::rename,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !state.creating,
                        label = stringResource(R.string.playlist_name),
                    )
                    when {
                        state.reading -> {
                            Text(stringResource(R.string.convert_reading), style = MaterialTheme.typography.bodyMedium, color = GlassTokens.TextSecondary)
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                                color = GlassTokens.VioletPrimary,
                                trackColor = Color.White.copy(alpha = 0.12f),
                            )
                        }
                        state.loadError != null -> Text(stringResource(R.string.convert_read_failed), color = GlassTokens.TextError)
                        !state.finished -> {
                            Text(stringResource(R.string.convert_searching, state.searched, state.rows.size), style = MaterialTheme.typography.bodyMedium, color = GlassTokens.TextSecondary)
                            LinearProgressIndicator(
                                progress = { if (state.rows.isEmpty()) 0f else state.searched.toFloat() / state.rows.size },
                                modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                                color = GlassTokens.VioletPrimary,
                                trackColor = Color.White.copy(alpha = 0.12f),
                            )
                        }
                        else -> Text(stringResource(R.string.convert_summary, state.tracks.size, state.rows.size), style = MaterialTheme.typography.bodyMedium, color = GlassTokens.TextSecondary)
                    }
                    if (state.toReview > 0) {
                        GlassCard(
                            onClick = { onlyReview = !onlyReview },
                            shape = GlassShapes.pill,
                            tier = if (onlyReview) GlassTier.Accent else GlassTier.Subtle,
                            borderBrush = if (onlyReview) GlassTokens.VioletBorderBrush else GlassTokens.SpecularBorderBrush,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (onlyReview) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = GlassTokens.VioletHighlight, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = stringResource(R.string.convert_to_review, state.toReview),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (onlyReview) GlassTokens.VioletHighlight else GlassTokens.TextPrimary,
                                )
                            }
                        }
                    }
                }
            }
            items(rows, key = { it.position }) { row ->
                ConversionRowItem(row, enabled = !state.creating, onOpen = { picking = row.position },
                    onRemove = { session.remove(row.position) }, onRestore = { session.restore(row.position) })
            }
        }
        GlassSurface(
            shape = GlassShapes.sheetTop,
            tier = GlassTier.Elevated,
            borderBrush = GlassTokens.SpecularBorderBrush,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .navigationBarsPadding()
                    .padding(bottom = if (hasSong) fr.spotifeur.presentation.components.MiniPlayerHeight else 0.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.error?.let { message ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(message, Modifier.weight(1f), color = GlassTokens.TextError, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = session::dismissError) { Text(stringResource(R.string.action_ok), color = GlassTokens.VioletHighlight) }
                    }
                }
                if (state.creating) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                        color = GlassTokens.VioletPrimary,
                        trackColor = Color.White.copy(alpha = 0.12f),
                    )
                }
                GlassButton(
                    onClick = {
                        session.create(
                            creator = { name, tracks -> model.createConverted(session.target, name, tracks) },
                            failed = { failure ->
                                val status = (failure as? fr.spotifeur.data.youtube.YouTubeFailure)?.status
                                if (status == "403" || status == "429") youTubeRefused
                                else failure.message?.takeIf(String::isNotBlank) ?: createFailed
                            },
                        )
                    },
                    enabled = state.finished && state.tracks.isNotEmpty() && !state.creating && state.name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.convert_create, fr.spotifeur.utils.formatSongCount(state.tracks.size)))
                }
            }
        }
    }
    picking?.let { position ->
        state.rows.firstOrNull { it.position == position }?.let { row ->
            MatchPickerSheet(model, session, row) { picking = null }
        }
    }
}

@Composable
private fun ConversionRowItem(row: ConversionRow, enabled: Boolean, onOpen: () -> Unit, onRemove: () -> Unit, onRestore: () -> Unit) {
    val containerColor = when {
        row.removed -> GlassTokens.FillSubtleFallback
        row.needsReview && row.choice == null -> GlassTokens.FillErrorFallback
        row.needsReview -> GlassTokens.FillAccentFallback
        else -> null
    }
    val borderBrush = when {
        row.removed -> GlassTokens.SubtleBorderBrush
        row.needsReview && row.choice == null -> GlassTokens.ErrorBorderBrush
        row.needsReview -> GlassTokens.VioletBorderBrush
        else -> GlassTokens.SpecularBorderBrush
    }
    val content = when {
        row.removed -> GlassTokens.TextMuted
        row.needsReview && row.choice == null -> GlassTokens.TextError
        row.needsReview -> GlassTokens.VioletHighlight
        else -> GlassTokens.TextPrimary
    }
    val strike = if (row.removed) TextDecoration.LineThrough else null
    GlassCard(
        onClick = onOpen,
        enabled = enabled && row.state != MatchState.Searching,
        shape = GlassShapes.md,
        tier = if (row.removed) GlassTier.Subtle else GlassTier.Standard,
        containerColor = containerColor,
        borderBrush = borderBrush,
        contentPadding = PaddingValues(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
        modifier = Modifier.fillMaxWidth().alpha(if (row.removed) 0.65f else 1f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (row.state != MatchState.Same) Row(verticalAlignment = Alignment.CenterVertically) {
                    SourceBadge(row.original.source, Modifier.padding(end = 6.dp))
                    Text(
                        text = "${row.original.title} · ${row.original.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = strike,
                        color = GlassTokens.TextSecondary,
                    )
                }
                val choice = row.choice
                when {
                    row.state == MatchState.Searching -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = GlassTokens.VioletHighlight,
                            trackColor = Color.White.copy(alpha = 0.14f),
                        )
                        Text(stringResource(R.string.convert_row_searching), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium, color = GlassTokens.TextSecondary)
                    }
                    choice != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        SmartImage(
                            model = choice.imageUrl,
                            contentDescription = null,
                            shape = GlassShapes.xs,
                            targetSize = SmartImageCompactListTargetSize,
                            modifier = Modifier.size(42.dp),
                        )
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(choice.title, style = MaterialTheme.typography.titleSmall, color = GlassTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, textDecoration = strike)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SourceBadge(choice.source, Modifier.padding(end = 6.dp))
                                Text(choice.subtitle, style = MaterialTheme.typography.bodySmall, color = GlassTokens.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (row.reviewed && !row.removed) {
                            Icon(Icons.Rounded.Check, null, tint = GlassTokens.VioletHighlight, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                        }
                    }
                    else -> Text(
                        text = stringResource(if (row.failed) R.string.convert_row_failed else R.string.convert_row_missing),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = content,
                    )
                }
                if (row.needsReview) {
                    Text(
                        text = stringResource(if (row.choice == null) R.string.convert_row_choose else R.string.convert_row_check),
                        style = MaterialTheme.typography.labelMedium,
                        color = content,
                    )
                }
            }
            if (row.state != MatchState.Searching) {
                if (row.removed) {
                    GlassCircleIconButton(
                        onClick = onRestore,
                        enabled = enabled,
                        contentDescription = stringResource(R.string.convert_restore),
                        size = 36.dp,
                        tier = GlassTier.Subtle,
                    ) { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else {
                    GlassCircleIconButton(
                        onClick = onRemove,
                        enabled = enabled,
                        contentDescription = stringResource(R.string.convert_remove),
                        size = 36.dp,
                        tier = GlassTier.Subtle,
                    ) { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

/** The matches found for a track, a search of the destination, and keeping or leaving out the track. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchPickerSheet(model: SpotifeurModel, session: PlaylistConversion, row: ConversionRow, onDismiss: () -> Unit) {
    val initial = remember(row.position) { ConversionMatching.searchText(row.original) }
    var query by remember(row.position) { mutableStateOf(initial) }
    var results by remember(row.position) { mutableStateOf<List<Music>?>(null) }
    var loading by remember { mutableStateOf(false) }
    val searchSource = when (session.target) {
        PlaylistKind.Spotify -> SpotifeurModel.TRACKS_SPOTIFY
        PlaylistKind.YouTubeMusic -> SpotifeurModel.TRACKS_YOUTUBE
        PlaylistKind.MultiService -> null
    }
    LaunchedEffect(query) {
        if (searchSource == null || query == initial || query.trim().length < 2) { results = null; loading = false; return@LaunchedEffect }
        delay(350)
        loading = true
        try { results = model.searchTracks(query, searchSource) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { results = emptyList() }
        finally { loading = false }
    }
    // Lazy list keys must be unique: a search can return the same track twice.
    val shown = (results ?: row.candidates).distinctBy(Music::id)
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.padding(start = 4.dp)) {
                Text(
                    text = row.original.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = GlassTokens.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SourceBadge(row.original.source, Modifier.padding(end = 6.dp))
                    Text(
                        text = listOfNotNull(
                            row.original.subtitle.takeIf(String::isNotBlank),
                            row.original.album.takeIf(String::isNotBlank),
                            row.original.durationMs.takeIf { it > 0 }?.let { formatDuration(it.toLong()) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlassTokens.TextSecondary,
                    )
                }
            }
            if (searchSource != null) {
                GlassTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    shape = GlassShapes.pill,
                    label = stringResource(R.string.convert_search_on, playlistKindName(session.target)),
                )
            }
            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                    color = GlassTokens.VioletPrimary,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (shown.isEmpty() && !loading && searchSource != null) item {
                    Text(stringResource(R.string.convert_no_candidates), Modifier.padding(12.dp), color = GlassTokens.TextSecondary)
                }
                items(shown, key = { it.id }) { candidate ->
                    val selected = candidate.id == row.choice?.id
                    GlassCard(
                        onClick = { session.choose(row.position, candidate); onDismiss() },
                        shape = GlassShapes.md,
                        tier = if (selected) GlassTier.Accent else GlassTier.Subtle,
                        borderBrush = if (selected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = selected,
                                onClick = { session.choose(row.position, candidate); onDismiss() },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = GlassTokens.VioletHighlight,
                                    unselectedColor = GlassTokens.TextSecondary,
                                ),
                            )
                            SmartImage(
                                model = candidate.imageUrl,
                                contentDescription = null,
                                shape = GlassShapes.xs,
                                targetSize = SmartImageCompactListTargetSize,
                                modifier = Modifier.size(44.dp),
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(candidate.title, style = MaterialTheme.typography.bodyLarge, color = GlassTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SourceBadge(candidate.source, Modifier.padding(end = 6.dp))
                                    Text(
                                        text = listOfNotNull(
                                            candidate.subtitle.takeIf(String::isNotBlank),
                                            candidate.durationMs.takeIf { it > 0 }?.let { formatDuration(it.toLong()) },
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GlassTokens.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            GlassCircleIconButton(
                                onClick = { model.play(listOf(candidate), 0) },
                                contentDescription = stringResource(R.string.convert_listen),
                                size = 36.dp,
                                tier = GlassTier.Subtle,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (row.removed) GlassOutlinedButton(onClick = { session.restore(row.position); onDismiss() }) { Text(stringResource(R.string.convert_restore)) }
                else GlassOutlinedButton(onClick = { session.remove(row.position); onDismiss() }) { Text(stringResource(R.string.convert_remove)) }
                if (row.needsReview && row.choice != null) GlassButton(onClick = { session.confirm(row.position); onDismiss() }) {
                    Text(stringResource(R.string.convert_keep_match))
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}
