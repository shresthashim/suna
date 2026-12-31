# Release checklist

**The name and tagline are provisional. Keep production distribution on hold pending clearance.** The following is a public-source screening performed on 28–29 December 2026. A 31 December recheck still found both music app listings, the Google Play use and the US tagline record. It cannot establish trademark rights, approval by a store, or absence of similar marks.

## Name and tagline

- Apple lists two separate uses in music software. [Suna – AI Song & Music Maker](https://apps.apple.com/us/app/suna-ai-song-music-maker/id6538722837) lists Gulnur Demir as developer. [SUNA – Make Your Own Song](https://apps.apple.com/gb/app/suna-make-your-own-song/id6825392087) lists Fazlı Samed Koc. Both names could complicate searches for a music player. A listing establishes an existing use and leaves trademark standing unresolved.
- [Suna on Google Play](https://play.google.com/store/apps/details?id=com.unaryx.suna) is another use in a different category.
- [Alibaba's Chinese trademark listing 58896199A](https://tm.aliyun.com/detail/a517_58896199A_9) reports SUNA for class 9 goods including downloadable mobile application software. Confirm current status and scope with the official register before considering that market.
- The US [JUST LISTEN listing](https://trademarks.justia.com/863/67/just-86367123.html) covers audio goods, including software for adjusting sound and selecting music on mobile devices for speaker systems. [TrademarkElite’s event history](https://www.trademarkelite.com/trademark/trademark-detail/86367123/JUST-LISTEN) reports a first renewal on 20 September 2025. Verify serial 86367123, registration 4965336, directly in [USPTO TSDR](https://tsdr.uspto.gov/#caseNumber=86367123&caseSearchType=US_APPLICATION&caseType=DEFAULT&searchType=statusSearch) before relying on status or scope. A related word or category alone does not settle [likelihood of confusion](https://www.uspto.gov/trademarks/search/likelihood-confusion).
- [UK application UK00004451600](https://www.trademarkelite.com/uk/trademark/trademark-detail/UK00004451600/Suna) lists Suna for restaurant information and application software. The listing reports a withdrawal. Treat this as search history only. Check the [UK register](https://trademarks.ipo.gov.uk/ipo-tmcase/page/Results/1/UK00004451600) if considering that territory.
- Searches included Suna, Suna Player, सुन, com.suna.player and Just listen. Indexed search did not establish availability in Nepal or of the application ID. Repeat in [Nepal's Department of Industry](https://www.doind.gov.np/), [WIPO](https://www.wipo.int/en/web/global-brand-database) and each intended territory. Include phonetic variants, transliterations, the logo and related software, sound and entertainment goods. Obtain qualified local advice or rebrand before release.

### What to verify before production

Record each intended territory, the relevant goods and services, active applications and registrations, the review date and the decision for each asset. In particular, review the **Suna** name for music software separately from **Just listen.** for the equalizer, playback and speaker controls. The official US and UK case pages did not return substantive status records during this check. Confirm standing directly with the offices and get a market-specific assessment. Check the application ID separately in the maintainer's own Play Console.

## Nepal bulletin screening

On 29 December 2026, searched extractable text from 17 [Department of Industry bulletins](https://doind.gov.np/industrial-property-bulletin), covering 3,174 PDF pages. The sample spans volume 19, [issue 1](https://doind.gov.np/industrial-property-bulletin/54885ddc-79e9-42e6-b1b5-537603e4a287) through [8](https://doind.gov.np/industrial-property-bulletin/3455d262-0817-4eb1-b328-62eb9fa51652), and volume 20, [issue 1](https://doind.gov.np/industrial-property-bulletin/e699016b-1c8b-43b4-afb3-74f5324b708c) through [9](https://doind.gov.np/industrial-property-bulletin/32129f9f-2354-4000-aa63-e567576679f8).

The search used layout-preserving PDF text extraction, Unicode normalization and case-insensitive whole words. No exact SUNA, Suna Player, Just listen or सुना match appeared. All twelve standalone सुन matches occurred in descriptions of jewellery goods or services. See volume 20, [issue 7, pages 88–89](https://doind.gov.np/uploads/buletins/Buletins-20260916173753330.pdf#page=88) for examples.

These are published notices from a limited period. Image-only marks, alternate spellings, extraction errors, earlier records and subsequent changes can escape a text search. Check the register with a local professional before making a decision. The existing music app warrants a separate market review.

## GitHub preview

[Suna 0.2.0 Preview 1](https://github.com/shresthashim/suna/releases/tag/v0.2.0-preview.1) is available as a [3.5 MB APK](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/suna-0.2.0-preview.1.apk) with a [SHA-256 checksum](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/SHA256SUMS). See [the download and verification record](TEST_REPORT.md#installable-preview) and [install instructions](../README.md#install-on-android).

The `preview` variant is a standalone APK for Android 8.0 and newer. It keeps `com.suna.player` and uses the Android development certificate. R8 optimization and resource shrinking are enabled. Debugging is disabled. The version suffix identifies the preview in **Settings → About Suna**. Check that the certificate matches the previous preview before offering an update.

[Android checks the signing certificate on update](https://developer.android.com/studio/publish/app-signing). A different local debug key can block an in-place update. A future production key will also require a migration. Before changing installations, save a local backup from **Settings → Privacy & backup**. Back up media and artwork separately, keep a copy outside the app, and confirm the backup is readable. Removing the app clears its local data and folder grants. The [backup specification](ARCHITECTURE.md#portable-library-backup) details the exclusions.

Publish only the verified preview APK and its checksum as GitHub pre-release assets. Keep the R8 mapping private with the exact APK digest. Use a versioned download URL for a pre-release and check that an anonymous download matches the local file. Never attach a keystore, signing credentials, diagnostic logs or an unsigned production APK.

The current preview includes [opt-in streaming](ONLINE.md). The original 0.1.0 preview has no Internet permission. Keep that distinction visible on the old release page when linking to the update. The [package record](TEST_REPORT.md#installable-preview) lists the certificate and current checksum.

### Verify a preview download

1. Compare the APK certificate with the previous preview. Check the version code, embedded revision, file size and SHA-256 against the release record.
2. Open the public repository while signed out. Test the README button and text link on a phone. Download the checksum into the same folder. On Linux, run `sha256sum -c SHA256SUMS` there.
3. Decode both QR image paths at their displayed size. Confirm the QR opens the intended version. Check the APK and checksum after following HTTPS redirects. Versioned URLs keep the files paired even when another preview is published.
4. Check the previous release page for an update link and verify that its original files remain available.

## Production gates

- [ ] Confirm name, tagline, artwork and package availability for each target market.
- [ ] Check the [online feature disclosures](ONLINE.md), Audius API terms, creator download permissions and lyric provider requirements for each intended market. Verify that a fresh install, restored paused queue and device-only playback do not contact a provider. Record the current services and data disclosures in any distribution listing.
- [ ] Review [Google Play permissions](https://support.google.com/googleplay/android-developer/answer/14115180) and [target API](https://developer.android.com/google/play/requirements/target-sdk) at submission. Justify ongoing video access as a core library function and declare the playback foreground service.
- [ ] Check data safety answers against the merged release manifest and all dependencies.
- [ ] Test signed builds on real hardware, including audio focus changes, Bluetooth, removable storage and an ARM phone with 16 KB kernel pages.
- [ ] Use a maintainer-controlled signing key and verify install, update and restoration. Keep secrets outside the repository.

## On-device preview checks

Use a test phone and non-personal media. Record the Android version, phone model, Suna version and output route for each result. The app contains no reporting service.

1. Install the APK from the GitHub release using the system file manager. Check **Settings → About Suna**, then grant one folder containing songs and a video. Confirm that only shared media appears.
2. Play a video with audio. Tap **Listen**, lock the screen, wait for the position to advance and try pause and resume from the lock screen. Unlock and return to **Watch**. Check that one notification controls the same session.
3. Test an Android 11 device with a Bluetooth headset. Skip several tracks, clear and refill the queue, and try pause, resume and next from the headset. Verify the current title changes and that disconnecting the headset pauses playback.
4. Create a mixed playlist and a bookmark. Save a local backup outside app storage. For an update check, use a previous installation signed with the same certificate and a lower version code. Confirm that the playlist, bookmark and folder access survive the update.
5. Pin all six designs from **Settings → Home screen widgets** or the launcher. Check an existing Minimal pin after updating. Resize Artwork, toggle a favorite and play a saved playlist from Quick mix. Compare local LRC timing with the screen unlocked, then enable Battery Saver.
6. With online music off, check playback in airplane mode with the speaker. Reopen the app while paused and confirm that the session stays paused. Reconnect, enable online music and play a public stream. Pause from the lock screen and resume. Disable online music during playback and confirm saved playlist entries remain.
7. Import an M3U8 or CSV file and resolve a same-name recording. Verify day replay starts off. Enable it, play two tracks and inspect today’s calendar. Clear history and verify that daily details disappear.

If a step fails, use the [public report form](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml) with a short description. Leave personal files, raw logs, identifiers and private paths out of reports.

## Build and inspect locally

Use the SDK and JDK from [the setup guide](../README.md#build-and-install). Add the Android command-line tools, platform tools and Build Tools 36.0.0 directories to `PATH`, plus Python 3 and GNU readelf. Obtain [Google bundletool 1.18.3](https://github.com/google/bundletool/releases/tag/1.18.3), verify its published digest and set `BUNDLETOOL` to the path of its all-in-one JAR.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assemblePreview :app:lintPreview
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease :app:bundleRelease :app:lintRelease
python3 tools/verify_artifacts.py --bundletool "$BUNDLETOOL"
python3 tools/license_inventory.py
```

Run connected tests on a dedicated Android device with no prior Suna install. The connected task installs and uninstalls the application. On Android 8 an existing install produced an empty report. The Gradle check rejects missing or empty reports. Verify the number of completed tests, errors and skips for each device. The independent [benchmark module](PERFORMANCE.md) uses a separate application ID. Never distribute a profile, benchmark or test APK.

The verifier compares the package, version, SDK range, media permissions, picture-in-picture settings and private playback components across all four outputs. It checks that the debug and preview APKs share one development signer, that the preview declares a launcher and needs no test-only install flag or split APK and that production artifacts remain unsigned. It matches the Apache, font and Protobuf license text against the source even when Android renames resources. It also checks for embedded media fixtures, duplicate ZIP entries, missing ABIs and native library alignment, then checks the release profiles, startup DEX layout and bundletool validation. The [Android 16 KB page guide](https://developer.android.com/guide/practices/page-sizes) also calls for runtime testing on a compatible system.

### Running one build at a time on Ubuntu

A temporary systemd scope kept the preview build and its child processes under one memory limit. This example uses a user session with delegated cgroup v2 memory and CPU controls and a populated Gradle cache.

```sh
systemd-run --user --scope --property=MemoryMax=3G --property=MemorySwapMax=0 \
  --property=CPUQuota=140% --property=CPUWeight=20 -- \
  env JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=2" \
  ./gradlew --offline --no-daemon --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1800m -Dfile.encoding=UTF-8 -XX:+UseSerialGC -XX:ActiveProcessorCount=2" \
  :app:assemblePreview
```

Check available memory and disk space first. Keep system images on disk. Close the emulator before building and wait for the build to finish before starting a device test. For a separate run with prebuilt APKs, see the [AndroidJUnitRunner instructions](COMPATIBILITY.md#run-the-apks-directly).

## Signing and staged testing

The release build type intentionally has no signing configuration. Archive the mapping from `app/build/outputs/mapping/release` privately with the matching version and checksums. Never check in signing keys, passwords or local signing files.

After the release gates are met, use **Build → Generate Signed Bundle / APK** in Android Studio with the maintainer's existing upload or distribution key. Follow [Android app signing](https://developer.android.com/studio/publish/app-signing) and [bundletool guidance](https://developer.android.com/tools/bundletool). Sign a bundle with the appropriate upload key for Play App Signing. Use `apksigner verify --verbose --print-certs` on a signed APK and compare its certificate to the expected identity. Verify an AAB signature with `jarsigner -verify`. Test a clean install and an in-place upgrade with the same distribution certificate before any rollout.
