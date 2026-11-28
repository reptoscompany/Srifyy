package fr.spotifeur.presentation.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.playback.CachedAudio
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class CacheSort { RECENT, SIZE, TITLE }

/** What the size slider offers, from a few hours of listening to a very large collection. */
private val SIZE_STEPS_MB = listOf(512, 1024, 2048, 4096, 8192, 16384, 32768)
private const val MAX_PRELOADED_TRACKS = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioCacheScreen(model: SpotifeurModel, navController: NavHostController) {
    val scope = rememberCoroutineScope()
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    var entries by remember { mutableStateOf<List<CachedAudio>>(emptyList()) }
    var used by remember { mutableLongStateOf(0L) }
    var free by remember { mutableLongStateOf(0L) }
    var revision by remember { mutableIntStateOf(0) }
    var sort by remember { mutableStateOf(CacheSort.RECENT) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(revision, settings.audioCacheLimitMb) {
        while (true) {
            withContext(Dispatchers.IO) {
                entries = model.ui.audioCacheEntries()
                used = model.ui.audioCacheBytes()
                free = model.ui.freeStorageBytes()
            }
            selected = selected.intersect(entries.map { it.track.id }.toSet())
            kotlinx.coroutines.delay(2_000)
        }
    }
    val sorted = remember(entries, sort) {
        when (sort) {
            CacheSort.RECENT -> entries.sortedByDescending(CachedAudio::lastPlayedMs)
            CacheSort.SIZE -> entries.sortedByDescending(CachedAudio::sizeBytes)
            CacheSort.TITLE -> entries.sortedBy { it.track.title.lowercase() }
        }
    }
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
                        Text(
                            text = stringResource(R.string.audio_cache_title),
                            style = GlassTypography.sheetTitle,
                            color = GlassTokens.TextPrimary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    },
                    navigationIcon = {
                        GlassCircleIconButton(
                            onClick = { navController.popBackStack() },
                            contentDescription = stringResource(R.string.common_back),
                            size = 40.dp,
                            tier = GlassTier.Subtle,
                            borderBrush = GlassTokens.SpecularBorderBrush,
                            modifier = Modifier.padding(start = 10.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    },
                )
            },
        ) { inner ->
            LazyColumn(
                Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    UsageCard(used, settings.audioCacheLimitMb * MB, free, entries)
                }
                item {
                    var position by remember(settings.audioCacheLimitMb) {
                        mutableFloatStateOf(SIZE_STEPS_MB.indexOfFirst { it >= settings.audioCacheLimitMb }.coerceAtLeast(0).toFloat())
                    }
                    SliderSettingsItem(
                        label = stringResource(R.string.audio_cache_limit),
                        value = position,
                        valueRange = 0f..SIZE_STEPS_MB.lastIndex.toFloat(),
                        steps = SIZE_STEPS_MB.size - 2,
                        onValueChange = { position = it },
                        onValueChangeFinished = { model.ui.setAudioCacheLimit(SIZE_STEPS_MB[position.roundToInt()]) },
                        valueText = { formatSize(SIZE_STEPS_MB[it.roundToInt()] * MB) },
                    )
                }
                item {
                    SwitchSettingItem(
                        stringResource(R.string.audio_cache_mobile),
                        stringResource(R.string.audio_cache_mobile_description),
                        settings.preloadOnMobile,
                        { enabled -> model.ui.updateSettings { it.copy(preloadOnMobile = enabled) } },
                        leadingIcon = {},
                    )
                }
                item {
                    var count by remember(settings.preloadTracks) { mutableFloatStateOf(settings.preloadTracks.toFloat()) }
                    SliderSettingsItem(
                        label = stringResource(R.string.audio_cache_preload),
                        value = count,
                        valueRange = 0f..MAX_PRELOADED_TRACKS.toFloat(),
                        steps = MAX_PRELOADED_TRACKS - 1,
                        onValueChange = { count = it },
                        onValueChangeFinished = { model.ui.updateSettings { s -> s.copy(preloadTracks = count.roundToInt()) } },
                        valueText = { it.roundToInt().toString() },
                    )
                }
                item {
                    GlassSurface(
                        shape = GlassShapes.pill,
                        tier = GlassTier.Subtle,
                        borderBrush = GlassTokens.SubtleBorderBrush,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                CacheSort.RECENT to R.string.audio_cache_sort_recent,
                                CacheSort.SIZE to R.string.audio_cache_sort_size,
                                CacheSort.TITLE to R.string.audio_cache_sort_title,
                            ).forEach { (key, labelRes) ->
                                val isSelected = sort == key
                                GlassSurface(
                                    shape = GlassShapes.pill,
                                    tier = if (isSelected) GlassTier.Accent else GlassTier.Subtle,
                                    containerColor = if (isSelected) GlassTokens.FillAccentFallback else Color.Transparent,
                                    borderBrush = if (isSelected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                                    borderWidth = if (isSelected) 1.dp else 0.dp,
                                    includeSheen = isSelected,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(GlassShapes.pill)
                                        .clickable { sort = key },
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        color = if (isSelected) GlassTokens.VioletHighlight else GlassTokens.TextSecondary,
                                        style = GlassTypography.chipLabel,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            enabled = selected.isNotEmpty(),
                            onClick = {
                                val ids = selected
                                scope.launch {
                                    withContext(Dispatchers.IO) { model.ui.removeFromAudioCache(ids) }
                                    selected = emptySet()
                                    revision++
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.audio_cache_remove_selected, selected.size), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        GlassOutlinedButton(
                            enabled = entries.isNotEmpty(),
                            onClick = {
                                selected = if (selected.size == entries.size) emptySet() else entries.map { it.track.id }.toSet()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.audio_cache_select_all), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
                items(sorted, key = { it.track.id }) { entry ->
                    CachedTrackRow(entry, entry.track.id in selected) {
                        selected = if (entry.track.id in selected) selected - entry.track.id else selected + entry.track.id
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageCard(used: Long, limit: Long, free: Long, entries: List<CachedAudio>) {
    GlassSurface(
        shape = GlassShapes.lg,
        tier = GlassTier.Standard,
        borderBrush = GlassTokens.SpecularBorderBrush,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.audio_cache_usage, formatSize(used), formatSize(limit)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = GlassTokens.TextPrimary,
            )
            LinearProgressIndicator(
                progress = { (used.toFloat() / limit.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                color = GlassTokens.VioletPrimary,
                trackColor = Color.White.copy(alpha = 0.14f),
            )
            Text(
                stringResource(R.string.audio_cache_summary, entries.count { it.isComplete }, entries.count { !it.isComplete }, formatSize(free)),
                style = MaterialTheme.typography.bodySmall,
                color = GlassTokens.TextSecondary,
            )
        }
    }
}

@Composable
private fun CachedTrackRow(entry: CachedAudio, selected: Boolean, onToggle: () -> Unit) {
    GlassCard(
        onClick = onToggle,
        shape = GlassShapes.md,
        tier = if (selected) GlassTier.Accent else GlassTier.Subtle,
        borderBrush = if (selected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
        contentPadding = PaddingValues(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassSurface(
                shape = GlassShapes.xs,
                tier = if (selected) GlassTier.Accent else GlassTier.Standard,
                borderBrush = if (selected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                modifier = Modifier.size(48.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when {
                        selected -> Icon(Icons.Rounded.Check, stringResource(R.string.audio_cache_selected), tint = GlassTokens.VioletHighlight)
                        entry.track.imageUrl != null -> AsyncImage(entry.track.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else -> Icon(Icons.Rounded.MusicNote, null, tint = GlassTokens.TextSecondary)
                    }
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    entry.track.title.ifEmpty { stringResource(R.string.audio_cache_unknown_track) },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    entry.track.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(entryDetail(entry), style = MaterialTheme.typography.labelSmall, color = GlassTokens.TextMuted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun entryDetail(entry: CachedAudio): String {
    val size = formatSize(entry.sizeBytes)
    val state = if (entry.isComplete) stringResource(R.string.audio_cache_complete)
    else stringResource(R.string.audio_cache_partial, (entry.sizeBytes * 100 / entry.expectedBytes.coerceAtLeast(1)).toInt())
    val heard = if (entry.lastPlayedMs > 0) {
        android.text.format.DateUtils.getRelativeTimeSpanString(
            entry.lastPlayedMs, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS,
        ).toString()
    } else stringResource(R.string.audio_cache_preloaded)
    return "$size · $state · $heard"
}

private const val MB = 1024L * 1024
