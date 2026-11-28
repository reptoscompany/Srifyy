package fr.spotifeur.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.Player
import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import fr.spotifeur.data.decodePins
import fr.spotifeur.data.encodePins
import fr.spotifeur.data.isLocalTrack
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

internal data class PersistedQueueItem(
    val track: Music,
    val queued: Boolean = false,
)

internal data class PersistedPlaybackState(
    val queue: List<PersistedQueueItem>,
    val currentIndex: Int,
    val positionMs: Long,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffle: Boolean = false,
    val originalQueue: List<Music>? = null,
    val queueName: String = "",
    val beforeSize: Int = 0,
    val windowSize: Int = queue.size,
) {
    fun currentTrack(): Music? = queue.getOrNull(currentIndex)?.track
}

/**
 * Atomic on-disk persistence for the active playback queue, index, position, repeat/shuffle state,
 * and source identifiers. Uses a single background writer thread and temp-file rename so abrupt
 * process kills or crashes never corrupt the stored snapshot.
 */
internal class PlaybackStateStore private constructor(
    private val file: File,
    private val tempFile: File,
) {
    internal constructor(directory: File) : this(
        file = File(directory, FILE_NAME),
        tempFile = File(directory, "$FILE_NAME.tmp"),
    )

    private val lock = Any()
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "spotifeur-playback-state").apply { isDaemon = true }
    }

    @Volatile
    private var cached: PersistedPlaybackState? = null

    @Volatile
    private var loadedFromDisk = false

    fun saveAsync(state: PersistedPlaybackState) {
        val sanitized = prepareForStorage(state)
        synchronized(lock) {
            cached = sanitized
            loadedFromDisk = true
        }
        writer.execute { writeSnapshot(sanitized) }
    }

    fun saveNow(state: PersistedPlaybackState) {
        val sanitized = prepareForStorage(state)
        synchronized(lock) {
            cached = sanitized
            loadedFromDisk = true
        }
        val future = runCatching { writer.submit { writeSnapshot(sanitized) } }.getOrNull()
        runCatching { future?.get() }
    }

    fun syncFromService(
        liveWindow: List<PersistedQueueItem>,
        windowIndex: Int,
        positionMs: Long,
        repeatMode: Int,
        flush: Boolean,
    ) {
        if (liveWindow.isEmpty()) return
        val next = synchronized(lock) {
            val existing = ensureLoadedLocked()
            val merged = mergeServiceWindow(existing, liveWindow, windowIndex, positionMs, repeatMode)
            cached = merged
            loadedFromDisk = true
            merged
        }
        if (flush) {
            val future = runCatching { writer.submit { writeSnapshot(next) } }.getOrNull()
            runCatching { future?.get() }
        } else {
            writer.execute { writeSnapshot(next) }
        }
    }

    fun loadRaw(): PersistedPlaybackState? = synchronized(lock) {
        ensureLoadedLocked()
    }

    fun loadSanitized(isAvailable: (Music) -> Boolean): PersistedPlaybackState? {
        val raw = loadRaw() ?: return null
        val sanitized = sanitizeForRestoration(raw, isAvailable)
        if (sanitized == null) {
            clear()
        }
        return sanitized
    }

    fun clear() {
        synchronized(lock) {
            cached = null
            loadedFromDisk = true
        }
        val future = runCatching {
            writer.submit {
                runCatching { tempFile.delete() }
                runCatching { file.delete() }
            }
        }.getOrNull()
        runCatching { future?.get() }
    }

    private fun ensureLoadedLocked(): PersistedPlaybackState? {
        if (!loadedFromDisk) {
            cached = readFromDisk()
            loadedFromDisk = true
        }
        return cached
    }

    private fun readFromDisk(): PersistedPlaybackState? {
        if (!file.isFile) return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        return decodePlaybackState(text)
    }

    private fun writeSnapshot(state: PersistedPlaybackState) {
        synchronized(lock) {
            // Skip stale queued write if state was cleared or replaced in the meantime.
            if (cached != state) return
        }
        val encoded = encodePlaybackState(state)
        runCatching {
            file.parentFile?.mkdirs()
            tempFile.writeText(encoded)
            if (!tempFile.renameTo(file)) {
                file.writeText(encoded)
                tempFile.delete()
            }
        }
    }

    companion object {
        private const val FILE_NAME = "playback-state.json"
        private const val VERSION = 1

        @Volatile
        private var instance: PlaybackStateStore? = null

        fun get(context: Context): PlaybackStateStore =
            instance ?: synchronized(this) {
                instance ?: PlaybackStateStore(context.applicationContext.filesDir).also { instance = it }
            }

        internal fun sanitizeTrackForPersistence(track: Music): Music =
            if (track.isLocalTrack) track else track.copy(mediaUri = null)

        internal fun prepareForStorage(state: PersistedPlaybackState): PersistedPlaybackState {
            val cleanQueue = state.queue.map { it.copy(track = sanitizeTrackForPersistence(it.track)) }
            val safeIndex = if (cleanQueue.isEmpty()) 0 else state.currentIndex.coerceIn(0, cleanQueue.lastIndex)
            val safeBefore = state.beforeSize.coerceIn(0, cleanQueue.size)
            val safeWindow = state.windowSize.coerceIn(0, cleanQueue.size - safeBefore)
            return state.copy(
                queue = cleanQueue,
                currentIndex = safeIndex,
                positionMs = state.positionMs.coerceAtLeast(0L),
                repeatMode = state.repeatMode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL),
                originalQueue = state.originalQueue?.map(::sanitizeTrackForPersistence),
                beforeSize = safeBefore,
                windowSize = safeWindow,
            )
        }

        internal fun mergeServiceWindow(
            existing: PersistedPlaybackState?,
            liveWindow: List<PersistedQueueItem>,
            windowIndex: Int,
            positionMs: Long,
            repeatMode: Int,
        ): PersistedPlaybackState {
            val sanitizedWindow = liveWindow.map { it.copy(track = sanitizeTrackForPersistence(it.track)) }
            val safeLocalIndex = windowIndex.coerceIn(0, sanitizedWindow.lastIndex)
            if (existing == null || existing.queue.isEmpty()) {
                return PersistedPlaybackState(
                    queue = sanitizedWindow,
                    currentIndex = safeLocalIndex,
                    positionMs = positionMs.coerceAtLeast(0L),
                    repeatMode = repeatMode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL),
                    beforeSize = 0,
                    windowSize = sanitizedWindow.size,
                )
            }
            val beforeCount = existing.beforeSize.coerceIn(0, existing.queue.size)
            val windowEnd = (beforeCount + existing.windowSize).coerceIn(beforeCount, existing.queue.size)
            val before = existing.queue.subList(0, beforeCount)
            val after = existing.queue.subList(windowEnd, existing.queue.size)
            val combined = ArrayList<PersistedQueueItem>(before.size + sanitizedWindow.size + after.size).apply {
                addAll(before)
                addAll(sanitizedWindow)
                addAll(after)
            }
            val fullIndex = (before.size + safeLocalIndex).coerceIn(0, combined.lastIndex)
            return existing.copy(
                queue = combined,
                currentIndex = fullIndex,
                positionMs = positionMs.coerceAtLeast(0L),
                repeatMode = repeatMode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL),
                beforeSize = before.size,
                windowSize = sanitizedWindow.size,
            )
        }

        /**
         * Filters out unavailable tracks, remaps [PersistedPlaybackState.currentIndex] accurately,
         * and returns `null` when no playable tracks remain.
         */
        internal fun sanitizeForRestoration(
            state: PersistedPlaybackState,
            isAvailable: (Music) -> Boolean,
        ): PersistedPlaybackState? {
            if (state.queue.isEmpty()) return null
            val oldIndex = state.currentIndex.coerceIn(0, state.queue.lastIndex)
            val kept = ArrayList<PersistedQueueItem>(state.queue.size)
            var newIndex = -1
            var currentPreserved = false

            state.queue.forEachIndexed { oldPos, item ->
                val cleanTrack = sanitizeTrackForPersistence(item.track)
                if (cleanTrack.kind == MusicKind.Track && cleanTrack.id.isNotBlank() && isAvailable(cleanTrack)) {
                    val keptItem = item.copy(track = cleanTrack)
                    if (oldPos == oldIndex) {
                        newIndex = kept.size
                        currentPreserved = true
                    } else if (newIndex < 0 && oldPos > oldIndex) {
                        newIndex = kept.size
                    }
                    kept += keptItem
                }
            }
            if (kept.isEmpty()) return null
            if (newIndex < 0) newIndex = kept.lastIndex

            val currentDuration = kept[newIndex].track.durationMs.toLong()
            val clampedPosition = if (!currentPreserved) {
                0L
            } else if (currentDuration > 0L) {
                state.positionMs.coerceIn(0L, currentDuration)
            } else {
                state.positionMs.coerceAtLeast(0L)
            }

            val cleanOriginal = state.originalQueue
                ?.map(::sanitizeTrackForPersistence)
                ?.filter { it.kind == MusicKind.Track && it.id.isNotBlank() && isAvailable(it) }
                ?.takeIf { it.isNotEmpty() }

            return state.copy(
                queue = kept,
                currentIndex = newIndex,
                positionMs = clampedPosition,
                repeatMode = state.repeatMode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL),
                shuffle = state.shuffle,
                originalQueue = cleanOriginal,
                beforeSize = 0,
                windowSize = kept.size,
            )
        }

        fun isTrackAvailable(context: Context, track: Music): Boolean {
            if (track.id.isBlank() || track.kind != MusicKind.Track) return false
            if (!track.isLocalTrack) {
                return track.id.startsWith("spotify:track:") ||
                    track.id.startsWith(fr.spotifeur.data.youtube.YTM_TRACK_PREFIX)
            }
            val uriText = track.mediaUri?.takeIf { it.isNotBlank() } ?: return false
            val uri = runCatching { Uri.parse(uriText) }.getOrNull() ?: return false
            return when (uri.scheme) {
                "file" -> uri.path?.let { File(it).isFile } == true
                "content" -> runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
                else -> false
            }
        }

        internal fun encodePlaybackState(state: PersistedPlaybackState): String {
            val clean = prepareForStorage(state)
            val root = JSONObject()
            root.put("version", VERSION)
            root.put("currentIndex", clean.currentIndex)
            root.put("positionMs", clean.positionMs)
            root.put("repeatMode", clean.repeatMode)
            root.put("shuffle", clean.shuffle)
            if (clean.queueName.isNotEmpty()) root.put("queueName", clean.queueName)
            root.put("beforeSize", clean.beforeSize)
            root.put("windowSize", clean.windowSize)

            val queueJson = JSONArray()
            val encodedTracks = JSONArray(encodePins(clean.queue.map { it.track }))
            for (i in 0 until encodedTracks.length()) {
                val entry = encodedTracks.getJSONObject(i)
                if (clean.queue[i].queued) entry.put("queued", true)
                queueJson.put(entry)
            }
            root.put("queue", queueJson)

            clean.originalQueue?.let { original ->
                root.put("originalQueue", JSONArray(encodePins(original)))
            }
            return root.toString()
        }

        internal fun decodePlaybackState(raw: String?): PersistedPlaybackState? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val root = JSONObject(raw)
                if (root.optInt("version", VERSION) != VERSION) return@runCatching null
                val queueArray = root.optJSONArray("queue") ?: return@runCatching null
                val queue = ArrayList<PersistedQueueItem>(queueArray.length())
                for (i in 0 until queueArray.length()) {
                    val entry = queueArray.optJSONObject(i) ?: continue
                    val track = decodePins("[$entry]").firstOrNull() ?: continue
                    queue += PersistedQueueItem(
                        track = sanitizeTrackForPersistence(track),
                        queued = entry.optBoolean("queued", false),
                    )
                }
                if (queue.isEmpty()) return@runCatching null
                val currentIndex = root.optInt("currentIndex", 0).coerceIn(0, queue.lastIndex)
                val positionMs = root.optLong("positionMs", 0L).coerceAtLeast(0L)
                val repeatMode = root.optInt("repeatMode", Player.REPEAT_MODE_OFF)
                    .coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
                val shuffle = root.optBoolean("shuffle", false)
                val queueName = root.optString("queueName", "")
                val beforeSize = root.optInt("beforeSize", 0).coerceIn(0, queue.size)
                val windowSize = root.optInt("windowSize", queue.size - beforeSize)
                    .coerceIn(0, queue.size - beforeSize)
                val originalQueue = root.optJSONArray("originalQueue")
                    ?.let { decodePins(it.toString()).map(::sanitizeTrackForPersistence) }
                    ?.takeIf { it.isNotEmpty() }
                PersistedPlaybackState(
                    queue = queue,
                    currentIndex = currentIndex,
                    positionMs = positionMs,
                    repeatMode = repeatMode,
                    shuffle = shuffle,
                    originalQueue = originalQueue,
                    queueName = queueName,
                    beforeSize = beforeSize,
                    windowSize = windowSize,
                )
            }.getOrNull()
        }
    }
}
