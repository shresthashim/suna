package com.suna.player.ui

import androidx.compose.runtime.Composable
import com.suna.player.data.Access
import com.suna.player.data.Library
import com.suna.player.design.Empty

internal fun welcomeHint(access: Access): String = when {
    access.full -> "Browse music and videos on this device."
    access.partial && access.audio -> "Browse your music and selected videos."
    access.partial -> "Browse the videos you selected."
    access.audio -> "Browse your music. You can add videos later."
    access.video -> "Browse your videos. You can add music later."
    else -> "Play files on your phone, or skip to explore online music."
}

internal enum class MediaHint(val title: String, val detail: String) {
    AudioOff("Audio access is off", "Choose a music folder or change what Android shares with Suna."),
    VideoOff("Video access is off", "Choose a video folder or change what Android shares with Suna."),
    Selected("No videos to show", "Android shares only selected videos. Choose more or check your library filters."),
    NoSongs("No songs found", "Choose a folder with songs or check your library filters."),
    NoVideos("No videos found", "Choose a folder with videos or check your library filters."),
    Classify("No music videos yet", "Open a video’s menu and turn on Music video to add it here."),
}

// Use the visible library, including files from folder grants. An empty search
// or a playlist containing every video does not imply a missing permission.
internal fun mediaHint(category: String, access: Access, library: Library): MediaHint? {
    if (!library.ready) return null
    return when (category) {
        "Songs" -> when {
            library.hasSongs -> null
            access.audio -> MediaHint.NoSongs
            else -> MediaHint.AudioOff
        }
        "Videos", "Music videos" -> when {
            library.hasVideos -> if (category == "Music videos") MediaHint.Classify else null
            access.video -> MediaHint.NoVideos
            access.partial -> MediaHint.Selected
            else -> MediaHint.VideoOff
        }
        else -> null
    }
}

@Composable
internal fun EmptyMedia(hint: MediaHint) {
    val model = ui
    if (hint == MediaHint.Classify) {
        Empty(hint.title, hint.detail, "Browse videos") { model.go(Page.Collection, "Videos") }
    } else {
        Empty(hint.title, hint.detail, "Manage library") { model.go(Page.Storage) }
    }
}
