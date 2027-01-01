package com.suna.player.data

import com.suna.player.domain.likelyMusicVideo
import com.suna.player.domain.searchable

/** A source row with the listener’s local overrides applied. */
data class Item(val media: Media, val mark: Mark = Mark(media.uri)) {
    val uri get() = media.uri
    val title = mark.title ?: media.title.ifBlank { media.file }
    val artist = mark.artist ?: media.artist.ifBlank { "Unknown artist" }
    val album = mark.album ?: media.album.ifBlank { "Unknown album" }
    val video get() = media.video
    internal val downloaded get() = !video && !online && media.folder == MUSIC_DOWNLOADS
    val musicVideo = video && (mark.musicVideo ?: likelyMusicVideo(media.file, media.folder, media.duration, media.artist))
    val duration get() = media.duration
    val credit get() = when {
        media.online -> "${provider.label} · $artist"
        media.artist.isBlank() && mark.artist == null && video -> media.folder.trimEnd('/').substringAfterLast('/')
        else -> artist
    }
    val terms by lazy(LazyThreadSafetyMode.PUBLICATION) {
        searchable("$title $artist $album " + media.genre + " " + media.folder + " " + media.file)
    }
}

data class Filters(val hidden: Boolean, val duration: Int, val excluded: Set<String>, val merge: Boolean,
    val online: Boolean = false, val history: Boolean = true) {
    constructor(options: Options) : this(options[Pref.hidden], options[Pref.minDuration],
        options[Pref.excluded], options[Pref.duplicates], options[Pref.online], options[Pref.history])
}

/** Filtered device items and separately resolved streams, published as a single snapshot. */
data class Library(
    val items: List<Item> = emptyList(),
    val duplicateCandidates: List<Item> = emptyList(),
    val hidden: List<Item> = emptyList(),
    val byId: Map<String, Item> = items.associateBy(Item::uri),
    val ready: Boolean = false,
    val streams: List<Item> = emptyList(),
    val history: Boolean = true,
) {
    // Compute these once when building the filtered snapshot off the UI thread.
    val hasSongs = items.any { !it.video }
    val hasDownloads = items.any(Item::downloaded)
    val hasVideos = items.any(Item::video)
}
