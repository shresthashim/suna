package com.suna.player

import androidx.compose.ui.graphics.*
import com.suna.player.design.*
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    @Test fun paletteAndCoverContrasts() {
        val misses = mutableListOf<String>()
        val results = mutableMapOf<String, Float>()
        fun check(label: String, text: Color, surface: Color, target: Float = 4.5f) {
            val top = text.compositeOver(surface).luminance() + .05f
            val base = surface.luminance() + .05f
            val ratio = maxOf(top, base) / minOf(top, base)
            results[label] = minOf(results[label] ?: Float.MAX_VALUE, ratio)
            if (ratio < target) misses += "$label $ratio"
        }
        val covers = buildList {
            for (r in 0..5) for (g in 0..5) for (b in 0..5) add(Color(r / 5f, g / 5f, b / 5f))
        }
        for (accent in accents.values) for (mode in listOf("Dark", "Light", "AMOLED")) {
            val dark = mode != "Light"
            val c = sunaPalette(dark, mode == "AMOLED", accent)
            check("accent button", c.onPrimary, c.primary)
            for (surface in listOf(c.background, c.surfaceContainer, c.surfaceContainerHigh,
                c.primaryContainer.compositeOver(c.background))) {
                check("$mode title", c.onSurface, surface)
                check("$mode metadata", c.onSurfaceVariant, surface)
                check("$mode accent", c.primary, surface)
            }
            for (cover in covers) {
                val top = MediaColors.playerTop(c.background, cover, dark)
                val dynamic = MediaColors.playerAccent(cover, c.surfaceContainerHigh, c.onPrimary, dark)
                check("$mode dynamic button", c.onPrimary, dynamic)
                check("$mode dynamic accent", dynamic, c.background)
                check("$mode timed lyrics", dynamic, c.surfaceContainer)
                check("$mode elevated accent", dynamic, c.surfaceContainerHigh)
                val mini = MediaColors.miniBackground(c.surfaceContainer, cover)
                check("$mode mini progress", dynamic, mini, 3f)
                check("$mode album", MediaColors.albumLabel(c.onSurface), top)
                check("$mode mini", MediaColors.miniLabel(c.onSurface), mini)
                val feature = MediaColors.featureTint(cover).compositeOver(MediaColors.featureBase)
                check("feature", MediaColors.featureCredit, feature)
            }
        }
        check("video", Paper, MediaColors.videoText.compositeOver(Color.White))
        check("video icons", Paper, MediaColors.videoControls.compositeOver(Color.White), 3f)
        println("Minimum ratios $results")
        assertTrue(misses.distinct().joinToString(), misses.isEmpty())
    }
}
