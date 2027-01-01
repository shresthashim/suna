package com.suna.player

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryTest {
    private lateinit var db: SunaDatabase
    private lateinit var dao: LibraryDao
    private val file = Media("content://test/a", "sd", "test.flac", "Music", false)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), SunaDatabase::class.java).build()
        dao = db.library()
    }
    @After fun close() = db.close()

    @Test fun providerReferencesFollowQueueAndPersonalChoicesWithoutCachingTracks() = runBlocking {
        dao.save(Mark("audius:favorite", favorite = true))
        dao.save(Mark("audius:unliked"))
        dao.save(Mark("audius:history", lastPlayed = 124L))
        dao.save(Mix("mix", "Local name"))
        dao.add("mix", listOf(file.uri, "audius:playlist"))
        dao.insertQueue(listOf(QueueRow(0, "audius:temporary"), QueueRow(1, "audius:favorite")))
        assertEquals(setOf("audius:favorite", "audius:playlist", "audius:history", "audius:temporary"),
            dao.streamIds().first().toSet())
        assertTrue(dao.library().first().isEmpty())
        dao.clearPlays()
        dao.clearQueue()
        assertEquals(setOf("audius:favorite", "audius:playlist"), dao.streamIds().first().toSet())
    }

    @Test fun savedLabelsFollowOnlyYouTubeReferencesAndClearWhenDisabled() = runBlocking {
        val now = 8_000_000_000L
        val saved = checkNotNull(youtubeResult("hello123456", "सुन", "Artist", "Album", 170, null))
        val other = checkNotNull(youtubeResult("world123456", "Search only", "Group", "EP", 180, null))
        val second = checkNotNull(streamResult("Other", "Example", "Band", "", 220, "a".repeat(40)))
        val details = listOf(saved, other, second).associateBy { it.item.uri }
        dao.save(Mark(saved.item.uri, favorite = true))
        dao.insertQueue(listOf(QueueRow(0, second.item.uri)))
        val ids = dao.streamIds().first()
        dao.syncStreamTitles(true, ids, details, now)
        val labels = dao.streamTitles().first()
        assertEquals(saved.item.uri, labels.single().uri)
        assertEquals(saved.item.media, labels.single().mediaAt(now + 5000))
        assertNull(labels.single().mediaAt(now - 1))
        val hydrated = savedStreams(ids, labels, now).associateBy(Media::uri)
        assertEquals("सुन", hydrated[saved.item.uri]?.title)
        assertTrue(Item(hydrated.getValue(second.item.uri)).needsDetails)
        assertTrue(dao.library().first().isEmpty())
        dao.syncStreamTitles(true, ids, details, now + 1000L)
        assertEquals(labels, dao.readStreamTitles())
        val expired = now + 28L * 86_400_000L
        assertNull(labels.single().mediaAt(expired))
        dao.syncStreamTitles(true, ids, mapOf(saved.item.uri to StreamResult(saved.item, null)), expired)
        assertTrue(dao.readStreamTitles().isEmpty())
        dao.syncStreamTitles(true, ids, details, expired)
        dao.syncStreamTitles(false, ids, details, expired)
        assertTrue(dao.readStreamTitles().isEmpty())
        assertEquals(ids, dao.streamIds().first())
        dao.syncStreamTitles(true, ids, details, expired)
        dao.save(Mark(saved.item.uri))
        dao.syncStreamTitles(true, dao.streamIds().first(), details, expired)
        assertTrue(dao.streamTitles().first().isEmpty())
    }

    @Test fun dateDetailsExpireIndependentlyOfDailyTotals() = runBlocking {
        dao.save(Daily("2026-01-01", 442L))
        dao.save(DayTrack("2026-01-01", file.uri, 442L))
        dao.save(DayTrack("2026-01-02", file.uri, 300L))
        dao.save(DayTrack("2026-01-02", file.uri, 307L))
        dao.trimDayTracks("2026-01-02")
        assertTrue(dao.dayTracks("2026-01-01").first().isEmpty())
        assertEquals(442L, dao.seconds("2026-01-01"))
        assertEquals(307L, dao.dayTracks("2026-01-02").first().single().seconds)
        dao.clearDayTracks()
        assertNull(dao.daySeconds("2026-01-02", file.uri))
    }

    @Test fun missingStorageDoesNotEraseUserState() = runBlocking {
        dao.applyScan(listOf(file), emptyList(), ScanPoint("sd", "a", 23))
        dao.save(Mark(file.uri, favorite = true))
        dao.disconnect("sd")
        assertTrue(dao.library().first().isEmpty())
        assertNull(dao.checkpoint("sd"))
        dao.applyScan(listOf(file), emptyList(), ScanPoint("sd", "b", 2))
        assertEquals(file, dao.library().first().single())
        assertTrue(dao.mark(file.uri)!!.favorite)
    }

    private val card = file.copy(uri = "content://media/external/audio/media/89",
        source = "store:external:false", folder = "/storage/F7A0-121D/Music",
        size = 1560893, duration = 130038, modified = 1798518770)
    private val point = ScanPoint(card.source, "legacy", 0)

    @Test fun returningCardWithNewMediaIdKeepsPersonalDataAndRanks() = runBlocking {
        val old = card.uri
        dao.applyScan(listOf(card), emptyList(), point)
        val mark = Mark(old, favorite = true, title = "Trail Card", plays = 12, lastPlayed = 5530)
        dao.save(mark)
        dao.save(Resume(old, 33112))
        dao.save(Sidecar(old, "First line"))
        dao.save(Bookmark(old, 4000, "Verse"))
        dao.save(Bookmark(old, 8000, "Chorus"))
        dao.save(Mix("mix", "Outside"))
        dao.add("mix", listOf("phone", old, "offline"))
        dao.snapshot(listOf(QueueRow(0, old, 1), QueueRow(1, old, 0)), Playback(current = 1), emptyList())
        dao.applyScan(emptyList(), listOf(old), point)
        assertTrue(dao.library().first().isEmpty())
        assertEquals(old, dao.members("mix")[1].uri)

        // MediaStore on Android 8.1 assigns a new ID and DATE_ADDED on each mount.
        val next = card.copy(uri = "content://media/external/audio/media/93", added = 300)
        dao.applyScan(listOf(next), emptyList(), point)
        assertNull(dao.mark(old))
        assertEquals(mark.copy(uri = next.uri), dao.mark(next.uri))
        assertEquals(33112L, dao.position(next.uri))
        assertNull(dao.position(old))
        assertEquals(listOf(next.uri), dao.sidecarIds())
        assertEquals("First line", dao.lyrics(next.uri)?.lyrics)
        assertEquals(listOf(Bookmark(next.uri, 4000, "Verse"), Bookmark(next.uri, 8000, "Chorus")),
            dao.bookmarks().first())
        assertEquals(listOf(Entry("mix", "phone", 0), Entry("mix", next.uri, 1), Entry("mix", "offline", 2)),
            dao.members("mix"))
        assertEquals(listOf(QueueRow(0, next.uri, 1), QueueRow(1, next.uri, 0)), dao.queue())
        assertEquals(1, dao.playback()?.current)

        val third = next.copy(uri = "content://media/external/audio/media/97", added = 500)
        dao.applyScan(listOf(third), listOf(next.uri), point)
        assertEquals(listOf(mark.copy(uri = third.uri)), dao.marks().first())
        assertEquals(Entry("mix", third.uri, 1), dao.members("mix")[1])
    }

    @Test fun aPlaylistAloneCanReconnectAfterADriveDisconnect() = runBlocking {
        val song = card.copy(source = "store:f7a0-121d:false", folder = "Music")
        val scan = point.copy(source = song.source)
        dao.applyScan(listOf(song), emptyList(), scan)
        dao.save(Mix("mix", "Outside"))
        dao.add("mix", listOf(song.uri))
        dao.disconnect(song.source)
        val next = song.copy(uri = "content://media/f7a0-121d/audio/media/93")
        dao.applyScan(listOf(next), emptyList(), scan)
        assertEquals(listOf(Entry("mix", next.uri, 0)), dao.members("mix"))
    }

    @Test fun existingDestinationDataPreventsAPartialMove() = runBlocking {
        val next = card.copy(uri = "other")
        dao.applyScan(listOf(card), emptyList(), point)
        dao.save(Mark(card.uri, favorite = true))
        dao.save(Mix("mix", "Outside"))
        dao.add("mix", listOf(card.uri, next.uri))
        dao.applyScan(listOf(next), listOf(card.uri), point)
        assertEquals(listOf(card.uri, next.uri), dao.members("mix").map(Entry::uri))
        assertTrue(dao.mark(card.uri)!!.favorite)
        assertNull(dao.mark(next.uri))
        assertEquals(listOf(next), dao.library().first())
    }

    @Test fun failedBulkRemovalRollsBackEarlierBatchesAndPreservesUnselectedRanks() = runBlocking {
        val songs = List(1_205) { "song:$it" }
        dao.save(Mix("large", "Complete collection"))
        dao.save(Mix("other", "On rotation"))
        dao.add("large", songs)
        dao.add("other", listOf("song:801"))
        val before = dao.members("large")
        val keep = setOf("song:1", "song:500", "song:1204")
        val selected = songs.filterNot(keep::contains)
        val sqlite = db.openHelper.writableDatabase
        // Fail a later delete statement in this in-memory database, after at least one batch ran.
        sqlite.execSQL("""
            CREATE TRIGGER interrupt_removal BEFORE DELETE ON Entry
            WHEN OLD.uri = 'song:1000'
            BEGIN SELECT RAISE(ABORT, 'interrupted removal'); END
        """.trimIndent())
        val failure = runCatching { dao.removeEntries("large", selected) }.exceptionOrNull()
        assertTrue(failure?.message.orEmpty(), failure?.message?.contains("interrupted removal") == true)
        assertEquals(before, dao.members("large"))

        sqlite.execSQL("DROP TRIGGER interrupt_removal")
        dao.removeEntries("large", selected)
        dao.removeEntries("large", emptyList())
        assertEquals(before.filter { it.uri in keep }, dao.members("large"))
        assertEquals(listOf(Entry("other", "song:801", 0)), dao.members("other"))
    }

    @Test fun playlistMovesPreserveOfflineEntriesAndNeverChangeTheActiveQueue() = runBlocking {
        dao.save(Mix("mix", "In the hills"))
        dao.add("mix", listOf("a", "offline", "b", "discard", "c"))
        dao.removeEntries("mix", listOf("discard"))
        val queue = listOf(QueueRow(0, "a"), QueueRow(1, "b"))
        dao.snapshot(queue, Playback(position = 6180), emptyList())
        val shown = setOf("a", "b", "c")
        assertTrue(dao.moveInPlaylist("mix", "a", "c", shown))
        assertEquals(listOf("b", "offline", "c", "a"), dao.members("mix").map(Entry::uri))
        assertEquals(listOf(0, 1, 2, 4), dao.members("mix").map(Entry::rank))
        assertTrue(dao.moveInPlaylist("mix", "a", "b", shown))
        assertFalse(dao.moveInPlaylist("mix", "offline", "a", shown))
        assertFalse(dao.moveInPlaylist("mix", "c", "missing", shown))
        assertEquals(listOf("a", "offline", "b", "c"), dao.members("mix").map(Entry::uri))
        assertEquals(queue, dao.queue())
        assertEquals(6180L, dao.playback()?.position)
    }

    @Test fun restoredQueueUsesThePositionAndShuffleRanksOfTheSameSnapshot() = runBlocking {
        assertNull(dao.savedPlayback())
        val queue = listOf(QueueRow(0, "a", 2), QueueRow(1, "b", 0), QueueRow(2, "a", 1))
        val state = Playback(current = 2, position = 6500, shuffle = true, listen = true)
        dao.snapshot(queue, state, emptyList())
        assertEquals(SavedPlayback(state, queue), dao.savedPlayback())
        val seek = state.copy(position = 1234)
        dao.snapshot(null, seek, emptyList())
        assertEquals(SavedPlayback(seek, queue), dao.savedPlayback())
        dao.snapshot(emptyList(), Playback(), emptyList())
        assertEquals(SavedPlayback(Playback(), emptyList()), dao.savedPlayback())
    }

    @Test fun queueRepeatsAndPlaylistUniquenessAreIndependent() = runBlocking {
        dao.save(Mix("id", "Outside"))
        dao.add("id", listOf("a", "b", "a"))
        dao.add("id", listOf("c", "b"))
        assertEquals(listOf("a", "b", "c"), dao.members("id").map { it.uri })
        val queue = listOf(QueueRow(0, "a"), QueueRow(1, "a"))
        dao.snapshot(queue, Playback(current = 1), listOf(Resume("a", 3721)))
        dao.snapshot(null, Playback(current = 1, position = 4900), listOf(Resume("a", 4900)))
        assertEquals(queue, dao.queue())
        assertEquals(4900L, dao.position("a"))
        assertEquals(1, dao.playback()!!.current)
    }
}
