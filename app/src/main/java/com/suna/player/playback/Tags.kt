package com.suna.player.playback

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.CommentFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment

data class Tags(val lyrics: String? = null, val gain: Float? = null, val audio: String = "", val video: String = "")

internal fun unsynchronizedLyrics(bytes: ByteArray): String? {
    if (bytes.size !in 5..524288) return null
    val charset = when (bytes[0].toInt()) {
        0 -> Charsets.ISO_8859_1
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> return null
    }
    val width = if (bytes[0].toInt() in 1..2) 2 else 1
    var p = 4 // encoding, ISO language
    while (p + width <= bytes.size) {
        val end = bytes[p].toInt() == 0 && (width == 1 || bytes[p+1].toInt() == 0)
        p += width
        if (end) return String(bytes, p, bytes.size - p, charset).trim('\u0000', '\uFEFF', ' ', '\n')
    }
    return null
}

@OptIn(UnstableApi::class)
internal fun readTags(tracks: Tracks): Tags {
    var lyrics: String? = null
    var gain: Float? = null
    var audio = ""
    var video = ""
    fun add(key: String, value: String?) {
        if (value.isNullOrEmpty()) return
        when (key.uppercase()) {
            "REPLAYGAIN_TRACK_GAIN", "REPLAYGAIN_ALBUM_GAIN" -> {
                if (gain == null || key.contains("track", true))
                    gain = value.trim().substringBefore(" ").toFloatOrNull()?.takeIf { it.isFinite() }
            }
            "LYRICS", "UNSYNCEDLYRICS", "USLT" -> lyrics = value.take(524288)
        }
    }
    for (group in tracks.groups) for (index in 0 until group.length) {
        val format = group.getTrackFormat(index)
        val mime = format.sampleMimeType.orEmpty()
        if (mime.startsWith("audio/")) {
            audio = listOfNotNull(mime, format.sampleRate.takeIf { it > 0 }?.let { "$it Hz" },
                format.channelCount.takeIf { it > 0 }?.let { "$it ch" }).joinToString(" · ")
        } else if (mime.startsWith("video/")) video = mime
        val metadata: Metadata = format.metadata ?: continue
        for (i in 0 until metadata.length()) {
            when (val entry = metadata[i]) {
                is TextInformationFrame -> add(entry.description ?: entry.id, entry.values.firstOrNull())
                is VorbisComment -> add(entry.key, entry.value)
                is CommentFrame -> add(entry.description, entry.text)
                is BinaryFrame -> if (entry.id == "USLT" || entry.id == "ULT") add("USLT", unsynchronizedLyrics(entry.data))
            }
        }
    }
    return Tags(lyrics, gain, audio, video)
}
