# Verification record

## Index and persistence checkpoint

On 28 December 2026 the Android 15 AOSP x86_64 emulator (900 × 1950, 360 dpi) executed four instrumentation tests with zero failures and zero skips. These check SDK-specific permissions, inserting and deleting a real temporary WAV through MediaStore, missing volume state and ordered queue/playlist persistence. Nine JVM tests passed for search, metadata, filtering, shuffle, timing and lyrics.

The first connected run failed because cleanup deleted the same synthetic URI twice. The fixture now tracks its removal and a repeat run passed. The initial SDK 37.0 metadata check was resolved by installing and compiling with 37.1.

## Playback checkpoint

Thirteen JVM and five connected tests passed. The additional JVM tests cover transparent dry audio with and without metering, saturation bounds at boosted levels, stereo controls and embedded lyrics. The new device test added an H.264/AAC/MP4 fixture to MediaStore. It asserted track selection, continued progress in the background, transport via MediaController, automatic transition and timed pause.

The first real decode caught a shared empty buffer that cannot be copied to itself. The processor now ignores empty input. Two subsequent device runs passed. Codec and audio route coverage is limited to this emulator.
