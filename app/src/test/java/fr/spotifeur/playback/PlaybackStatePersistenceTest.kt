package fr.spotifeur.playback

import androidx.media3.common.Player
import fr.spotifeur.data.LOCAL_TRACK_PREFIX
import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import fr.spotifeur.data.youtube.YTM_TRACK_PREFIX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PlaybackStatePersistenceTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun spotifyTrack(id: String, title: String = "Song $id", durationMs: Int = 210_000) = Music(
        id = "spotify:track:$id",
        title = title,
        subtitle = "Artist $id",
        kind = MusicKind.Track,
        imageUrl = "https://i.scdn.co/image/$id",
        durationMs = durationMs,
        album = "Album $id",
        mediaUri = "https://ephemeral.example.com/stream/$id.m3u8",
        quality = "FLAC",
    )

    private fun ytmTrack(id: String, durationMs: Int = 185_000) = Music(
        id = "$YTM_TRACK_PREFIX$id",
        title = "YTM $id",
        subtitle = "YTM Artist",
        kind = MusicKind.Track,
        durationMs = durationMs,
        mediaUri = "https://rr1---sn-abc.googlevideo.com/videoplayback?id=$id",
    )

    private fun localTrack(id: String, uri: String = "content://media/external/audio/media/$id", durationMs: Int = 240_000) = Music(
        id = "$LOCAL_TRACK_PREFIX$id",
        title = "Local $id",
        subtitle = "Local Artist",
        kind = MusicKind.Track,
        durationMs = durationMs,
        mediaUri = uri,
    )

    @Test
    fun roundTripSavesAndRestoresFullQueuePositionRepeatShuffleWithoutEphemeralUrls() {
        val dir = tempFolder.newFolder("store1")
        val t1 = spotifyTrack("1")
        val t2 = ytmTrack("yt2")
        val t3 = localTrack("3")
        val originalOrder = listOf(t1, t3, t2)
        val initial = PersistedPlaybackState(
            queue = listOf(
                PersistedQueueItem(t1, queued = false),
                PersistedQueueItem(t2, queued = true),
                PersistedQueueItem(t3, queued = false),
            ),
            currentIndex = 1,
            positionMs = 64_321L,
            repeatMode = Player.REPEAT_MODE_ALL,
            shuffle = true,
            originalQueue = originalOrder,
            queueName = "Roadtrip Mix",
            beforeSize = 0,
            windowSize = 3,
        )

        val writerStore = PlaybackStateStore(dir)
        writerStore.saveNow(initial)

        val readerStore = PlaybackStateStore(dir)
        val restored = readerStore.loadSanitized { true }
        assertNotNull(restored)
        restored!!

        assertEquals(3, restored.queue.size)
        assertEquals(1, restored.currentIndex)
        assertEquals(64_321L, restored.positionMs)
        assertEquals(Player.REPEAT_MODE_ALL, restored.repeatMode)
        assertTrue(restored.shuffle)
        assertEquals("Roadtrip Mix", restored.queueName)
        assertFalse(restored.queue[0].queued)
        assertTrue(restored.queue[1].queued)
        assertFalse(restored.queue[2].queued)

        // Ephemeral streaming URLs on remote tracks must never persist, while local content URI stays.
        assertNull(restored.queue[0].track.mediaUri)
        assertNull(restored.queue[1].track.mediaUri)
        assertEquals("content://media/external/audio/media/3", restored.queue[2].track.mediaUri)

        assertEquals(listOf(t1.id, t3.id, t2.id), restored.originalQueue?.map(Music::id))
    }

    @Test
    fun missingEarlierTrackRemapsCurrentIndexAndPreservesPosition() {
        val dir = tempFolder.newFolder("store2")
        val missingLocal = localTrack("99", uri = "file:///nonexistent/deleted.mp3")
        val t2 = spotifyTrack("2", durationMs = 200_000)
        val t3 = ytmTrack("yt3")

        val store = PlaybackStateStore(dir)
        store.saveNow(
            PersistedPlaybackState(
                queue = listOf(
                    PersistedQueueItem(missingLocal),
                    PersistedQueueItem(t2),
                    PersistedQueueItem(t3),
                ),
                currentIndex = 1,
                positionMs = 95_000L,
                repeatMode = Player.REPEAT_MODE_ONE,
            )
        )

        val restored = PlaybackStateStore(dir).loadSanitized { track -> track.id != missingLocal.id }
        assertNotNull(restored)
        restored!!
        assertEquals(listOf(t2.id, t3.id), restored.queue.map { it.track.id })
        assertEquals(0, restored.currentIndex)
        assertEquals(95_000L, restored.positionMs)
        assertEquals(Player.REPEAT_MODE_ONE, restored.repeatMode)
    }

    @Test
    fun missingCurrentTrackAdvancesGracefullyAndResetsPosition() {
        val dir = tempFolder.newFolder("store3")
        val t1 = spotifyTrack("1")
        val missingCurrent = localTrack("404", uri = "content://media/external/audio/media/404")
        val t3 = spotifyTrack("3")

        val store = PlaybackStateStore(dir)
        store.saveNow(
            PersistedPlaybackState(
                queue = listOf(
                    PersistedQueueItem(t1),
                    PersistedQueueItem(missingCurrent),
                    PersistedQueueItem(t3),
                ),
                currentIndex = 1,
                positionMs = 72_000L,
            )
        )

        val restored = PlaybackStateStore(dir).loadSanitized { track -> track.id != missingCurrent.id }
        assertNotNull(restored)
        restored!!
        assertEquals(listOf(t1.id, t3.id), restored.queue.map { it.track.id })
        assertEquals(1, restored.currentIndex)
        assertEquals(0L, restored.positionMs)
    }

    @Test
    fun allTracksUnavailableReturnsNullAndClearsState() {
        val dir = tempFolder.newFolder("store4")
        val store = PlaybackStateStore(dir)
        store.saveNow(
            PersistedPlaybackState(
                queue = listOf(PersistedQueueItem(localTrack("404"))),
                currentIndex = 0,
                positionMs = 12_000L,
            )
        )

        val restored = PlaybackStateStore(dir).loadSanitized { false }
        assertNull(restored)
        assertFalse(File(dir, "playback-state.json").exists())
    }

    @Test
    fun serviceSyncPreservesBeforeAndAfterWindowWithoutDuplicates() {
        val dir = tempFolder.newFolder("store5")
        val tracks = (0 until 6).map { spotifyTrack(it.toString()) }
        val store = PlaybackStateStore(dir)
        store.saveNow(
            PersistedPlaybackState(
                queue = tracks.map { PersistedQueueItem(it) },
                currentIndex = 2,
                positionMs = 10_000L,
                repeatMode = Player.REPEAT_MODE_OFF,
                shuffle = false,
                queueName = "Long Playlist",
                beforeSize = 1,
                windowSize = 3,
            )
        )

        // Simulate SpotifeurPlaybackService advancing within window (tracks 1, 2, 3) to local index 2 (= full index 3)
        val liveWindow = listOf(tracks[1], tracks[2], tracks[3]).map { PersistedQueueItem(it) }
        store.syncFromService(
            liveWindow = liveWindow,
            windowIndex = 2,
            positionMs = 88_000L,
            repeatMode = Player.REPEAT_MODE_ALL,
            flush = true,
        )

        val reloaded = PlaybackStateStore(dir).loadSanitized { true }
        assertNotNull(reloaded)
        reloaded!!
        assertEquals(tracks.map(Music::id), reloaded.queue.map { it.track.id })
        assertEquals(3, reloaded.currentIndex)
        assertEquals(88_000L, reloaded.positionMs)
        assertEquals(Player.REPEAT_MODE_ALL, reloaded.repeatMode)
        assertEquals("Long Playlist", reloaded.queueName)
    }

    @Test
    fun corruptedFileAndClearAreHandledSafely() {
        val dir = tempFolder.newFolder("store6")
        File(dir, "playback-state.json").writeText("{truncated json")
        assertNull(PlaybackStateStore(dir).loadSanitized { true })

        val store = PlaybackStateStore(dir)
        store.saveNow(PersistedPlaybackState(listOf(PersistedQueueItem(spotifyTrack("9"))), 0, 5_000L))
        assertNotNull(store.loadRaw())
        store.clear()
        assertNull(PlaybackStateStore(dir).loadRaw())
    }
}
