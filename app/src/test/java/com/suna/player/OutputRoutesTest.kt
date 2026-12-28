package com.suna.player

import android.media.AudioDeviceInfo
import com.suna.player.playback.Endpoint
import com.suna.player.playback.OutputRoute
import com.suna.player.playback.selectRoute
import org.junit.Assert.*
import org.junit.Test

class OutputRoutesTest {
    private val speaker = Endpoint(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Phone")
    private val wired = Endpoint(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "")
    private val bluetooth = Endpoint(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "Studio")

    @Test fun playingRouteWinsOverAPreviouslySelectedOutput() {
        val active = selectRoute(listOf(speaker), listOf(bluetooth))
        assertTrue(active.fromTrack)
        assertFalse(active.headphones)
        assertEquals("Device", active.label)
        assertEquals(OutputRoute("Studio", true, true), selectRoute(listOf(bluetooth), listOf(speaker)))
    }

    @Test fun missingRouteAndSharedOutputKeepRegularGain() {
        assertEquals(OutputRoute(), selectRoute(emptyList(), emptyList()))
        val mixed = selectRoute(listOf(wired, speaker), listOf(bluetooth))
        assertFalse(mixed.headphones)
        assertEquals("Multiple outputs", mixed.label)
        assertTrue(selectRoute(listOf(wired, bluetooth), emptyList()).headphones)
        val usb = Endpoint(AudioDeviceInfo.TYPE_USB_DEVICE, "USB")
        assertFalse(selectRoute(listOf(usb), emptyList()).headphones)
    }

    @Test fun systemPredictionIsOnlyAnIdleFallback() {
        val fallback = selectRoute(emptyList(), listOf(wired))
        assertEquals(OutputRoute("Headphones", true, false), fallback)
    }
}
