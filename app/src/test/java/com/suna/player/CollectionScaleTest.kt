package com.suna.player

import com.suna.player.data.*
import com.suna.player.domain.Query
import org.junit.Assert.*
import org.junit.Test
import kotlin.system.measureNanoTime

/** A large multilingual index, including inaccessible folders and title overrides. */
class CollectionScaleTest {
    @Test fun searchesFiftyThousandRecords() {
        val rows = List(50_000) { n ->
            val title = if (n == 313) "नदीको गीत" else "Mélodie $n"
            Media("content://collection/$n", "store:primary:false", "$title.flac",
                if (n % 50 == 0) "Voice/Notes" else "Music/Disc " + (n / 10),
                false, title, "Artist " + (n % 300), "Season " + (n % 500),
                duration = 195_000L, size = 15_000_000L + n)
        }
        val overrides = listOf(Mark(rows[912].uri, title = "Himalayan Dawn"))
        val filters = Filters(false, 10, setOf("Voice"), true)
        val times = linkedMapOf<String, Long>()
        lateinit var library: Library
        times["build"] = measureNanoTime { library = buildLibrary(rows, overrides, filters) }
        assertEquals(49_000, library.items.size)
        fun find(label: String, search: String, expected: Int) {
            val query = Query(search)
            times[label] = measureNanoTime {
                val matches = library.items.filter { query.matches(it.terms) }
                assertEquals(expected, matches.size)
            }
        }
        find("first", "mel", 48_999)
        find("warm", "mel", 48_999)
        find("typo", "himalaayn", 1)
        find("nepali", "नदी", 1)
        find("multi", "mel disc", 48_999)
        println("Suna 50k (ms) " + times.mapValues { it.value / 1_000_000 })
    }
}
