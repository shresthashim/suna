# Release checklist

**The name and tagline are provisional. Keep store publication on hold pending clearance.** This public-source screening began on 28–29 December 2026. On 2 January 2027 both the [UK music app listing](https://apps.apple.com/gb/app/suna-make-your-own-song/id6825392087) and the [Google Play use](https://play.google.com/store/apps/details?id=com.unaryx.suna) were still visible. Check [WIPO](https://www.wipo.int/en/web/global-brand-database/) and the relevant national registers before making a clearance decision.

## Name and tagline

- Apple lists [SUNA – Make Your Own Song](https://apps.apple.com/gb/app/suna-make-your-own-song/id6825392087). A separate US listing for Suna – AI Song & Music Maker (ID 6538722837) was visible on 31 December but returned HTTP 404 on 1 January. Both uses remain relevant to a name review.
- [Suna on Google Play](https://play.google.com/store/apps/details?id=com.unaryx.suna) is another use in a different category.
- [Alibaba's Chinese trademark listing 58896199A](https://tm.aliyun.com/detail/a517_58896199A_9) reports SUNA for class 9 goods including downloadable mobile application software. Confirm current status and scope with the official register before considering that market.
- The US [JUST LISTEN listing](https://trademarks.justia.com/863/67/just-86367123.html) covers audio goods, including software for adjusting sound and selecting music on mobile devices for speaker systems. [TrademarkElite’s event history](https://www.trademarkelite.com/trademark/trademark-detail/86367123/JUST-LISTEN) reports a first renewal on 20 September 2025. Verify serial 86367123, registration 4965336, directly in [USPTO TSDR](https://tsdr.uspto.gov/#caseNumber=86367123&caseSearchType=US_APPLICATION&caseType=DEFAULT&searchType=statusSearch) before relying on status or scope. A related word or category alone does not settle [likelihood of confusion](https://www.uspto.gov/trademarks/search/likelihood-confusion).
- [UK application UK00004451600](https://www.trademarkelite.com/uk/trademark/trademark-detail/UK00004451600/Suna) lists Suna for restaurant information and application software. The listing reports a withdrawal. Treat this as search history only. Check the [UK register](https://trademarks.ipo.gov.uk/ipo-tmcase/page/Results/1/UK00004451600) if considering that territory.
- Searches included Suna, Suna Player, सुन, com.suna.player and Just listen. Indexed search did not establish availability in Nepal or of the application ID. Repeat in [Nepal's Department of Industry](https://www.doind.gov.np/), [WIPO](https://www.wipo.int/en/web/global-brand-database) and each intended territory. Include phonetic variants, transliterations, the logo and related software, sound and entertainment goods. Obtain qualified local advice or rebrand before release.

On 2 January 2027, a repeat check of the [UK App Store music listing](https://apps.apple.com/gb/app/suna-make-your-own-song/id6825392087) still showed another music product using SUNA. For Australia, use the [IP Australia register](https://search.ipaustralia.gov.au/trademarks) to search similar names as well as exact matches. This review establishes an existing naming conflict, without determining trademark rights.

### What to verify before production

Record each intended territory, the relevant goods and services, active applications and registrations, the review date and the decision for each asset. In particular, review the **Suna** name for music software separately from **Just listen.** for the equalizer, playback and speaker controls. The official US and UK case pages did not return substantive status records during this check. Confirm standing directly with the offices and get a market-specific assessment. Check the application ID separately in the maintainer's own Play Console.

## Nepal bulletin screening

On 29 December 2026, searched extractable text from 17 [Department of Industry bulletins](https://doind.gov.np/industrial-property-bulletin), covering 3,174 PDF pages. The sample spans volume 19, [issue 1](https://doind.gov.np/industrial-property-bulletin/54885ddc-79e9-42e6-b1b5-537603e4a287) through [8](https://doind.gov.np/industrial-property-bulletin/3455d262-0817-4eb1-b328-62eb9fa51652), and volume 20, [issue 1](https://doind.gov.np/industrial-property-bulletin/e699016b-1c8b-43b4-afb3-74f5324b708c) through [9](https://doind.gov.np/industrial-property-bulletin/32129f9f-2354-4000-aa63-e567576679f8).

The search used layout-preserving PDF text extraction, Unicode normalization and case-insensitive whole words. No exact SUNA, Suna Player, Just listen or सुना match appeared. All twelve standalone सुन matches occurred in descriptions of jewellery goods or services. See volume 20, [issue 7, pages 88–89](https://doind.gov.np/uploads/buletins/Buletins-20260916173753330.pdf#page=88) for examples.

These are published notices from a limited period. Image-only marks, alternate spellings, extraction errors, earlier records and subsequent changes can escape a text search. Check the register with a local professional before making a decision. The existing music app warrants a separate market review.

## GitHub APK

[Latest release](https://github.com/shresthashim/suna/releases/latest) · [Download APK](https://github.com/shresthashim/suna/releases/latest/download/suna.apk) · [SHA-256](https://github.com/shresthashim/suna/releases/latest/download/SHA256SUMS) · [Test results](TEST_REPORT.md#suna-140-on-github)

**Suna 1.4.0** uses package `com.suna.player`, version code **10**, minimum Android 8.0 and target API 37. A GitHub release contains one installable, optimized `suna.apk` and a `SHA256SUMS` file. The app bundle, unsigned builds, test builds, mapping files and signing material stay out of release assets.

This version adds a private foreground service for queued file transfers. Suna uses network state for Wi-Fi only. Android 13 and later may ask for permission when you request download notifications. You can still save files with notifications off. [How the queue works](ONLINE.md#manage-downloads)

[**Settings → About Suna**](screenshots/about.png) shows your installed version. Tap **Latest release on GitHub** to open the release page in an external app. Android handles APK installation. Suna never downloads updates in the background.

### Updating from 1.3.0 or an earlier stable version

Leave Suna installed and open the current APK. Android should offer **Update**. This keeps the app’s playlists, preferences and media access. You can also save a local backup before updating. [Signed update checks](TEST_REPORT.md#signed-updates-from-130) cover five Android versions.

### Updating from a GitHub preview

Keep the existing installation. Back up important local playlists and edits in **Settings → Privacy & backup**. Open the new APK with Android’s installer and choose **Update**. A local backup omits online songs and app settings, so keeping the app installed is important. A differently signed local build cannot update in place through this lineage. Stop if Android offers only to uninstall an existing copy.

The 0.1.0 and 0.2.0 previews used the same development certificate. Version 1.0.0 introduced the dedicated GitHub signing key. Versions 1.1.0, 1.2.0, 1.2.1, 1.2.2, 1.3.0 and 1.4.0 keep that key and the same update history. [Android’s signing lineage](https://source.android.com/docs/security/features/apksigning/v3-1) lets Android 9 and newer accept the new signer as a successor. Android 8.0 and 8.1 understand the original v2 signature. Upgrades from 0.1.0 add Internet permission. Suna starts with [online music](ONLINE.md) off unless you already turned it on.

| Android version | Signing certificate SHA-256 |
| --- | --- |
| 9 and later, APK v3 | `0972f6708c22c20996f7ec55d881639b34a82ff0f2f6731c2f6ff348be528963` |
| 8.0 and 8.1, APK v2 | `efe479887e6d78720352d4563184fed9a4676dab50f5d9f2428c12908c6b99d2` |

### Verify a GitHub download

1. Download `suna.apk` and `SHA256SUMS` from the same release. Run `sha256sum -c SHA256SUMS` in that folder. The APK hash and the certificate fingerprints above serve different purposes.
2. Check out the source for that tag. With Android command-line tools available, use the following check for 1.4.0. It checks the non-debuggable manifest, native alignment, source revision, certificate rotation and upgrade capabilities at the same time.

```sh
python3 tools/verify_github.py /path/to/suna.apk \
  --version 1.4.0 --code 10 --revision "$(git rev-parse 'v1.4.0^{commit}')" \
  --checksums /path/to/SHA256SUMS
```

3. Open the public README while signed out. Check the button, text links, QR code and redirects. Compare both the latest and version-specific downloads with the release digest. Check that historical release pages point to the current download and retain their original files. See [mobile download results](TEST_REPORT.md#mobile-downloads-for-suna-130).
4. Before announcing an update, install over the previous published APK and check player state, favorites, playlists and widget bindings on both sides of the certificate change.

## Production gates

- [ ] Confirm name, tagline, artwork and package availability for each target market.
- [ ] Check the [online feature disclosures](ONLINE.md), provider terms, creator download permissions and lyric attribution for each intended market. Verify that a fresh install, restored paused queue and device-only playback do not contact a provider. Record the current services in any distribution listing.
- [ ] Review [Google Play permissions](https://support.google.com/googleplay/android-developer/answer/14115180) and [target API](https://developer.android.com/google/play/requirements/target-sdk) at submission. Justify ongoing video access as a core library function and declare the playback foreground service.
- [ ] Check data safety answers against the merged release manifest and all dependencies.
- [ ] Test signed builds on real hardware, including audio focus changes, Bluetooth, removable storage and an ARM phone with 16 KB kernel pages.
- [ ] Validate update and restore on physical devices with the distribution channel’s chosen signing key. The GitHub signing check is separate.

## On-device checks

Use a test phone and non-personal media. Record the Android version, phone model, Suna version and output route for each result. The app contains no reporting service.

1. Install the APK from the GitHub release using the system file manager. Check **Settings → About Suna**, then grant one folder containing songs and a video. Confirm that only shared media appears.
2. Play a video with audio. Tap **Listen**, lock the screen, wait for the position to advance and try pause and resume from the lock screen. Unlock and return to **Watch**. Check that one notification controls the same session.
3. Test an Android 11 device with a Bluetooth headset. Skip several tracks, clear and refill the queue, and try pause, resume and next from the headset. Verify the current title changes and that disconnecting the headset pauses playback.
4. Create a mixed playlist and a bookmark. Save a local backup outside app storage. For an update check, use an earlier GitHub APK from the supported signing lineage. Confirm that the playlist, bookmark and folder access survive the update.
5. Pin all six designs from **Settings → Home screen widgets** or the launcher. Check an existing Minimal pin after updating. Resize Artwork, toggle a favorite and play a saved playlist from Quick mix. Compare local LRC timing with the screen unlocked, then enable Battery Saver.
6. With online music off, check playback in airplane mode with the speaker. Reopen the app while paused and confirm that the session stays paused. Reconnect, enable online music and play a public stream. Pause from the lock screen and resume. Disable online music during playback and confirm saved playlist entries remain.
7. Import an M3U8 or CSV file and resolve a same-name recording. Verify day replay starts off. Enable it, play two tracks and inspect today’s calendar. Clear history and verify that daily details disappear.
8. In online search, load a second page. Switch from Songs to Albums and back within five minutes. Check the position and previously loaded songs, then pull fresh results with **Refresh**.
9. In **YouTube Music**, tap a song’s download arrow. Check the format and size. Cancel once, then open **⋯ → Download audio**. Save Opus and M4A when both are offered. Check that cancelling leaves no partial song. Time a complete save, record its format and size, and check the title and artist offline. Try AAC if offered. If a direct file is declined, check that a second save needs confirmation and the new file has the chosen extension.
10. Open **Audius → Downloads** and save an available original. On Android 10 and later, check that **Save to Music** creates a file in **Music/Suna** for each service. Try **Choose location** on any supported version and open the chosen folder in Files. Disable online music and play the local recordings in airplane mode.
11. Open a long song menu on a phone with large text. Scroll to the last action, drag down on the handle and check that the menu closes without triggering an action. Reopen the menu, return to the top of the list and swipe down there too.
12. Open **Home → Recommended songs** offline. Hide the section, restore it and check that a hidden recording stays out. In **Discover**, switch from Nepali to English, add a third language and relaunch. Check all three tabs with large text and save the mix as a playlist.
13. Turn on **Infinite autoplay** in **Queue**. Test a short local queue and an online queue with the screen locked. Try **Play next**, then remove a suggestion. Confirm repeat, A–B loop and end-of-track sleep take priority. Turn autoplay off while playing and check that the current song continues.
14. Check that **Fast Download** starts off on a fresh install. Change it, close the app, then open another eligible recording. Repeat with the switch off. On a slower connection compare the speed display with elapsed time, check remaining time for a known file size and confirm an interrupted transfer leaves the destination clean.
15. Open **Online → Downloads**. Queue a mix, pause one pending song, leave the app and check progress. Verify **Download on Wi-Fi only**, optional notifications, restart, cancellation and clearing history. Confirm that a failed save lets the next song start. Interrupt a save, reopen Downloads and check that only Music saves can return paused.
16. Check **Made for You** with history on and off. Try device music in airplane mode. With connectivity, select a mood in **Discover**, scroll beyond 24 results and try a single language. Confirm there are no repeated rows.
17. Play a file with a cover and timed lyrics. Swipe sideways and down on the artwork. Expand the mini-player by swiping up. Try the waveform at normal and fine speed, tap a lyric and scroll ahead. Repeat with artwork colors, gestures and motion off.

If a step fails, use the [public report form](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml) with a short description. Leave personal files, raw logs, identifiers and private paths out of reports.

## Build and inspect locally

Use the SDK and JDK from [the setup guide](../README.md#build-and-install). Add the Android command-line tools, platform tools and Build Tools 36.0.0 directories to `PATH`, plus Python 3 and GNU readelf. Use [Command-line Tools 20.0](PERFORMANCE.md#reproduce-a-profile) for `profgen print`. Obtain [Google bundletool 1.18.3](https://github.com/google/bundletool/releases/tag/1.18.3), verify its published digest and set `BUNDLETOOL` to the path of its all-in-one JAR.

```sh
./gradlew verifyDebug
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleProfile
python3 tools/import_profiles.py --check --apk app/build/outputs/apk/profile/app-profile.apk
./gradlew verifyRelease
python3 tools/verify_artifacts.py --skip-preview --bundletool "$BUNDLETOOL"
python3 tools/license_inventory.py
```

Run connected tests on a dedicated Android device with no prior Suna install. The connected task installs and uninstalls the application. On Android 8 an existing install produced an empty report. The Gradle check rejects missing or empty reports. Verify the number of completed tests, errors and skips for each device. The independent [benchmark module](PERFORMANCE.md) uses a separate application ID. Never distribute a profile, benchmark or test APK.

The verifier compares package, version, SDK range, permissions, picture-in-picture settings and private playback components across the debug APK and both unsigned release outputs. It checks the launcher, debug certificate and installer flags. It matches the Apache, font and Protobuf license text against the source even when Android renames resources. It also checks for embedded test media, duplicate ZIP entries, missing ABIs and native library alignment. Release checks cover profiles, startup DEX layout and bundletool validation. The [Android 16 KB page guide](https://developer.android.com/guide/practices/page-sizes) also calls for runtime testing on a compatible system.

### Running one build at a time on Ubuntu

A temporary systemd scope kept the build and its child processes under one memory limit. This example uses a user session with delegated cgroup v2 memory and CPU controls and a populated Gradle cache.

```sh
systemd-run --user --scope --property=MemoryMax=3G --property=MemorySwapMax=0 \
  --property=CPUQuota=140% --property=CPUWeight=20 -- \
  env JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=2" \
  ./gradlew --offline --no-daemon --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1800m -Dfile.encoding=UTF-8 -XX:+UseSerialGC -XX:ActiveProcessorCount=2" \
  :app:assembleRelease
```

Check available memory and disk space first. Keep system images on disk. Close the emulator before building and wait for the build to finish before starting a device test. For a separate run with prebuilt APKs, see the [AndroidJUnitRunner instructions](COMPATIBILITY.md#run-the-apks-directly).

## Signing and staged testing

The release build type intentionally has no signing configuration. Archive the mapping from `app/build/outputs/mapping/release` privately with the matching version and checksums. Never check in signing keys, passwords or local signing files.

For GitHub, retain the original signing key for APK v2 and use the dedicated successor for v3. Use [apksigner](https://developer.android.com/tools/apksigner) with the established proof of rotation, legacy signer first, `--rotation-min-sdk-version 28`, and the original signer’s installed-data and permission capabilities. Android checks ownership of the signature-protected receiver permission that AndroidX adds to the manifest during an update. Keep the legacy signer’s shared UID, rollback and authentication capabilities disabled. Keep an encrypted backup of both keystores, their access credentials and the lineage outside the source tree. Never substitute a developer’s newly generated debug keystore. Check the resulting APK with the [GitHub verifier](#verify-a-github-download).

Any future store upload requires separate authorization and the checks above. Follow [Android app signing](https://developer.android.com/studio/publish/app-signing) and [bundletool](https://developer.android.com/tools/bundletool) for the target distribution channel.
