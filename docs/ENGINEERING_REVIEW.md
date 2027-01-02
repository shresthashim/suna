# Engineering review · 2 January 2027

This review followed a song from search to storage, playback, a service restart and an app update. The priority was to protect the listener’s files and place in the queue, then remove duplicate work and make regressions easier to catch.

## Findings and decisions

| What could happen | Change | How to check it |
| --- | --- | --- |
| A replacement playback service could restore an old queue with a new position. Removing an inaccessible item could also shift the selected index. | [One app-scoped writer](https://github.com/shresthashim/suna/pull/61) serializes checkpoints. Read the queue and position in one Room transaction. Retry a failed final write once and let a newer seek or clear win. | [Android 8](https://github.com/shresthashim/suna/actions/runs/53091553868) and [Android 14](https://github.com/shresthashim/suna/actions/runs/53091551093) passed 55 tests each, including restore after losing access. |
| A multi-batch playlist operation could commit half a removal. Two similar recordings could compete for one backup entry. | [Commit all batches together](https://github.com/shresthashim/suna/pull/62), reject malformed backup text and require a unique match in both directions. | The devices exercised a 1,202-item removal and rollback after a later failure. See [API 26](https://github.com/shresthashim/suna/actions/runs/53092620090) and [API 34](https://github.com/shresthashim/suna/actions/runs/53092617221). |
| Returning from Albums to Songs repeated a search and lost loaded pages. | [Cache exact queries](https://github.com/shresthashim/suna/pull/63) by provider, category and text, join pending work and expire results five minutes after the first response. Keep the cache in memory. | [The Compose test](https://github.com/shresthashim/suna/actions/runs/53093789998) counted two requests for three tab visits, then a third for Refresh. |
| A downloaded recording could be hard to find after saving. Its extension alone could not establish sound quality. | [Offer a Music folder destination](https://github.com/shresthashim/suna/pull/64), publish finished files through MediaStore and inspect the saved bytes. Keep the picker for other folders and older Android versions. | [Device tests](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) compare a silent WAV byte for byte, check interrupted writes and use the same player with online music disabled. |
| Long song menus filled the screen. Position updates could recompose a row while a listener dragged the sheet. | [Bound the sheet](https://github.com/shresthashim/suna/pull/70), scroll the actions independently and observe which song is current. | [Scroll to the last item, then dismiss](../app/src/androidTest/java/com/suna/player/TrackMenuTest.kt) from the handle and the actions. |
| Choosing a YouTube song for download led to a different catalog. A network retry after a partial transfer could also duplicate a file. | [Keep the recording ID and selected format](https://github.com/shresthashim/suna/pull/71). Permit a retry only before opening the output. | [Compare the encoded packets](../app/src/androidTest/java/com/suna/player/WebmAudioTest.kt), interrupt the writer and [play the saved file offline](../app/src/androidTest/java/com/suna/player/DownloadTest.kt). |
| A single connection could take several seconds per 100 KB. Combining parts from different files could damage a recording. | [Read two ranges](https://github.com/shresthashim/suna/pull/74) with matching validators and keep the destination closed until both pass. Use one ordinary request when needed. | [Paired timings and byte comparisons](TEST_REPORT.md#download-speed-and-audio-quality) and [Android fallback checks](TEST_REPORT.md#parallel-downloads-on-android). |
| A server could list both formats, decline the file, then leave the listener with a misleading availability message. | [Use a single request by default](https://github.com/shresthashim/suna/pull/77) and keep parallel transfer optional. Ask before trying AAC from the same recording. | [Failure classification](../app/src/test/java/com/suna/player/DownloadFailureTest.kt) and [Android recovery checks](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) cover declined files, sign-in, confirmation and offline playback. |
| A language mix could repeat requests, crowd out a smaller catalog or share listening history. | Fetch [fixed phrases](../app/src/main/java/com/suna/player/online/LanguageMix.kt) separately. Rank on the device and alternate languages. Keep device music on Home. | [Mix tests](../app/src/test/java/com/suna/player/LanguageMixTest.kt) check duplicate songs, partial failure, retry, cached tabs and cancellation on opt-out. |
| Adding related music could displace a requested song, change the restored queue or restart playback after sleep. | The [queue owner](../app/src/main/java/com/suna/player/playback/AutoplayQueue.kt) stages one suggestion in the current session. The player handles transitions. Unplayed suggestions stay out of the checkpoint. | [Android tests](../app/src/androidTest/java/com/suna/player/AutoplayTest.kt) exercise sleep, looping, shuffle, user edits, duplicate songs and a long session. [Streaming tests](../app/src/androidTest/java/com/suna/player/StreamingAutoplayTest.kt) exercise HLS transitions and opt-out. |
| A retry could count abandoned bytes twice or promise a finish time for an unknown file size. | [Reset the meter](../app/src/main/java/com/suna/player/downloads/DownloadMeter.kt) before a full restart. Smooth measured speed and estimate only when the total is known. | [Meter checks](../app/src/test/java/com/suna/player/DownloadMeterTest.kt) and [UI tests](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) cover new dialogs, fallback, cancellation and the speed display. |
| A green Android build could conceal an untested audio transition or a changed wrapper executable. | Measure the JVM core in isolation, check the wrapper before executing it and test a signed APK update on an empty emulator. | See [contributor checks](../CONTRIBUTING.md#start-with-a-small-check) and [release checks](RELEASE.md). |

## Suna 1.4.0

- The old dialog tied a save to a screen model. The [transfer queue](../app/src/main/java/com/suna/player/downloads/DownloadQueue.kt) and [private service](../app/src/main/java/com/suna/player/downloads/DownloadService.kt) keep one writer per recording and release the UI. A cancellation check at publication prevents a late pause from queuing the file a second time.
- One search shelf can contain more than 24 rows. [The parser](../app/src/main/java/com/suna/player/online/MusicPage.kt) keeps the rest before following the cursor. [Discover](../app/src/main/java/com/suna/player/ui/DiscoverFeed.kt) limits retained history per language so a long session has a memory bound.
- Cover responses differ in cache eligibility. [Artwork storage](../app/src/main/java/com/suna/player/design/CoverDisk.kt) checks explicit freshness, age, expiry, byte and count limits, and the online setting. A private, expired or truncated entry cannot supply a cover on disk.
- [Player tests](../app/src/androidTest/java/com/suna/player/AutoplayTest.kt) exercise precise seeking, lyric highlighting and both swipe surfaces. [Screen-off testing](../app/src/androidTest/java/com/suna/player/ScreenOffTest.kt) checks that the session survives a stopped activity and disables visual work.

## Coverage of the Kotlin core

Measured with JDK 21 and JaCoCo 0.8.16 on the same production sources. The core contains the audio processing, transition, search, lyrics and listening-time rules. No classes were excluded.

| Measurement | Before | After |
| --- | ---: | ---: |
| Tests | 19 | 27 |
| Lines | 303/313 (96.8%) | 313/313 (100%) |
| Branches | 294/395 (74.4%) | 356/395 (90.1%) |

The new tests check mono normalization, gain limits, split decoder buffers, truncated handoffs, high sample rates, short tracks, word edits and download sizes. Run `./gradlew :core:check` to reproduce the report. Thresholds allow a small margin for new code and compiler changes. Review changes to behavior even if the percentages stay above the minimum.

## Boundaries

- The cache applies to submitted searches. A chart, an artist page and a playback URL have different lifetimes. Clearing the search and disabling online music cancel pending requests.
- A queued write can survive a service restart in the same process. If local storage keeps failing and Android kills the process, the last confirmed checkpoint is the durable one.
- The transfer uses the selected provider’s file. A file header describes its encoded format. It cannot establish the recording’s mastering history or the listener’s output resolution.
- JVM coverage excludes the Android app. [Device results](TEST_REPORT.md) and [physical-device checks](RELEASE.md) address different risks.

## References

The implementation follows [Android’s guidance on coroutine lifetimes](https://developer.android.com/kotlin/coroutines/coroutines-best-practices), [Room transactions](https://developer.android.com/reference/kotlin/androidx/room/Transaction), [shared media storage](https://developer.android.com/training/data-storage/shared/media) and [user-selected documents](https://developer.android.com/training/data-storage/shared/documents-files). The build uses [Gradle’s coverage tasks](https://docs.gradle.org/current/userguide/jacoco_plugin.html) and [published wrapper checksums](https://gradle.org/release-checksums/).
