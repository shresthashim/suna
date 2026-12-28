package com.suna.player

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.domain.Query
import com.suna.player.domain.smartShuffle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/** Correctness and comparative timings. No pass threshold depends on emulator speed. */
@RunWith(AndroidJUnit4::class)
class LargeLibraryTest {
    private val count = 10_000
    private val timings = linkedMapOf<String, Long>()

    private inline fun <T> measure(label: String, block: () -> T): T {
        val start = SystemClock.elapsedRealtimeNanos()
        return block().also { timings[label] = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000L }
    }

    @Test fun indexesSearchesAndReconcilesTenThousandRows() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SunaDatabase::class.java).build()
        try {
            val dao = db.library()
            val files = List(count) { n ->
                val video = n % 10 == 0
                val title = if (n == 2307) "Kathmandu at dawn" else "Overlook $n"
                Media("content://synthetic/$n", "lab", title + if (video) ".mp4" else ".flac",
                    "Music/Studio " + (n % 40), video, title, "Composer " + (n % 600),
                    "Season " + (n % 300), "Acoustic", 180_000, 5_000_000L + n, n.toLong())
            }
            val scan = ScanPoint("lab", "test", 1)
            measure("store") { dao.applyScan(files, emptyList(), scan) }
            val stored = measure("read") { dao.library().first() }
            val library = measure("filter") { buildLibrary(stored, emptyList(), Filters(false, 0, emptySet(), true)) }
            assertEquals(count, library.byId.size)
            assertEquals(count / 10, library.items.count(Item::musicVideo))
            fun results(text: String): List<Item> {
                val query = Query(text)
                return library.items.filter { query.matches(it.terms) }
            }
            val first = measure("firstSearch") { results("daw") }
            assertEquals(files[2307].uri, first.single().uri)
            assertEquals(first, measure("warmSearch") { results("daw") })
            assertEquals(first, measure("typo") { results("kathmadu") })
            val shuffled = measure("smartShuffle") { smartShuffle(library.items, Random(41)) { it.artist } }
            assertEquals(count, shuffled.distinctBy(Item::uri).size)
            assertFalse(shuffled.zipWithNext().any { (a, b) -> a.artist == b.artist })
            val rows = shuffled.mapIndexed { index, item -> QueueRow(index, item.uri) }
            measure("saveQueue") { dao.snapshot(rows, Playback(current = 512), emptyList()) }
            assertEquals(rows, dao.queue())
            val removed = files.take(2101).map(Media::uri)
            measure("remove") { dao.applyScan(emptyList(), removed, scan.copy(generation = 2)) }
            assertEquals(count - removed.size, dao.library().first().size)
            assertEquals(2L, dao.checkpoint("lab")?.generation)
            Log.i("SunaLibrary", "10k rows (ms) $timings")
        } finally {
            db.close()
        }
    }
}
