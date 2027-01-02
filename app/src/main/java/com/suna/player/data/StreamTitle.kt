package com.suna.player.data

import androidx.room.Entity
import androidx.room.PrimaryKey

internal const val TITLE_LIFETIME_MS = 28L * 24 * 60 * 60 * 1000

/** Only labels for referenced YouTube recordings. No URLs, pictures, search text or playback rights. */
@Entity
data class StreamTitle(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val savedAt: Long,
) {
    internal fun mediaAt(now: Long): Media? {
        if (savedAt <= 0 || now < savedAt || now - savedAt >= TITLE_LIFETIME_MS) return null
        val id = youtubeId(uri) ?: return null
        return youtubeResult(id, title, artist, album, duration / 1000L, null)?.item?.media
    }
}

internal fun savedStreams(ids: List<String>, titles: List<StreamTitle>, now: Long): List<Media> {
    val byUri = titles.associateBy(StreamTitle::uri)
    return ids.mapNotNull { uri -> byUri[uri]?.mediaAt(now) ?: streamBookmark(uri) }
}

/** Called serially when preferences, references or fetched metadata change. Never observe our own writes. */
internal suspend fun LibraryDao.syncStreamTitles(
    enabled: Boolean, ids: List<String>, details: Map<String, StreamResult>, now: Long,
) {
    val saved = readStreamTitles().associateBy(StreamTitle::uri)
    val keep = if (enabled) ids.filterTo(hashSetOf()) { youtubeId(it) != null } else emptySet()
    val stale = saved.values.filter { it.uri !in keep || it.mediaAt(now) == null }
    stale.map(StreamTitle::uri).chunked(800).forEach { deleteStreamTitles(it) }
    if (keep.isEmpty()) return
    val changed = details.mapNotNull { (uri, result) ->
        val media = result.item.media
        // Only a fresh catalog response has a cover key. Replaying an old label must not extend its life.
        if (uri !in keep || uri != media.uri || result.cover == null || !media.online ||
            result.item.needsDetails || saved[uri]?.mediaAt(now) == media) return@mapNotNull null
        StreamTitle(uri, media.title, media.artist, media.album, media.duration, now)
    }
    if (changed.isNotEmpty()) saveStreamTitles(changed)
}
