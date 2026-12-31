package com.suna.player.data

import com.suna.player.domain.searchable
import kotlin.math.abs

// Match common release labels at the end. Do not collapse arbitrary parts of a title.
private val suffix = Regex(
    """(?:\s*[\[(]|\s+[-–—]\s+)(?:official(?: music)? (?:video|audio)|music video|lyrics?(?: video)?|live(?: [^()\[\]]{1,48})?|acoustic(?: version)?|remaster(?:ed)?(?: \d{4})?|radio edit|single edit|instrumental|[^()\[\]]{1,32} remix)[\])]?\s*$""",
    RegexOption.IGNORE_CASE,
)

internal fun versionTitle(title: String): String = suffix.replace(title.trim(), "").trim().ifBlank { title }

internal fun versionsOf(current: Item, available: List<Item>): List<Item> {
    val title = searchable(versionTitle(current.title))
    val artist = searchable(current.artist)
    if (title.isBlank() || artist.isBlank() || artist in setOf("unknown artist", "unknown", "various artists")) return emptyList()
    val seen = hashSetOf(current.uri)
    return available.filter { candidate ->
        candidate.online == current.online && seen.add(candidate.uri) &&
            searchable(candidate.artist) == artist && searchable(versionTitle(candidate.title)) == title
    }.sortedBy { abs(current.duration - it.duration) }
}

internal fun Item.sameTiming(other: Item): Boolean =
    duration > 0 && other.duration > 0 && abs(duration - other.duration) <= 2000
