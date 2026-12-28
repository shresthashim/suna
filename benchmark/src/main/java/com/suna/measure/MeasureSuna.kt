package com.suna.measure

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MeasureSuna {
    @get:Rule val fixture = LibraryFixture()
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test fun coldStart() = launch(StartupMode.COLD, CompilationMode.Partial())
    @Test fun coldUncompiled() = launch(StartupMode.COLD, CompilationMode.None())
    @Test fun warmStart() = launch(StartupMode.WARM, CompilationMode.Partial())

    private fun launch(startup: StartupMode, compilation: CompilationMode) =
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics = listOf(StartupTimingMetric()),
            iterations = 5,
            startupMode = startup,
            compilationMode = compilation,
            setupBlock = {
                if (iteration == 0 || iteration == null) enterLibrary()
                pressHome()
            },
        ) {
            startActivityAndWait()
            requireNode(By.desc("Settings"))
            requireNode(By.textStartsWith(PREFIX))
        }

    @Test fun libraryFrames() = benchmark.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        setupBlock = { enterLibrary() },
    ) { scrollLibrary() }
}
