package com.suna.player

import com.suna.player.ui.listeningTime
import org.junit.Assert.*
import org.junit.Test

class ListeningTimeTest {
    @Test fun accessibleDurationsSpeakOnlyRelevantUnits() {
        assertEquals("0 seconds", listeningTime(0))
        assertEquals("1 hour 1 minute 2 seconds", listeningTime(3662))
        assertEquals("15 minutes", listeningTime(900))
    }
}
