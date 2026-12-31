package com.suna.player.data

import com.suna.player.domain.searchable
import java.time.LocalDate
import java.util.PriorityQueue

internal data class Suggestion(val item: Item, val why: String)

private fun String.tag(): String? {
    if (isBlank()) return null
    return searchable(this).takeUnless {
        it.isBlank() || it == "unknown" || it == "unknown artist" || it == "unknown album" ||
            it == "various artists" || it == "unclassified"
    }
}

private val Item.performer get() = (mark.artist ?: media.artist).tag()
private val Item.record get() = (mark.album ?: media.album).tag()
private val Item.folderName get() = media.folder.trimEnd('/').substringAfterLast('/').tag()
    ?.takeUnless { it in setOf("music", "video", "videos", "downloads", "download") }

private data class Candidate(val item: Item, val why: String, val points: Int, val tie: Int)
private class ArtistQueue(val items: List<Candidate>) {
    var index = 0
    val head get() = items[index]
    val score get() = head.points - index * 5
}

private fun diverse(ranked: List<Candidate>, limit: Int): List<Suggestion> {
    // Advance each artist independently, leaving the most recently played artist out
    // of the heap for one turn when there is a choice.
    val heap = PriorityQueue(compareByDescending<ArtistQueue> { it.score }.thenBy { it.head.tie }
        .thenBy { it.head.item.uri })
    ranked.groupBy { it.item.performer ?: it.item.uri }.values.forEach { group ->
        heap.add(ArtistQueue(group.sortedWith(compareByDescending<Candidate> { it.points }
            .thenBy { it.tie }.thenBy { it.item.uri })))
    }
    return buildList {
        var previous: ArtistQueue? = null
        while (size < limit && (heap.isNotEmpty() || previous != null)) {
            val artist = if (heap.isEmpty()) checkNotNull(previous) else heap.remove().also { previous?.let(heap::add) }
            add(Suggestion(artist.head.item, artist.head.why))
            artist.index++
            previous = artist.takeIf { it.index < it.items.size }
        }
    }
}

/** Local metadata, playlist membership and listener-owned favorites only. Never send a seed to a service. */
internal fun localRadio(
    seed: Item, accessible: List<Item>, playlists: Collection<List<Entry>>,
    day: LocalDate = LocalDate.now(), limit: Int = 25,
): List<Suggestion> {
    if (seed.online || limit <= 0) return emptyList()
    val artist = seed.performer
    val record = seed.record
    val genre = seed.media.genre.tag()
    val folder = seed.folderName
    val shared = playlists.asSequence().filter { list -> list.any { it.uri == seed.uri } }
        .flatten().map(Entry::uri).toSet()
    val salt = seed.uri.hashCode() xor day.toEpochDay().toInt()
    val seen = hashSetOf(seed.uri)
    val candidates = accessible.mapNotNull { song ->
        if (song.online || !seen.add(song.uri) || song.video && !song.musicVideo && song.uri !in shared) return@mapNotNull null
        val sameArtist = artist != null && artist == song.performer
        val sameAlbum = record != null && record == song.record
        val sameGenre = genre != null && genre == song.media.genre.tag()
        val together = song.uri in shared
        val reason = when {
            sameAlbum -> "Same album"
            sameArtist -> "Same artist"
            together -> "Shared playlist"
            sameGenre -> "More " + seed.media.genre
            folder != null && folder == song.folderName -> "Same folder"
            else -> return@mapNotNull null
        }
        val points = (if (sameArtist) 8 else 0) + (if (sameAlbum) 7 else 0) +
            (if (sameGenre) 4 else 0) + (if (together) 6 else 0) + (if (song.mark.favorite) 2 else 0)
        Candidate(song, reason, points, Integer.rotateLeft(song.uri.hashCode() xor salt, 11) * 0x45d9f3b)
    }
    val related = candidates.filter { it.why != "Same folder" }
    return diverse(related.ifEmpty { candidates }, limit)
}

internal fun playlistSuggestions(
    candidates: List<Item>, members: List<Item>, history: Boolean,
    skip: Set<String> = emptySet(), limit: Int = 4,
): List<Suggestion> {
    val existing = members.mapTo(hashSetOf(), Item::uri)
    val local = members.filterNot(Item::online)
    val artists = local.mapNotNull { it.performer }.toSet()
    val genres = local.mapNotNull { it.media.genre.tag() }.toSet()
    val albums = local.mapNotNull { it.record }.toSet()
    val recent = if (history) candidates.asSequence().filter { !it.online && it.mark.lastPlayed > 0 }
        .sortedByDescending { it.mark.lastPlayed }.take(20).map(Item::uri).toSet() else emptySet()
    val options = candidates.mapIndexedNotNull { index, song ->
        if (song.online || song.uri in skip || !existing.add(song.uri)) return@mapIndexedNotNull null
        val matchesArtist = song.performer in artists
        val matchesGenre = song.media.genre.tag() in genres
        val matchesAlbum = song.record in albums
        val why = when {
            matchesAlbum -> "Same album"
            matchesArtist -> "Artist in this playlist"
            matchesGenre -> "Similar genre"
            song.mark.favorite -> "Favorite"
            song.uri in recent -> "Recently played"
            else -> return@mapIndexedNotNull null
        }
        val score = (if (matchesAlbum) 7 else 0) + (if (matchesArtist) 6 else 0) +
            (if (matchesGenre) 3 else 0) + (if (song.mark.favorite) 2 else 0) + (if (song.uri in recent) 1 else 0)
        Candidate(song, why, score, index)
    }
    return diverse(options, limit)
}

internal fun forgottenFavorites(items: List<Item>, now: Long = System.currentTimeMillis()): List<Item> {
    val cutoff = now - 90L * 24 * 60 * 60 * 1000
    return items.filter { !it.online && it.mark.favorite && it.mark.lastPlayed in 1..cutoff }
        .sortedWith(compareByDescending<Item> { it.mark.plays }.thenBy { it.mark.lastPlayed })
}
