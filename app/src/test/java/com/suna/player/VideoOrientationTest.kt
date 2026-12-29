package com.suna.player

import android.content.pm.ActivityInfo
import com.suna.player.ui.videoOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoOrientationTest {
    @Test fun controlLockIsTemporaryForEveryPhoneOrientation() {
        val choices = listOf(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
        )
        for (choice in choices) {
            assertEquals(ActivityInfo.SCREEN_ORIENTATION_LOCKED, videoOrientation(37, 400, false, true, choice))
            assertEquals(choice, videoOrientation(37, 400, false, false, choice))
        }
    }

    @Test fun largeDisplaysUseSystemRotationStartingOnAndroid16() {
        val choice = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        assertEquals(choice, videoOrientation(35, 720, false, false, choice))
        assertEquals(choice, videoOrientation(36, 599, false, false, choice))
        assertNull(videoOrientation(36, 600, false, false, choice))
        assertNull(videoOrientation(37, 720, false, true, choice))
    }

    @Test fun multiWindowNeverTakesOverDisplayRotation() {
        val choice = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        assertNull(videoOrientation(26, 400, true, false, choice))
        assertNull(videoOrientation(36, 320, true, true, choice))
    }
}
