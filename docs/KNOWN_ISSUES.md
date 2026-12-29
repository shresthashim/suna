# Known issues

- The identity needs market-specific clearance. See [release checks](RELEASE.md).
- Bluetooth routing, calls, removable storage, battery drain and device codecs need physical hardware validation. [Virtual SD card checks](TEST_REPORT.md#removable-storage) cover Android's eject and remount events. A sudden physical disconnect may leave no time to close the file. If a card returns with new media IDs, [automatic reconnection](TEST_REPORT.md#reconnecting-a-card-on-android-81) needs an unambiguous match with complete file metadata.
- Android, container and device decoders determine playable formats. On Android 8.0 FLAC may be unavailable. Suna uses integer output on Android 8 and 9 to prevent an MP3 decoder crash. See the [compatibility results](TEST_REPORT.md#android-8-playback-and-legacy-storage). The [single retry for a failed video decoder](TEST_REPORT.md#recovering-a-video-decoder-on-android-17) needs another decoder on the device. DRM and proprietary codec support cannot be guaranteed.
- The Android 17 emulator simulates 16 KB userspace. Confirm the signed build on an ARM phone with a 16 KB kernel before distribution.
