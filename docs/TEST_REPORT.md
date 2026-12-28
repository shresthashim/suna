# Verification record

## Index and persistence checkpoint

On 28 December 2026 the Android 15 AOSP x86_64 emulator (900 × 1950, 360 dpi) executed four instrumentation tests with zero failures and zero skips. These check SDK-specific permissions, inserting and deleting a real temporary WAV through MediaStore, missing volume state and ordered queue/playlist persistence. Nine JVM tests passed for search, metadata, filtering, shuffle, timing and lyrics.

The first connected run failed because cleanup deleted the same synthetic URI twice. The fixture now tracks its removal and a repeat run passed. The initial SDK 37.0 metadata check was resolved by installing and compiling with 37.1.
