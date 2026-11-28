package fr.spotifeur.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import fr.spotifeur.data.SpotifyAccount
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.spotifeur.R
import fr.spotifeur.data.Music
import fr.spotifeur.data.source
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.ui.glass.GlassBottomSheet
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassDialog
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens

/** The small marker that tells a device-only playlist from a Spotify one. */
@Composable
fun LocalBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = GlassTokens.FillAccentFallback,
        contentColor = GlassTokens.VioletHighlight,
        shape = GlassShapes.xs,
        border = BorderStroke(0.75.dp, GlassTokens.VioletBorderBrush),
    ) {
        Text(
            stringResource(R.string.badge_local),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun PlaylistNameDialog(title: String, initial: String = "", onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    GlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = {
            GlassButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = GlassTokens.TextSecondary)
            }
        },
    ) {
        GlassTextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            label = stringResource(R.string.playlist_name),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Chooses the playlist that receives [item]: a track, an album, an artist or a playlist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToLocalPlaylistSheet(item: Music, ui: PlayerViewModel, onDismiss: () -> Unit) {
    val playlists by ui.model.localPlaylists.collectAsStateWithLifecycle()
    val library by ui.model.library.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val addedMessage = stringResource(R.string.playlist_added)
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { username = runCatching { SpotifyAccount.require(context).username() }.getOrNull() }
    // A Spotify playlist takes Spotify tracks and local files; multi-service playlists take everything.
    // Local files are added as Spotify's own local file references.
    val spotifyItem = item.kind != fr.spotifeur.data.MusicKind.Track || item.source != fr.spotifeur.data.MusicSource.YouTubeMusic
    val accountPlaylists = library.content?.playlists.orEmpty()
        .filter { spotifyItem && username != null && it.ownerUsername == username }
        .distinctBy(Music::id)
    // A YouTube Music playlist of the Google account takes YouTube Music tracks and playlists.
    val youTubeEditable by ui.model.youTubeEditable.collectAsStateWithLifecycle()
    val youTubeAll by ui.model.youTubePlaylists.collectAsStateWithLifecycle()
    val youTubeItem = item.id.startsWith("ytm:")
    val youTubePlaylists = if (!youTubeItem) emptyList() else youTubeAll
        .filter { it.id != item.id && (it.id in youTubeEditable || ui.model.youTubePlaylistOwned(it)) }
        .distinctBy(Music::id)
    val uniqueLocalPlaylists = playlists.distinctBy { it.id }
    var creating by remember { mutableStateOf(false) }
    GlassBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.playlist_add_to),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "new") {
                    GlassCard(
                        onClick = { creating = true },
                        shape = GlassShapes.md,
                        tier = GlassTier.Accent,
                        borderBrush = GlassTokens.VioletBorderBrush,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassSurface(
                                shape = CircleShape,
                                tier = GlassTier.Accent,
                                borderBrush = GlassTokens.VioletBorderBrush,
                                contentColor = GlassTokens.VioletHighlight,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                }
                            }
                            Text(
                                text = stringResource(R.string.spotify_playlist_new),
                                modifier = Modifier.padding(start = 12.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = GlassTokens.TextPrimary,
                            )
                        }
                    }
                }
                items(accountPlaylists, key = { "sp:${it.id}" }) { playlist ->
                    GlassCard(
                        onClick = {
                            if (!adding) {
                                adding = true
                                scope.launch {
                                    try {
                                        ui.model.spotifyPlaylists.add(playlist.id, ui.model.tracksOf(item))
                                        ui.model.spotifyPlaylistChanged(playlist)
                                        ui.model.showMessage(addedMessage); onDismiss()
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (failure: Exception) { ui.model.showMessage(failure.message.orEmpty()) }
                                    finally { adding = false }
                                }
                            }
                        },
                        enabled = !adding,
                        shape = GlassShapes.md,
                        tier = GlassTier.Subtle,
                        borderBrush = GlassTokens.SubtleBorderBrush,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SmartImage(
                                model = playlist.imageUrl,
                                contentDescription = null,
                                shape = GlassShapes.xs,
                                targetSize = SmartImageCompactListTargetSize,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = playlist.title,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                color = GlassTokens.TextPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            GlassSurface(
                                shape = GlassShapes.xs,
                                tier = GlassTier.Subtle,
                                borderBrush = GlassTokens.SubtleBorderBrush,
                            ) {
                                Text(
                                    text = "Spotify",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlassTokens.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                items(youTubePlaylists, key = { "yt:${it.id}" }) { playlist ->
                    GlassCard(
                        onClick = {
                            if (!adding) {
                                adding = true
                                scope.launch {
                                    try {
                                        ui.model.addYouTubePlaylistTracks(playlist, ui.model.tracksOf(item))
                                        ui.model.showMessage(addedMessage); onDismiss()
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (failure: Exception) { ui.model.showMessage(failure.message.orEmpty()) }
                                    finally { adding = false }
                                }
                            }
                        },
                        enabled = !adding,
                        shape = GlassShapes.md,
                        tier = GlassTier.Subtle,
                        borderBrush = GlassTokens.SubtleBorderBrush,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SmartImage(
                                model = playlist.imageUrl,
                                contentDescription = null,
                                shape = GlassShapes.xs,
                                targetSize = SmartImageCompactListTargetSize,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = playlist.title,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                color = GlassTokens.TextPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            GlassSurface(
                                shape = GlassShapes.xs,
                                tier = GlassTier.Subtle,
                                borderBrush = GlassTokens.SubtleBorderBrush,
                            ) {
                                Text(
                                    text = "YouTube Music",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlassTokens.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                items(uniqueLocalPlaylists, key = { "local:${it.id}" }) { playlist ->
                    GlassCard(
                        onClick = { ui.addToLocalPlaylist(playlist.id, item); onDismiss() },
                        shape = GlassShapes.md,
                        tier = GlassTier.Subtle,
                        borderBrush = GlassTokens.SubtleBorderBrush,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SmartImage(
                                model = playlist.asMusic().imageUrl,
                                contentDescription = null,
                                shape = GlassShapes.xs,
                                contentScale = ContentScale.Crop,
                                targetSize = SmartImageCompactListTargetSize,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = playlist.name,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = GlassTokens.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LocalBadge()
                        }
                    }
                }
            }
            Spacer(Modifier.size(16.dp))
        }
    }
    if (creating) SpotifyPlaylistEditor(ui.model, initialItem = item, onDismiss = { creating = false; onDismiss() })
}
