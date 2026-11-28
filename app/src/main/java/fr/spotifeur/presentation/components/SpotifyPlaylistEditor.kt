package fr.spotifeur.presentation.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.Music
import fr.spotifeur.data.PlaylistKind
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassDialog
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
private fun glassSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = GlassTokens.TextOnAccent,
    checkedTrackColor = GlassTokens.VioletPrimary,
    uncheckedThumbColor = GlassTokens.TextSecondary,
    uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
    uncheckedBorderColor = Color.White.copy(alpha = 0.24f),
    disabledCheckedThumbColor = GlassTokens.TextSecondary,
    disabledCheckedTrackColor = GlassTokens.VioletDeep.copy(alpha = 0.5f),
    disabledUncheckedThumbColor = GlassTokens.TextMuted,
    disabledUncheckedTrackColor = Color.White.copy(alpha = 0.08f),
)

/** Creation and editing use the same account form; device-only lists remain available explicitly. */
@Composable
internal fun SpotifyPlaylistEditor(
    model: SpotifeurModel,
    playlist: Music? = null,
    initialItem: Music? = null,
    onDismiss: () -> Unit,
    onSaved: (Music?) -> Unit = {},
) {
    val context = LocalContext.current
    val coverFailure = stringResource(R.string.spotify_playlist_cover_retry)
    val saveFailure = stringResource(R.string.spotify_playlist_failed)
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(playlist?.title.orEmpty()) }
    val discovery by model.discovery.collectAsState()
    // Spotify playlist writes require the native Esperanto core; without it, fall back to YouTube Music or multi-service.
    val signedIn = discovery.spotifyEnabled && (playlist != null || fr.spotifeur.BuildConfig.NATIVE_RUNTIME)
    val google by model.youTubeAccount.collectAsState()
    // A YouTube Music playlist only takes YouTube Music tracks.
    val youTubeAllowed = playlist == null && google != null && (initialItem == null || initialItem.id.startsWith("ytm:"))
    val choices = availablePlaylistDestinations(signedIn, youTubeAllowed)
    var destination by remember {
        mutableStateOf(
            defaultPlaylistDestination(
                signedIn = signedIn,
                youTubeAllowed = youTubeAllowed,
                initialItem = initialItem,
            )
        )
    }
    LaunchedEffect(choices) {
        destination = coercePlaylistDestination(destination, choices)
    }
    val local = destination == PlaylistKind.MultiService
    val youTube = destination == PlaylistKind.YouTubeMusic
    var published by remember { mutableStateOf(false) }
    var knownVisibility by remember { mutableStateOf(playlist == null) }
    var image by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) image = uri }
    LaunchedEffect(playlist?.id) {
        if (playlist != null) try { published = model.spotifyPlaylists.published(playlist.id); knownVisibility = true }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) { error = failure.message }
    }
    GlassDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = stringResource(if (playlist == null) R.string.spotify_playlist_new else R.string.spotify_playlist_edit),
        confirmButton = {
            GlassButton(
                enabled = !busy && name.isNotBlank() && (local || knownVisibility),
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        try {
                            // Read and normalize the selected image before creating anything remotely.
                            val jpeg = if (image != null) withContext(Dispatchers.IO) { playlistJpeg(context, checkNotNull(image)) } else null
                            val tracks = initialItem?.let { model.tracksOf(it) }.orEmpty()
                            if (local) {
                                val created = model.localPlaylistStore.create(name.trim())
                                if (tracks.isNotEmpty()) model.localPlaylistStore.add(created.id, tracks)
                                if (jpeg != null) model.setLocalPlaylistCover(created.id, jpeg)
                                val savedMusic = model.localPlaylistStore.get(created.id)?.asMusic() ?: created.asMusic()
                                onDismiss()
                                onSaved(savedMusic)
                            } else if (youTube) {
                                val savedMusic = model.createYouTubePlaylist(name, tracks, published)
                                onDismiss()
                                onSaved(savedMusic)
                            } else {
                                val created = if (playlist == null) model.createSpotifyPlaylist(name, tracks, published) else playlist.also {
                                    if (name.trim() != it.title) model.spotifyPlaylists.rename(it.id, name)
                                    model.spotifyPlaylists.setPublished(it.id, published)
                                }
                                // Record creation immediately: an upload failure must not create a second playlist on retry.
                                var coverApplied = false
                                try {
                                    if (jpeg != null) {
                                        model.spotifyPlaylists.setCover(created.id, jpeg)
                                        coverApplied = true
                                    }
                                } catch (timeout: TimeoutCancellationException) {
                                    model.showMessage(timeout.message ?: coverFailure)
                                } catch (failure: Throwable) {
                                    if (failure is CancellationException) throw failure
                                    model.showMessage(coverFailure)
                                }
                                if (playlist != null || coverApplied) {
                                    model.spotifyPlaylistChanged(created.copy(title = name.trim()))
                                }
                                onDismiss()
                                onSaved(created)
                            }
                        } catch (timeout: TimeoutCancellationException) {
                            error = timeout.message ?: saveFailure
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Throwable) {
                            error = failure.message ?: saveFailure
                        } finally {
                            busy = false
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.action_cancel), color = GlassTokens.TextSecondary)
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassTextField(
                value = name,
                onValueChange = { name = it.take(100) },
                label = stringResource(R.string.playlist_name),
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
            if (playlist == null && choices.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    choices.forEach { (kind, label) ->
                        val selected = destination == kind
                        GlassCard(
                            onClick = { if (!busy) destination = kind },
                            enabled = !busy,
                            shape = GlassShapes.sm,
                            tier = if (selected) GlassTier.Accent else GlassTier.Subtle,
                            borderBrush = if (selected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                    enabled = !busy,
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = GlassTokens.VioletHighlight,
                                        unselectedColor = GlassTokens.TextSecondary,
                                    ),
                                )
                                Text(
                                    text = stringResource(label),
                                    color = GlassTokens.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (!youTube) {
                if (image != null || playlist?.imageUrl != null) {
                    AsyncImage(
                        model = image ?: playlist?.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(100.dp)
                            .clip(GlassShapes.md)
                            .border(1.dp, GlassTokens.SpecularBorderBrush, GlassShapes.md),
                    )
                }
                GlassOutlinedButton(onClick = { picker.launch("image/*") }, enabled = !busy) {
                    Text(stringResource(R.string.spotify_playlist_cover))
                }
            }
            if (!local) {
                GlassSurface(
                    shape = GlassShapes.sm,
                    tier = GlassTier.Subtle,
                    borderBrush = GlassTokens.SubtleBorderBrush,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(if (youTube) R.string.youtube_playlist_public else R.string.spotify_playlist_profile),
                            color = GlassTokens.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = published,
                            onCheckedChange = { published = it },
                            enabled = !busy && knownVisibility,
                            colors = glassSwitchColors(),
                        )
                    }
                }
            }
            error?.let { Text(it, color = GlassTokens.TextError, style = MaterialTheme.typography.bodySmall) }
            if (busy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                    color = GlassTokens.VioletPrimary,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }
        }
    }
}

internal fun playlistJpeg(context: android.content.Context, uri: Uri): ByteArray {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri).use { requireNotNull(it); BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Image illisible." }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
    val bitmap = resolver.openInputStream(uri).use { input ->
        BitmapFactory.decodeStream(requireNotNull(input), null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("Image illisible.")
    val orientation = runCatching {
        resolver.openInputStream(uri).use { ExifInterface(requireNotNull(it)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
        }
    }
    val oriented = if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    try {
        val side = minOf(oriented.width, oriented.height)
        require(side > 0) { "Image illisible." }
        val crop = Bitmap.createBitmap(oriented, (oriented.width - side) / 2, (oriented.height - side) / 2, side, side)
        val square = Bitmap.createScaledBitmap(crop, 640, 640, true)
        return try { ByteArrayOutputStream().also { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray() }
        finally { if (square !== crop) square.recycle(); if (crop !== oriented) crop.recycle() }
    } finally { if (oriented !== bitmap) oriented.recycle(); bitmap.recycle() }
}

internal fun availablePlaylistDestinations(
    signedInForCreation: Boolean,
    youTubeAllowed: Boolean,
): List<Pair<PlaylistKind, Int>> = buildList {
    if (signedInForCreation) add(PlaylistKind.Spotify to R.string.spotify_playlist_account)
    if (youTubeAllowed) add(PlaylistKind.YouTubeMusic to R.string.youtube_playlist_account)
    add(PlaylistKind.MultiService to R.string.spotify_playlist_device)
}

internal fun defaultPlaylistDestination(
    signedIn: Boolean,
    youTubeAllowed: Boolean,
    initialItem: Music?,
): PlaylistKind = when {
    initialItem?.id?.startsWith("ytm:") == true && youTubeAllowed -> PlaylistKind.YouTubeMusic
    signedIn -> PlaylistKind.Spotify
    youTubeAllowed && initialItem != null -> PlaylistKind.YouTubeMusic
    else -> PlaylistKind.MultiService
}

internal fun coercePlaylistDestination(
    current: PlaylistKind,
    choices: List<Pair<PlaylistKind, Int>>,
): PlaylistKind = if (choices.any { it.first == current }) current else choices.first().first

/** Name and cover of a multi-service playlist. */
@Composable
internal fun LocalPlaylistEditor(model: SpotifeurModel, playlist: Music, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveFailure = stringResource(R.string.spotify_playlist_failed)
    val stored = model.localPlaylistStore.get(playlist.id)
    var name by remember { mutableStateOf(playlist.title) }
    var image by remember { mutableStateOf<Uri?>(null) }
    var removeCover by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) { image = uri; removeCover = false } }
    val shown: Any? = image ?: if (removeCover) null else stored?.cover
    GlassDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = stringResource(R.string.spotify_playlist_edit_local),
        confirmButton = {
            GlassButton(
                enabled = !busy && name.isNotBlank(),
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            if (name.trim() != playlist.title) model.localPlaylistStore.rename(playlist.id, name)
                            val picked = image
                            when {
                                picked != null -> model.setLocalPlaylistCover(playlist.id, withContext(Dispatchers.IO) { playlistJpeg(context, picked) })
                                removeCover -> model.setLocalPlaylistCover(playlist.id, null)
                            }
                            onDismiss()
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (failure: Exception) { error = failure.message ?: saveFailure }
                        finally { busy = false }
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.action_cancel), color = GlassTokens.TextSecondary)
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassTextField(
                value = name,
                onValueChange = { name = it.take(100) },
                label = stringResource(R.string.playlist_name),
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
            if (shown != null) {
                AsyncImage(
                    model = shown,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(100.dp)
                        .clip(GlassShapes.md)
                        .border(1.dp, GlassTokens.SpecularBorderBrush, GlassShapes.md),
                )
            }
            GlassOutlinedButton(onClick = { picker.launch("image/*") }, enabled = !busy) {
                Text(stringResource(R.string.spotify_playlist_cover))
            }
            if (shown != null) {
                TextButton(onClick = { image = null; removeCover = true }, enabled = !busy) {
                    Text(stringResource(R.string.playlist_cover_remove), color = GlassTokens.TextError)
                }
            }
            error?.let { Text(it, color = GlassTokens.TextError, style = MaterialTheme.typography.bodySmall) }
            if (busy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                    color = GlassTokens.VioletPrimary,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }
        }
    }
}

/** Name and visibility of a playlist on the Google account. YouTube Music sets its cover from the tracks. */
@Composable
internal fun YouTubePlaylistEditor(model: SpotifeurModel, playlist: Music, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val saveFailure = stringResource(R.string.spotify_playlist_failed)
    var name by remember { mutableStateOf(playlist.title) }
    var public by remember { mutableStateOf(false) }
    var known by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(playlist.id) {
        try { public = model.youTubePlaylistPublic(playlist); known = true }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) { error = failure.message ?: saveFailure }
    }
    GlassDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = stringResource(R.string.youtube_playlist_edit),
        confirmButton = {
            GlassButton(
                enabled = !busy && known && name.isNotBlank(),
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        try { model.editYouTubePlaylist(playlist, name, public); onDismiss() }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (failure: Exception) { error = failure.message ?: saveFailure }
                        finally { busy = false }
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.action_cancel), color = GlassTokens.TextSecondary)
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassTextField(
                value = name,
                onValueChange = { name = it.take(150) },
                label = stringResource(R.string.playlist_name),
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassSurface(
                shape = GlassShapes.sm,
                tier = GlassTier.Subtle,
                borderBrush = GlassTokens.SubtleBorderBrush,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.youtube_playlist_public),
                        color = GlassTokens.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = public,
                        onCheckedChange = { public = it },
                        enabled = !busy && known,
                        colors = glassSwitchColors(),
                    )
                }
            }
            error?.let { Text(it, color = GlassTokens.TextError, style = MaterialTheme.typography.bodySmall) }
            if (busy || !known && error == null) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                    color = GlassTokens.VioletPrimary,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }
        }
    }
}
