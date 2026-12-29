package com.suna.measure

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

internal fun MacrobenchmarkScope.requireNode(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), 10_000)) { "Suna did not display $selector" }

internal fun MacrobenchmarkScope.finishWelcome() {
    val start = requireNode(By.text(java.util.regex.Pattern.compile("Skip for now|Go to Home|Library")))
    if (start.text != "Library") start.click()
}

internal fun MacrobenchmarkScope.enterLibrary() {
    startActivityAndWait()
    check(device.wait(Until.hasObject(By.pkg(TARGET)), 10_000))
    finishWelcome()
    requireNode(By.text("Library")).click()
    requireNode(By.desc("Refresh"))
    requireNode(By.textStartsWith(PREFIX))
    device.waitForIdle(1_500)
}

internal fun MacrobenchmarkScope.scrollLibrary() {
    val x = device.displayWidth / 2
    val y = device.displayHeight
    check(device.swipe(x, y * 77 / 100, x, y * 26 / 100, 30))
    device.waitForIdle(1_500)
    check(device.swipe(x, y * 29 / 100, x, y * 76 / 100, 30))
    device.waitForIdle(1_500)
}
