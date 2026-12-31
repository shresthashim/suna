package com.suna.player

import com.suna.player.playback.ListeningCounter
import com.suna.player.playback.ListeningCounter.Update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListeningCounterTest {
    private val counter = ListeningCounter()

    @Test fun batchesWholeSecondsAndCountsOnlyOnePlay() {
        counter.resume(100)
        repeat(14) { counter.advance(1_100L + it * 1_000, enabled = true) }
        assertNull(counter.take(force = false))
        counter.advance(15_850, enabled = true)
        assertEquals(Update(15, true), counter.take(force = false))
        counter.advance(16_100, enabled = true)
        assertEquals(Update(1, false), counter.take(force = true))
        assertNull(counter.take(force = true))
    }

    @Test fun pausedTimeDoesNotAccrueAndTheRemainderSurvivesResume() {
        counter.resume(100)
        counter.pause(800, enabled = true)
        assertNull(counter.take(force = true))
        counter.resume(90_000)
        counter.pause(90_300, enabled = true)
        assertEquals(Update(1, true), counter.take(force = true))
    }

    @Test fun privacyChangesDiscardPendingTimeAndStartANewPlay() {
        counter.resume(100)
        counter.advance(1_900, enabled = true)
        counter.advance(2_000, enabled = false)
        assertNull(counter.take(force = true))
        counter.reset(playingSinceMs = 14_000)
        counter.advance(15_300, enabled = true)
        assertEquals(Update(1, true), counter.take(force = true))
    }

    @Test fun changingTracksNeverCarriesOverFractionsOrPlayCounts() {
        counter.resume(100)
        counter.advance(2_000, enabled = true)
        assertEquals(Update(1, true), counter.take(force = true))
        counter.reset(playingSinceMs = 2_000)
        counter.advance(2_200, enabled = true)
        assertNull(counter.take(force = true))
        counter.advance(3_000, enabled = true)
        assertEquals(Update(1, true), counter.take(force = true))
    }

    @Test fun backwardAndDelayedCallbacksHaveBoundedCredit() {
        counter.resume(1_000)
        counter.advance(500, enabled = true)
        counter.advance(60_000, enabled = true)
        assertEquals(Update(5, true), counter.take(force = true))
    }
}
