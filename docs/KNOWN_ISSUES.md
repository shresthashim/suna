# Known issues

- The identity needs market-specific clearance. See [release checks](RELEASE.md).
- Bluetooth routing, calls, removable storage, battery drain and device codecs require physical hardware validation. Emulator results cannot establish coverage for these cases.
- Android, container and device decoders determine playable formats. On Android 8.0 FLAC may be unavailable. Suna uses integer output on Android 8 and 9 to prevent an MP3 decoder crash. See the [compatibility results](TEST_REPORT.md#android-8-playback-and-legacy-storage). DRM and proprietary codec support cannot be guaranteed.
