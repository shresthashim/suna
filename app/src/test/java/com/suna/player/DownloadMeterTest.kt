package com.suna.player

import com.suna.player.downloads.DownloadMeter
import com.suna.player.downloads.DownloadReading
import org.junit.Assert.*
import org.junit.Test

class DownloadMeterTest {
    @Test fun excludesConnectionTimeRoundsUpAndHidesTheEstimateOnCompletion() {
        val meter = DownloadMeter(5_100_001)
        assertEquals(DownloadReading(100_000), meter.read(100_000, 12_000))
        assertEquals(DownloadReading(200_000), meter.read(200_000, 12_100))
        val next = meter.read(1_100_000, 13_000)
        assertEquals("1.0 MB/s", next.rateLabel)
        assertEquals("5 s left", next.timeLabel)
        assertNull(meter.read(5_100_001, 16_000).timeLabel)
    }

    @Test fun smoothsBurstsButDropsTheOldSpeedAfterAStall() {
        val meter = DownloadMeter(-1)
        meter.read(1, 0)
        meter.read(10_001, 1000)
        val reading = meter.read(50_001, 2000)
        assertEquals("20.0 KB/s", reading.rateLabel)
        assertNull(reading.secondsLeft)
        assertEquals("500 B/s", meter.read(55_001, 12_000).rateLabel)
    }

    @Test fun aFreshFullRequestCannotInheritProgressFromTheTwoParts() {
        val meter = DownloadMeter(4_000_000)
        meter.read(10_000, 0)
        assertEquals(1_000_000L, meter.read(510_000, 500).bytesPerSecond)
        assertEquals(DownloadReading(), meter.read(0, 800))
        assertNull(meter.read(40_000, 9600).timeLabel)
        assertEquals("1 min 5 s left", meter.read(100_000, 10_600).timeLabel)
        assertEquals("2 h 3 min left", DownloadReading(secondsLeft = 7395).timeLabel)
    }
}
