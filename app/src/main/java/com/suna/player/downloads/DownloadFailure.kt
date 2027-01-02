package com.suna.player.downloads

import com.suna.player.data.Provider
import com.suna.player.data.provider
import com.suna.player.online.*

internal val OriginalType.label get() = if (this == OriginalType.Opus) "Opus" else extension.uppercase()

/** A new choice always needs a new Save. Never reuse a picker URI or resend a failed format. */
internal fun Original.alternativeAfter(error: Exception): Original? {
    if (track.item.provider != Provider.YouTube) return null
    val fileFailure = error is AudioFileChanged || error is DownloadUnavailable ||
        error is AudioFileError && error.status in setOf(403, 404, 410)
    if (!fileFailure) return null
    val remaining = choices.filterNot { it.type == type }
    val next = remaining.firstOrNull { it.type == OriginalType.Aac } ?: remaining.firstOrNull() ?: return null
    return copy(choices = remaining, parallel = false).choose(next)
}

internal fun downloadMessage(provider: Provider, error: Exception, type: OriginalType? = null): String {
    val service = provider.label
    val request = if (type == null) "download request" else type.label + " download"
    return when (error) {
        is OriginalTooLarge -> "The audio file exceeds 256 MiB."
        is UnavailableMusic -> when (error.issue) {
            MusicIssue.SignIn -> "YouTube Music requires sign-in for this recording."
            MusicIssue.Service -> "YouTube Music couldn’t load this recording. Try again later."
            MusicIssue.Recording -> if (type == OriginalType.Aac) "A complete AAC track isn’t available."
                else "This recording isn’t available to download right now."
        }
        is CatalogError -> when (error.status) {
            401 -> "$service requires sign-in for this download."
            403 -> "$service declined the $request (403)."
            404, 410 -> "$service could no longer find this audio file."
            429 -> "$service is receiving too many requests. Try again later."
            else -> "$service couldn’t complete the $request. Try again later."
        }
        is AudioFileChanged -> "The selected audio file changed. Check the format and size again."
        is DownloadUnavailable -> when {
            type != null -> "Suna couldn’t verify the complete ${type.label} file."
            provider == Provider.Audius -> "No supported original is available for this Audius track."
            else -> "No supported audio format is available for this song."
        }
        else -> if (type == null) "Couldn’t check this download. Check your connection."
            else "Couldn’t save the audio. Check your connection and storage space."
    }
}
