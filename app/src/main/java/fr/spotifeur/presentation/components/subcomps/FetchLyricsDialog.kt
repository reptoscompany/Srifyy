package fr.spotifeur.presentation.components.subcomps

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.spotifeur.R
import fr.spotifeur.data.model.Song
import fr.spotifeur.data.repository.LyricsSearchResult
import fr.spotifeur.presentation.viewmodel.LyricsSearchUiState
import fr.spotifeur.utils.ProviderText
import fr.spotifeur.utils.shapes.RoundedStarShape

@Composable
fun FetchLyricsDialog(
    uiState: LyricsSearchUiState,
    currentSong: Song?,
    onConfirm: (Boolean) -> Unit,
    onPickResult: (LyricsSearchResult) -> Unit,
    onManualSearch: (String, String?) -> Unit,
    onDismiss: () -> Unit,
    onImport: () -> Unit
) {
    if (uiState is LyricsSearchUiState.Success) return

    var forcePickResults by rememberSaveable { mutableStateOf(false) }
    val motion = LocalGlassMotion.current
    val visibleState = remember { MutableTransitionState(motion.reducedMotion).apply { targetState = true } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (motion.reducedMotion) {
                EnterTransition.None
            } else {
                fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) +
                    scaleIn(initialScale = 0.94f, animationSpec = motion.spec(GlassMotionSpecs.StandardFloat))
            },
            exit = ExitTransition.None,
        ) {
            Surface(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .border(1.dp, GlassTokens.SpecularBorderBrush, GlassShapes.xl),
                shape = GlassShapes.xl,
                color = GlassTokens.FillDialogFallback,
                contentColor = GlassTokens.TextPrimary,
                tonalElevation = 0.dp
            ) {
                AnimatedContent(
                    targetState = uiState,
                    transitionSpec = {
                        fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) togetherWith
                            fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
                    },
                    contentKey = { it::class },
                    label = "fetchLyricsDialogState",
                ) { state ->
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (state) {
                            is LyricsSearchUiState.Success -> Unit
                            LyricsSearchUiState.Idle -> {
                                IdleContent(
                                    currentSong = currentSong,
                                    forcePickResults = forcePickResults,
                                    onToggleForcePickResults = { forcePickResults = it },
                                    onSearch = { onConfirm(forcePickResults) },
                                    onImport = onImport,
                                    onCancel = onDismiss
                                )
                            }
                            LyricsSearchUiState.Loading -> {
                                LoadingContent()
                            }
                            is LyricsSearchUiState.PickResult -> {
                                PickResultContent(
                                    results = state.results,
                                    onPickResult = onPickResult,
                                    onCancel = onDismiss // Usamos botón cancelar en lugar de X
                                )
                            }
                            is LyricsSearchUiState.NotFound -> {
                                NotFoundContent(
                                    message = state.message,
                                    initialTitle = currentSong?.title.orEmpty(),
                                    initialArtist = currentSong?.displayArtist,
                                    onManualSearch = { title, artist ->
                                        onManualSearch(title, artist)
                                    },
                                    onCancel = onDismiss
                                )
                            }
                            is LyricsSearchUiState.Error -> {
                                ErrorContent(
                                    message = state.message,
                                    onDismiss = onDismiss
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --------------------------------------------------------------------------
// Sub-componentes de Estados (Internal)
// --------------------------------------------------------------------------

@Composable
private fun IdleContent(
    currentSong: Song?,
    forcePickResults: Boolean,
    onToggleForcePickResults: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onImport: () -> Unit,
    onCancel: () -> Unit
) {
    val iconShape = RoundedStarShape(
        sides = 8,
        curve = 0.1,
        rotation = 0f,
    )
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(iconShape)
            .background(GlassTokens.FillAccent)
            .border(1.dp, GlassTokens.VioletBorderBrush, iconShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = GlassTokens.VioletHighlight
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    // Title and Artist
    if (currentSong != null) {
        Text(
            text = currentSong.title,
            style = GlassTypography.sheetTitle,
            color = GlassTokens.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = currentSong.displayArtist,
            style = GlassTypography.cardTitle,
            color = GlassTokens.VioletHighlight,
            textAlign = TextAlign.Center
        )
    } else {
        Text(
            text = stringResource(R.string.lyrics_not_found),
            style = GlassTypography.sheetTitle,
            color = GlassTokens.TextPrimary,
            textAlign = TextAlign.Center
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = stringResource(R.string.lyrics_search_online_prompt),
        style = GlassTypography.body,
        textAlign = TextAlign.Center,
        color = GlassTokens.TextSecondary
    )

    Spacer(modifier = Modifier.height(24.dp))

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = GlassShapes.md,
        tier = GlassTier.Subtle,
        borderBrush = GlassTokens.SubtleBorderBrush,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.lyrics_fetch_show_options_title),
                    style = GlassTypography.cardTitle,
                    color = GlassTokens.TextPrimary
                )
                Text(
                    text = stringResource(R.string.lyrics_fetch_show_options_subtitle),
                    style = GlassTypography.cardSubtitle,
                    color = GlassTokens.TextSecondary
                )
            }
            Switch(
                checked = forcePickResults,
                onCheckedChange = onToggleForcePickResults,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = GlassTokens.TextOnAccent,
                    checkedTrackColor = GlassTokens.VioletPrimary,
                    uncheckedThumbColor = GlassTokens.TextSecondary,
                    uncheckedTrackColor = GlassTokens.FillPill,
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        GlassButton(
            onClick = onSearch,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = GlassShapes.pill
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.common_search), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        GlassOutlinedButton(
            onClick = onImport,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = GlassShapes.pill,
            borderBrush = GlassTokens.SpecularBorderBrush,
        ) {
            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.common_import))
        }

        TextButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = GlassShapes.md
        ) {
            Text(
                stringResource(R.string.common_cancel),
                color = GlassTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LoadingContent() {
    Column(
        modifier = Modifier.padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularWavyProgressIndicator(
            modifier = Modifier.size(56.dp),
            color = GlassTokens.VioletPrimary,
            trackColor = GlassTokens.FillSubtle,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.lyrics_searching),
            style = GlassTypography.cardTitle,
            color = GlassTokens.TextPrimary
        )
    }
}

@Composable
private fun PickResultContent(
    results: List<LyricsSearchResult>,
    onPickResult: (LyricsSearchResult) -> Unit,
    onCancel: () -> Unit
) {
    Text(
        text = stringResource(R.string.lyrics_found_n_matches_format).format(results.size),
        style = GlassTypography.sheetTitle,
        color = GlassTokens.TextPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(20.dp))

    LazyColumn(
        modifier = Modifier.heightIn(max = 350.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(results, key = { it.record.id }) { result ->
            ResultItemCard(result = result, onClick = { onPickResult(result) })
        }

        item {
            ProviderText(
                providerText = stringResource(R.string.lyrics_provided_by),
                uri = stringResource(R.string.lyrics_lrclib_uri),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    TextButton(
        onClick = onCancel,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.textButtonColors(contentColor = GlassTokens.TextSecondary)
    ) {
        Text(stringResource(R.string.common_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ResultItemCard(
    result: LyricsSearchResult,
    onClick: () -> Unit
) {
    val hasSyncedLyrics = !result.record.syncedLyrics.isNullOrEmpty()

    Surface(
        onClick = onClick,
        shape = GlassShapes.md,
        color = if (hasSyncedLyrics) GlassTokens.FillAccent else GlassTokens.FillSubtle,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (hasSyncedLyrics) 1.dp else 0.75.dp,
                brush = if (hasSyncedLyrics) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                shape = GlassShapes.md
            )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (hasSyncedLyrics) GlassTokens.VioletPrimary.copy(alpha = 0.24f)
                        else GlassTokens.FillPill
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (hasSyncedLyrics) GlassTokens.VioletHighlight
                           else GlassTokens.TextSecondary
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = result.record.name,
                        style = GlassTypography.cardTitle,
                        color = GlassTokens.TextPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasSyncedLyrics) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = GlassTokens.VioletPrimary,
                            contentColor = GlassTokens.TextOnAccent
                        ) {
                            Text(
                                text = stringResource(R.string.lyrics_synced_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(
                        R.string.lyrics_artist_album_line,
                        result.record.artistName,
                        result.record.albumName
                    ),
                    style = GlassTypography.cardSubtitle,
                    color = GlassTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun NotFoundContent(
    initialTitle: String,
    initialArtist: String?,
    message: String,
    onManualSearch: (String, String?) -> Unit,
    onCancel: () -> Unit
) {
    val normalizedArtist = rememberSaveable(initialArtist) {
        initialArtist
            ?.takeIf { it.isNotBlank() }
            ?.takeUnless { it.equals("<unknown>", ignoreCase = true) }
            .orEmpty()
    }

    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var artist by rememberSaveable { mutableStateOf(normalizedArtist) }

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(GlassShapes.md)
            .background(GlassTokens.FillAccent)
            .border(1.dp, GlassTokens.VioletBorderBrush, GlassShapes.md),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.SearchOff,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = GlassTokens.VioletHighlight
        )
    }

    Spacer(Modifier.height(16.dp))

    Text(
        text = stringResource(R.string.lyrics_not_found),
        style = GlassTypography.sheetTitle,
        color = GlassTokens.TextPrimary
    )

    Spacer(Modifier.height(12.dp))

    Text(
        text = stringResource(R.string.lyrics_custom_search_hint),
        style = GlassTypography.body,
        textAlign = TextAlign.Center,
        color = GlassTokens.TextSecondary
    )

    Spacer(Modifier.height(16.dp))

    GlassTextField(
        value = title,
        onValueChange = { title = it },
        label = stringResource(R.string.lyrics_custom_search_field_title),
        placeholder = stringResource(R.string.lyrics_custom_search_field_title),
        modifier = Modifier.fillMaxWidth(),
        shape = GlassShapes.md,
    )

    Spacer(Modifier.height(10.dp))

    GlassTextField(
        value = artist,
        onValueChange = { artist = it },
        label = stringResource(R.string.lyrics_custom_search_field_artist),
        placeholder = stringResource(R.string.lyrics_custom_search_field_artist),
        modifier = Modifier.fillMaxWidth(),
        shape = GlassShapes.md,
    )

    Spacer(Modifier.height(22.dp))

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        GlassButton(
            onClick = {
                onManualSearch(
                    title,
                    artist.takeIf { it.isNotBlank() }
                )
            },
            enabled = title.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = GlassShapes.pill
        ) {
            Icon(Icons.Rounded.Search, null)
            Text(stringResource(R.string.common_search))
        }

        TextButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = GlassShapes.md
        ) {
            Text(
                stringResource(R.string.common_cancel),
                color = GlassTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ErrorContent(
    message: String,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(GlassShapes.md)
            .background(GlassTokens.FillError)
            .border(1.dp, GlassTokens.ErrorBorderBrush, GlassShapes.md),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = GlassTokens.TextError
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = stringResource(R.string.common_error),
        style = GlassTypography.sheetTitle,
        color = GlassTokens.TextError
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = message,
        style = GlassTypography.body,
        textAlign = TextAlign.Center,
        color = GlassTokens.TextSecondary
    )

    Spacer(modifier = Modifier.height(28.dp))

    GlassButton(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = GlassShapes.pill
    ) {
        Text(stringResource(R.string.common_ok), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

///**
// * Diálogo que gestiona la búsqueda de letras para una canción.
// * Muestra diferentes contenidos según el estado de la búsqueda.
// */
//@Composable
//fun FetchLyricsDialog(
//    uiState: LyricsSearchUiState,
//    currentSong: Song?,
//    onConfirm: () -> Unit,
//    onPickResult: (LyricsSearchResult) -> Unit,
//    onDismiss: () -> Unit,
//    onImport: () -> Unit
//) {
//    if (uiState is LyricsSearchUiState.Success) {
//        // Do nothing and don't show the dialog if the state is success
//        return
//    }
//
//    Dialog(onDismissRequest = onDismiss) {
//        Surface(
//            shape = RoundedCornerShape(28.dp),
//            color = MaterialTheme.colorScheme.surfaceContainerHigh,
//            contentColor = MaterialTheme.colorScheme.onSurface
//        ) {
//            Box {
//                when (uiState) {
//                    LyricsSearchUiState.Idle -> {
//                        Column(
//                            modifier = Modifier.padding(24.dp),
//                            horizontalAlignment = Alignment.CenterHorizontally
//                        ) {
//                            DialogHeader(currentSong = currentSong)
//                            Spacer(modifier = Modifier.height(8.dp))
//                            Text(
//                                text = stringResource(R.string.lyrics_not_found),
//                                style = MaterialTheme.typography.headlineSmall,
//                                textAlign = TextAlign.Center
//                            )
//                            Spacer(modifier = Modifier.height(16.dp))
//                            Text(
//                                text = stringResource(R.string.common_search_lyrics_online_prompt),
//                                style = MaterialTheme.typography.bodyMedium,
//                                textAlign = TextAlign.Center,
//                                color = MaterialTheme.colorScheme.onSurfaceVariant
//                            )
//                            Spacer(modifier = Modifier.height(24.dp))
//                            Row(
//                                modifier = Modifier.fillMaxWidth(),
//                                horizontalArrangement = Arrangement.spacedBy(8.dp)
//                            ) {
//                                OutlinedButton(
//                                    onClick = onImport,
//                                    modifier = Modifier.weight(1f)
//                                ) {
//                                    Icon(painter = painterResource(R.drawable.rounded_upload_file_24), contentDescription = null, modifier = Modifier.size(18.dp))
//                                    Spacer(modifier = Modifier.width(8.dp))
//                                    Text(stringResource(R.string.common_import), maxLines = 1, overflow = TextOverflow.Ellipsis)
//                                }
//                                Button(
//                                    onClick = onConfirm,
//                                    modifier = Modifier.weight(1f)
//                                ) {
//                                    Icon(painter = painterResource(R.drawable.rounded_manage_search_24), contentDescription = null, modifier = Modifier.size(18.dp))
//                                    Spacer(modifier = Modifier.width(8.dp))
//                                    Text(stringResource(R.string.common_search), maxLines = 1, overflow = TextOverflow.Ellipsis)
//                                }
//                            }
//                        }
//                    }
//                    LyricsSearchUiState.Loading -> {
//                        Column(
//                            modifier = Modifier
//                                .padding(horizontal = 24.dp, vertical = 48.dp)
//                                .fillMaxWidth(),
//                            horizontalAlignment = Alignment.CenterHorizontally,
//                            verticalArrangement = Arrangement.Center
//                        ) {
//                            CircularProgressIndicator()
//                            Spacer(modifier = Modifier.height(16.dp))
//                            Text(
//                                text = stringResource(R.string.common_searching_lyrics),
//                                style = MaterialTheme.typography.bodyMedium,
//                                color = MaterialTheme.colorScheme.onSurfaceVariant
//                            )
//                        }
//                    }
//                    is LyricsSearchUiState.PickResult -> {
//                        Column(
//                            modifier = Modifier.padding(24.dp),
//                            horizontalAlignment = Alignment.CenterHorizontally
//                        ) {
//                            DialogHeader(currentSong = currentSong)
//                            Spacer(modifier = Modifier.height(16.dp))
//                            ResultContextChip(query = uiState.query)
//                            Spacer(modifier = Modifier.height(10.dp))
//                            Text(
//                                text = stringResource(R.string.found_n_matches_format).format(uiState.results.size),
//                                style = MaterialTheme.typography.headlineSmall,
//                                textAlign = TextAlign.Center
//                            )
//                            Spacer(modifier = Modifier.height(16.dp))
//
//                            val scrollState = rememberScrollState()
//                            Column(
//                                modifier = Modifier.verticalScroll(scrollState),
//                                horizontalAlignment = Alignment.CenterHorizontally
//                            ) {
//                                uiState.results.forEach { result ->
//                                    if (result != uiState.results.first()) {
//                                        Spacer(modifier = Modifier.height(12.dp))
//                                    }
//
//                                    OutlinedButton (
//                                        modifier = Modifier.fillMaxWidth(),
//                                        shape = RoundedCornerShape(12.dp),
//                                        contentPadding = PaddingValues(12.dp),
//                                        onClick = { onPickResult(result) },
//                                    ) {
//                                        Column(
//                                            modifier = Modifier.fillMaxWidth(),
//                                            horizontalAlignment = Alignment.Start
//                                        ) {
//                                            Text(
//                                                text = result.record.name,
//                                                style = MaterialTheme.typography.bodyMedium,
//                                                fontWeight = FontWeight.Bold,
//                                                color = MaterialTheme.colorScheme.onSurface
//                                            )
//                                            Spacer(modifier = Modifier.height(4.dp))
//                                            Text(
//                                                text = "${result.record.artistName} - ${result.record.albumName}",
//                                                style = MaterialTheme.typography.bodyMedium,
//                                                color = MaterialTheme.colorScheme.onSurfaceVariant
//                                            )
//                                        }
//                                    }
//                                }
//                            }
//
//                            ProviderText(
//                                providerText = stringResource(R.string.lyrics_provided_by),
//                                uri = stringResource(R.string.lrclib_uri),
//                                textAlign = TextAlign.Center,
//                                modifier = Modifier
//                                    .fillMaxWidth()
//                                    .padding(vertical = 16.dp)
//                            )
//                        }
//                    }
//                    is LyricsSearchUiState.Error -> {
//                        Column(
//                            modifier = Modifier.padding(24.dp),
//                            horizontalAlignment = Alignment.CenterHorizontally
//                        ) {
//                            Icon(
//                                imageVector = Icons.Rounded.ErrorOutline,
//                                contentDescription = null,
//                                modifier = Modifier.size(28.dp),
//                                tint = MaterialTheme.colorScheme.error
//                            )
//                            Spacer(modifier = Modifier.height(16.dp))
//                            Text(
//                                text = stringResource(R.string.common_error),
//                                style = MaterialTheme.typography.headlineSmall
//                            )
//                            Spacer(modifier = Modifier.height(16.dp))
//                            Text(
//                                text = uiState.message,
//                                style = MaterialTheme.typography.bodyMedium,
//                                textAlign = TextAlign.Center,
//                                color = MaterialTheme.colorScheme.onSurfaceVariant
//                            )
//                            if (uiState.query != null) {
//                                Spacer(modifier = Modifier.height(16.dp))
//                                Text(
//                                    text = stringResource(R.string.common_searched_for_x_format).format(uiState.query),
//                                    style = MaterialTheme.typography.bodyMedium,
//                                    textAlign = TextAlign.Center,
//                                    color = MaterialTheme.colorScheme.onSurfaceVariant
//                                )
//                            }
//                            Spacer(modifier = Modifier.height(24.dp))
//                            Row(
//                                modifier = Modifier.fillMaxWidth(),
//                                horizontalArrangement = Arrangement.End
//                            ) {
//                                TextButton(onClick = onDismiss) {
//                                    Text(stringResource(R.string.common_ok), maxLines = 1, overflow = TextOverflow.Ellipsis)
//                                }
//                            }
//                        }
//                    }
//                    is LyricsSearchUiState.Success -> {
//                        // Handled outside, this case should not render the dialog
//                    }
//                }
//
//                // Close button for Idle, PickResult and Error states
//                if (uiState is LyricsSearchUiState.Idle
//                    || uiState is LyricsSearchUiState.PickResult
//                    || uiState is LyricsSearchUiState.Error) {
//                     IconButton(
//                         onClick = onDismiss,
//                         modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
//                     ) {
//                         Icon(
//                             imageVector = Icons.Rounded.Close,
//                             contentDescription = stringResource(R.string.common_cancel)
//                         )
//                     }
//                }
//            }
//        }
//    }
//}
//
//@Composable
//private fun DialogHeader(currentSong: Song?) {
//    val title = currentSong?.title.takeUnless { it.isNullOrBlank() } ?: stringResource(R.string.common_unknown_track)
//    val artist = currentSong?.displayArtist.takeUnless { it.isNullOrBlank() } ?: stringResource(R.string.common_unknown_artist)
//    val album = currentSong?.album.takeUnless { it.isNullOrBlank() } ?: stringResource(R.string.common_unknown_album)
//
//    Row(
//        modifier = Modifier
//            .fillMaxWidth()
//            .clip(RoundedCornerShape(18.dp))
//            .padding(horizontal = 4.dp, vertical = 2.dp)
//            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)),
//        verticalAlignment = Alignment.CenterVertically
//    ) {
//        Box(
//            modifier = Modifier
//                .size(48.dp)
//                .clip(RoundedCornerShape(16.dp)),
//            contentAlignment = Alignment.Center
//        ) {
//            Icon(
//                imageVector = Icons.Rounded.MusicNote,
//                contentDescription = null,
//                modifier = Modifier.size(24.dp),
//                tint = MaterialTheme.colorScheme.onSecondaryContainer
//            )
//        }
//        Spacer(modifier = Modifier.width(12.dp))
//        Column(
//            modifier = Modifier.weight(1f)
//        ) {
//            Text(
//                text = title,
//                style = MaterialTheme.typography.titleMedium,
//                color = MaterialTheme.colorScheme.onSurface
//            )
//            Spacer(modifier = Modifier.height(2.dp))
//            Text(
//                text = artist,
//                style = MaterialTheme.typography.bodyMedium,
//                color = MaterialTheme.colorScheme.onSurfaceVariant
//            )
//            Spacer(modifier = Modifier.height(2.dp))
//            Text(
//                text = album,
//                style = MaterialTheme.typography.bodySmall,
//                color = MaterialTheme.colorScheme.onSurfaceVariant
//            )
//        }
//    }
//}
//
//@Composable
//private fun ResultContextChip(query: String) {
//    SuggestionChip(
//        onClick = {},
//        label = { Text(text = query) },
//        icon = {
//            Icon(
//                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
//                contentDescription = null
//            )
//        }
//    )
//}
