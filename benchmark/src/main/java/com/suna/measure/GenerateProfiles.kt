package com.suna.measure

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class GenerateProfiles {
    @get:Rule val fixture = LibraryFixture()
    @get:Rule val profile = BaselineProfileRule()

    @Test fun launch() = profile.collect(
        packageName = TARGET,
        maxIterations = 30,
        includeInStartupProfile = true,
        filterPredicate = { "Lcom/suna/player/" in it },
    ) {
        pressHome()
        startActivityAndWait()
        finishWelcome()
        requireNode(By.desc("Settings"))
    }

    @Test fun listen() = profile.collect(
        packageName = TARGET,
        // Playback and search previously reached the default 15-iteration ceiling.
        maxIterations = 40,
        filterPredicate = { "Lcom/suna/player/" in it },
    ) {
        pressHome()
        enterLibrary()
        requireNode(By.clickable(true).hasDescendant(By.textStartsWith(PREFIX))).click()
        requireNode(By.desc("Minimize player"))
        device.waitForIdle(1_500)
        requireNode(By.desc("Pause")).click()
        requireNode(By.desc("Play"))
        requireNode(By.desc("Queue")).click()
        requireNode(By.desc("Back"))
        device.pressBack()
        requireNode(By.desc("Minimize player"))
        device.pressBack()
        requireNode(By.desc("Refresh"))
        scrollLibrary()
        requireNode(By.text("Search")).click()
        requireNode(By.clazz("android.widget.EditText")).text = PREFIX.trim()
        requireNode(By.textStartsWith(PREFIX))
    }
}
