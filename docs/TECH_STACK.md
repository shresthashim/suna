# Toolchain

The Android app has one package and one Media3 playback session. The [version catalog](../gradle/libs.versions.toml) pins the libraries. The [release verifier](../tools/verify_github.py) checks the standalone GitHub APK against its manifest, tagged source and signing history using Android SDK command-line tools.

Use JDK 21, Android SDK Platform 37.1, Build Tools 36.0.0 and the checksum-pinned Gradle wrapper. The app targets API 37 and runs from API 26. All four [modules](ARCHITECTURE.md#where-to-make-a-change) target JVM 17 bytecode.

The [wrapper check](../tools/verify_wrapper.py) runs before Gradle in both GitHub workflows. JaCoCo 0.8.16 measures JVM core tests only. See the [engineering review](ENGINEERING_REVIEW.md#coverage-of-the-kotlin-core) for measurements and the [contributor guide](../CONTRIBUTING.md) for local commands.

The [Kotlin core](../core/build.gradle.kts) shares the Kotlin compiler version with the app. It uses the standard library at runtime and JUnit in tests. Run `./gradlew :core:test` to work on media rules and audio processing without launching an emulator.

AGP's Kotlin support uses a matched Kotlin compiler and Compose plugin. KSP generates Room code and exports JSON schemas into source control. AndroidX Compose Material 3, Activity, Lifecycle and Media3 supply Android UI, state and playback. Coroutines, DataStore and Room cover asynchronous work, preferences and transactions. Online features use Android’s `HttpsURLConnection` for explicit catalog, cover, lyric, download and HLS requests. Media3’s `DefaultHttpDataSource` plays Audius audio. Media3’s Matroska extractor reads WebM for the Opus writer. The HLS module reads short-lived playlists and segments in memory for YouTube Music. [Source resolution](../app/src/main/java/com/suna/player/playback/SunaSources.kt) gates streams on the online preference. The default local path requires no connection. Use AndroidX Test and JUnit for connected and JVM suites.

The [`:resolver` library](../resolver/build.gradle.kts) packages a pinned yt-dlp wheel with Chaquopy 17.2.0 and Python 3.11.17. The Gradle build checks the wheel hash and needs no host Python interpreter for packaging. The private Android service starts on demand for online recovery. Kotlin owns downloads and the only Media3 session. See the [dependency notes](DEPENDENCIES.md#updating-the-resolver) for updates.

The `:benchmark` module uses AndroidX Benchmark and UI Automator. Its target app has a distinct `com.suna.player.benchmark` ID. Only the benchmark and profile variants permit shell profiling. Neither uses the release signing identity. The `profile` build keeps original class names for collection. The `benchmark` build uses R8 and resource shrinking like the release build.
