package com.suna.player

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.test.platform.app.InstrumentationRegistry

/** Only opt-in UI tests on a disposable emulator capture their own synthetic Compose content. */
internal fun SemanticsNodeInteraction.captureFixture(name: String) {
    if (InstrumentationRegistry.getArguments().getString("sunaFixtures") != "true") return
    val image = captureToImage().asAndroidBitmap()
    val app = InstrumentationRegistry.getInstrumentation().targetContext
    app.openFileOutput("$name.png", android.content.Context.MODE_PRIVATE).use {
        check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
    }
}
