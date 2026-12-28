package com.suna.player

import androidx.datastore.preferences.core.preferencesOf
import com.suna.player.data.Options
import com.suna.player.data.Pref
import com.suna.player.playback.Transport
import com.suna.player.playback.tickInterval
import org.junit.Assert.*
import org.junit.Test

class TimingTest {
    private fun Transport.waitForTick(visible: Boolean = false, saver: Boolean = false,
        position: Long = 60_000, fade: Long = 0, speed: Float = 1f, start: Long = 0) =
        tickInterval(100_000, visible, saver, position, 180_000L, speed, fade, start)

    private val active = Transport(playing = true)
    @Test fun noWakeupsWhilePausedExceptAtTimerDeadline() {
        assertNull(Transport().waitForTick(visible = true))
        assertNull(Transport(loopB = 101_000).waitForTick())
        assertEquals(450_000L, Transport(sleepUntil = 550_000).waitForTick())
    }

    @Test fun androidSaverOrUserChoiceCanConservePowerWithoutChangingTheOther() {
        val standard = Options()
        val manual = Options(preferencesOf(Pref.powerSave.key to true))
        val system = active.copy(systemSaver = true)
        assertFalse(active.savingPower(standard))
        assertTrue(active.savingPower(manual))
        assertTrue(system.savingPower(standard))
        assertTrue(system.savingPower(manual))
        assertFalse(standard[Pref.powerSave])
        assertTrue(manual[Pref.powerSave])
    }

    @Test fun positionAndSleepAdaptToVisibilityAndSaver() {
        assertEquals(300L, active.waitForTick(visible = true))
        assertEquals(1_000L, active.waitForTick(visible = true, saver = true))
        assertEquals(1_000L, active.copy(sleepUntil = 500_000).waitForTick())
        assertEquals(50L, active.copy(sleepUntil = 105_000).waitForTick())
        assertEquals(16L, active.copy(sleepUntil = 100_016, fadeSleep = false).waitForTick())
    }

    @Test fun shortPollingIsReservedForActiveFadesAndLoops() {
        assertEquals(50L, active.waitForTick(fade = 1500, start = 99_900))
        assertEquals(1_000L, active.waitForTick(fade = 1500))
        assertEquals(50L, active.waitForTick(position = 179_900, fade = 1500))
        assertEquals(50L, active.copy(endOfTrack = true).waitForTick(position = 172_000))
        assertEquals(50L, active.copy(loopB = 61_500).waitForTick(speed = 2f))
        assertEquals(500L, active.copy(loopB = 61_500).waitForTick())
    }
}
