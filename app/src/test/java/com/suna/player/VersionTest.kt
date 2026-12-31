package com.suna.player

import com.suna.player.data.*
import org.junit.Assert.*
import org.junit.Test

class VersionTest {
    private fun song(n: Int, title: String, who: String = "Mira", duration: Long = 165000) =
        Item(Media("content://recording/$n", "test", "t$n", "Music", false, title, who, duration = duration))

    @Test fun compareAlternateVersionsByTrackAndPerformerWithoutMixingSources() {
        val current = song(1, "Amber Light")
        val edit = song(2, "Amber Light (Acoustic)", duration = 177000)
        val remaster = song(3, "Amber Light [Remastered 2025]")
        val other = song(4, "Amber Light (Live Session)", "Other")
        val stream = streamResult("abc", "Amber Light", "Mira", "Pop", 165, null)!!.item
        assertEquals(listOf(remaster, edit), versionsOf(current, listOf(current, edit, remaster, other, stream, edit)))
        assertFalse(current.sameTiming(edit))
        assertTrue(current.sameTiming(remaster))
        assertEquals("साँझ", versionTitle("साँझ (Official Music Video)"))
        assertEquals("What (If)", versionTitle("What (If)"))
        assertTrue(versionsOf(song(5, "One", ""), listOf(song(6, "One", ""))).isEmpty())
    }
}
