# Known issues

- The identity needs market-specific clearance. See [release checks](RELEASE.md).
- Bluetooth routing, calls, removable storage, battery drain and device codecs require physical hardware validation. Emulator results cannot establish coverage for these cases.
- Android, container and device decoders determine playable formats. No guarantee is made for proprietary codecs or DRM.
- A rapid switch from active preview to fullscreen can leave a black surface while the audio continues. Reproduced on the API 35 emulator after starting from the widget.
