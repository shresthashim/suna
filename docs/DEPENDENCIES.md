# Dependencies and artwork

The [version catalog](../gradle/libs.versions.toml) pins the build, direct libraries and test tools. The [release inventory](dependencies.csv) lists every Maven coordinate in the Android Gradle plugin's release SDK report, including platform selectors and version catalogs such as the Compose BOM. R8 can remove unused code, so the row count differs from the number of libraries with code in the packaged app.

## On the device

| Component | Purpose | License and source |
| --- | --- | --- |
| Activity, Lifecycle, Core, Compose and Material 3 | Android UI, lifecycle, gestures, semantics | [AndroidX · Apache 2.0](https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt) |
| Media3 ExoPlayer, Session, UI and UI Compose | Playback, focus, media controls, surfaces and captions | [Media3 · Apache 2.0](https://github.com/androidx/media/blob/release/LICENSE) |
| Room, SQLite, DataStore and ProfileInstaller | Library database, preferences and ART profiles | [AndroidX · Apache 2.0](https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt) |
| Kotlin, coroutines, serialization, atomic operations and Java annotations | Runtime, asynchronous work and library support | [Kotlin](https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt) and [coroutines](https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt) · Apache 2.0 |
| Guava, Okio, JSpecify and supporting artifacts | Transitive collections, streams and annotations | Apache 2.0 as declared by their Maven POMs |
| DataStore preferences external protobuf | Preference serialization | [Protocol Buffers · BSD 3-Clause](../app/src/main/res/raw/protobuf_license.txt) |
| Plus Jakarta Sans | Local Latin variable typeface | [Google Fonts](https://github.com/google/fonts/tree/main/ofl/plusjakartasans) · [SIL OFL 1.1](../app/src/main/res/raw/plus_jakarta_license.txt) |
| yt-dlp 2026.12.12 | Resolve a YouTube recording or online song query after a technical failure | [Pure Python wheel](https://pypi.org/project/yt-dlp/2026.12.12/) · [Unlicense](https://github.com/yt-dlp/yt-dlp/blob/2026.12.12/LICENSE) |
| Chaquopy 17.2.0 and Python 3.11.17 | Run the bundled resolver in a private Android process | [MIT](https://github.com/chaquo/chaquopy/blob/17.2.0/LICENSE.txt) and [Python licenses](https://docs.python.org/3.11/license.html) |

The app includes the [Apache 2.0 license](../app/src/main/res/raw/apache_license.txt), Protocol Buffers license, [resolver notices](../app/src/main/res/raw/resolver_licenses.txt) and font license under **Settings → About Suna → Open-source licenses**. Android supplies device codecs. The native libraries for graphics paths and the DataStore shared counter come from AndroidX.

### Updating the resolver

Gradle resolves the pinned wheel from a single Python package URL in [settings](../settings.gradle.kts). The [resolver build](../resolver/build.gradle.kts) verifies its SHA-256 before unpacking. It packages the Python sources for four ABIs. The Android app never downloads executable updates. The Python runtime and wheel are separate from the Maven inventory.

For an update, check the upstream release and license, then update the file URL, version and digest together. Update the [runtime check](../app/src/androidTest/java/com/suna/player/YouTubeResolverTest.kt), [package checks](../tools/verify_artifacts.py) and bundled notices. Check a release build on both 32-bit and 64-bit hardware when available. The automated audit checks [16 KB alignment](https://developer.android.com/guide/practices/page-sizes) on both 64-bit ABIs, including native extensions inside the Python archives. Two bridge libraries use 4 KB pages on 32-bit systems.

## Optional services

Suna uses YouTube Music for primary online discovery and [Audius](https://docs.audius.co/api/) for an alternate catalog and artist-enabled originals. [Media3 HLS](https://developer.android.com/media/media3/exoplayer/hls) handles segmented playback. Lyrics lookup uses [LRCLIB](https://lrclib.net/docs) on request. The [online guide](ONLINE.md) explains provider selection, data sharing and offline copies.

The [gallery](GALLERY.md#search-rediscover-and-replay) uses Suna’s synthetic test collection. The app embeds no LoopTone distribution, catalog media, browser or vocal separation model.

## Development only

The [website checks](WEBSITE.md#check-a-change) use [Playwright Core](https://github.com/microsoft/playwright/blob/main/LICENSE) under Apache 2.0. Its [lockfile](../tools/package-lock.json) stays outside both the Android project modules and the published site.

The Gradle wrapper, Android Gradle plugin, Kotlin Compose plugin and KSP build the app. Room's compiler runs at build time. The Android test APK includes Room's migration helper and the exported schemas. JUnit 4, AndroidX Test, Compose tests, UI Automator and AndroidX Benchmark run in development. [JUnit 4](https://github.com/junit-team/junit4/blob/main/LICENSE-junit.txt) uses the Eclipse Public License 1.0. The test apps and their dependencies stay outside the consumer APK.

[Fixture generation](../tools/make_fixtures.py) uses Python, NumPy and a local FFmpeg installation. No FFmpeg binary or test recording ships in the app. The [design notes](DESIGN_SYSTEM.md) describe the original SVG masters, launcher mark, artwork and generated illustration. Third-party dependency licenses apply to their respective components. The repository owner has not specified a separate reuse license for Suna's original source and brand.

## Reproduce the inventory

```sh
./gradlew :app:assembleRelease :app:bundleRelease
python3 tools/license_inventory.py
git diff -- docs/dependencies.csv
```

The script reads the local release report and Gradle's Maven POM cache. It resolves parent declarations for Guava and stops for unrecognized licenses or ambiguous metadata. Review the packaged notices and upstream changes before distribution. The inventory records declared metadata and cannot determine the legal status of a release.
