package fr.spotifeur.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.Music
import fr.spotifeur.ui.glass.GlassBottomSheet
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Searches tracks and adds them to [playlist]. A Spotify playlist takes Spotify tracks and local
 * files; a multi-service playlist also takes YouTube Music tracks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTracksSheet(
    model: SpotifeurModel,
    playlist: Music,
    target: fr.spotifeur.data.PlaylistKind,
    onAddLocal: (List<Music>) -> Unit,
    onAddRemote: suspend (List<Music>) -> Unit,
    onDismiss: () -> Unit,
) {
    val discovery by model.discovery.collectAsStateWithLifecycle()
    // A Spotify playlist takes Spotify tracks and local files, a YouTube Music playlist only YouTube Music tracks.
    val remote = target != fr.spotifeur.data.PlaylistKind.MultiService
    val sources = buildList {
        if (discovery.spotifyEnabled && target != fr.spotifeur.data.PlaylistKind.YouTubeMusic) add(SpotifeurModel.TRACKS_SPOTIFY to R.string.search_source_spotify)
        if (target != fr.spotifeur.data.PlaylistKind.Spotify) add(SpotifeurModel.TRACKS_YOUTUBE to R.string.search_source_youtube)
        if (target != fr.spotifeur.data.PlaylistKind.YouTubeMusic) add(SpotifeurModel.TRACKS_FILES to R.string.library_tab_local)
    }
    var source by remember { mutableStateOf(sources.first().first) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Music>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var added by remember { mutableStateOf<Set<String>>(emptySet()) }
    var adding by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.playlist_add_failed)
    LaunchedEffect(query, source) {
        if (query.trim().length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(350)
        loading = true
        results = try { model.searchTracks(query, source) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { emptyList() }
        loading = false
    }
    GlassBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.playlist_add_tracks_to, playlist.title),
    ) {
        val motion = LocalGlassMotion.current
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = stringResource(R.string.search_placeholder),
                shape = GlassShapes.pill,
            )
            if (sources.size > 1) {
                GlassSurface(
                    shape = GlassShapes.pill,
                    tier = GlassTier.Subtle,
                    borderBrush = GlassTokens.SubtleBorderBrush,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        sources.forEach { (key, label) ->
                            val selected = source == key
                            val sourceInteraction = remember { MutableInteractionSource() }
                            val containerColor by animateColorAsState(
                                targetValue = if (selected) GlassTokens.FillAccentFallback else Color.Transparent,
                                animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                                label = "addTracksSourceBg_$key",
                            )
                            val textColor by animateColorAsState(
                                targetValue = if (selected) GlassTokens.VioletHighlight else GlassTokens.TextSecondary,
                                animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                                label = "addTracksSourceText_$key",
                            )
                            GlassSurface(
                                shape = GlassShapes.pill,
                                tier = if (selected) GlassTier.Accent else GlassTier.Subtle,
                                containerColor = containerColor,
                                borderBrush = if (selected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                                borderWidth = if (selected) 1.dp else 0.dp,
                                includeSheen = selected,
                                modifier = Modifier
                                    .weight(1f)
                                    .glassPressScale(sourceInteraction)
                                    .clip(GlassShapes.pill)
                                    .clickable(
                                        interactionSource = sourceInteraction,
                                        indication = null,
                                    ) { source = key },
                            ) {
                                Text(
                                    text = stringResource(label),
                                    color = textColor,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = loading,
                enter = fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) +
                    expandVertically(animationSpec = motion.spec(GlassMotionSprings.standard())),
                exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                    shrinkVertically(animationSpec = motion.spec(GlassMotionSprings.standard())),
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                    color = GlassTokens.VioletPrimary,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(results, key = { it.id }) { track ->
                    val done = track.id in added
                    GlassSurface(
                        shape = GlassShapes.md,
                        tier = if (done) GlassTier.Accent else GlassTier.Subtle,
                        borderBrush = if (done) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SmartImage(
                                model = track.imageUrl,
                                contentDescription = null,
                                shape = GlassShapes.xs,
                                contentScale = ContentScale.Crop,
                                targetSize = SmartImageCompactListTargetSize,
                                modifier = Modifier.size(46.dp),
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(
                                    text = track.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = GlassTokens.TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SourceBadge(track.source, Modifier.padding(end = 6.dp))
                                    Text(
                                        text = track.subtitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GlassTokens.TextSecondary,
                                    )
                                }
                            }
                            GlassCircleIconButton(
                                enabled = !done && adding == null,
                                contentDescription = stringResource(R.string.playlist_add_tracks),
                                size = 38.dp,
                                tier = if (done) GlassTier.Accent else GlassTier.Subtle,
                                containerColor = if (done) GlassTokens.FillAccentFallback else GlassTokens.FillSubtleFallback,
                                borderBrush = if (done) GlassTokens.VioletBorderBrush else GlassTokens.SpecularBorderBrush,
                                contentColor = if (done) GlassTokens.VioletHighlight else GlassTokens.TextPrimary,
                                onClick = {
                                    if (!remote) { onAddLocal(listOf(track)); added = added + track.id }
                                    else {
                                        adding = track.id
                                        scope.launch {
                                            try { onAddRemote(listOf(track)); added = added + track.id }
                                            catch (cancelled: CancellationException) { throw cancelled }
                                            catch (failure: Exception) { model.showMessage(failure.message ?: failed) }
                                            finally { adding = null }
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}

private val Music.source get() = fr.spotifeur.data.musicSourceOf(id)
