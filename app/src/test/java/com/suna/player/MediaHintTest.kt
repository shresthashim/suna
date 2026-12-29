package com.suna.player

import com.suna.player.data.*
import com.suna.player.ui.MediaHint
import com.suna.player.ui.mediaHint
import org.junit.Assert.*
import org.junit.Test

class MediaHintTest {
    private val audioOnly = Access(audio = true, video = false, partial = false)
    private val videoOnly = Access(audio = false, video = true, partial = false)
    private val treeOnly = Access(audio = false, video = false, partial = false)
    private val none = Library(ready = true)
    private val song = Media("one", "content://folder", "Lake.mp3", "Music", false)
    private val clip = Media("two", "content://folder", "Film.mp4", "Movies", true)

    @Test fun accessAdviceIsSpecificToTheMissingCategory() {
        assertEquals(MediaHint.AudioOff, mediaHint("Songs", videoOnly, none))
        assertEquals(MediaHint.VideoOff, mediaHint("Videos", audioOnly, none))
        assertEquals(MediaHint.VideoOff, mediaHint("Music videos", audioOnly, none))
        assertEquals(MediaHint.NoSongs, mediaHint("Songs", audioOnly, none))
        assertEquals(MediaHint.NoVideos, mediaHint("Videos", videoOnly, none))
        assertNull(mediaHint("Favorites", treeOnly, none))
        assertNull(mediaHint("Videos", treeOnly, Library()))
    }

    @Test fun selectedVideoAccessIsDistinctFromDenial() {
        val selected = audioOnly.copy(partial = true)
        assertEquals(MediaHint.Selected, mediaHint("Videos", selected, none))
        assertEquals(MediaHint.Selected, mediaHint("Music videos", selected, none))
        assertEquals(MediaHint.NoSongs, mediaHint("Songs", selected, none))
    }

    @Test fun folderGrantsAndAlreadyListedItemsDoNotTriggerPermissionAdvice() {
        val library = Library(listOf(Item(song), Item(clip)), ready = true)
        assertNull(mediaHint("Songs", treeOnly, library))
        assertNull(mediaHint("Videos", treeOnly, library))
        assertEquals(MediaHint.Classify, mediaHint("Music videos", treeOnly, library))
        assertEquals(MediaHint.Classify, mediaHint("Music videos", videoOnly, library))
    }

    @Test fun aFilteredVideoCannotBeOfferedForClassification() {
        val hidden = buildLibrary(listOf(song, clip), listOf(Mark(clip.uri, hidden = true)),
            Filters(false, 0, emptySet(), true))
        assertTrue(hidden.hasSongs)
        assertFalse(hidden.hasVideos)
        assertEquals(MediaHint.NoVideos, mediaHint("Music videos", videoOnly, hidden))
    }
}
