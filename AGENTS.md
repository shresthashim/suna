# Working on Suna

On resumption, read this file, [progress](docs/PROGRESS.md), [tasks](docs/TASKS.md) and [known issues](docs/KNOWN_ISSUES.md) first. Preserve existing work and verify the local branch against GitHub before merging.

- Keep `com.suna.player` offline by default. Use the Internet permission only for [explicitly enabled online features](docs/ONLINE.md#what-leaves-the-phone). Never send local searches, files, metadata, playlists or listening history to a provider. No telemetry, microphone access, broad filesystem management or destructive changes to source media.
- Treat video listening as a first-class path. A single Media3 session owns playback. UI visibility controls video selection, never audio continuity.
- Use scoped MediaStore reads and persisted user-selected document grants. Recheck access on return and keep playlists intact across storage changes.
- Prefer small, focused commits on topic branches. Open PRs into `main` and include concrete checks. Keep generated signing material and local files out of source control.
- Run the relevant Gradle tasks and inspect the running app for UI changes. On memory-constrained hosts, follow the [separate build and emulator steps](docs/COMPATIBILITY.md#run-the-apks-directly). Record actual evidence, test device details and any gaps. Update the project documents as milestones land.
- The maintainer authorized the Suna 1.0.0, 1.1.0, 1.2.0, 1.2.1, 1.2.2, 1.3.0 and 1.4.0 stable GitHub APKs using the dedicated key and upgrade lineage. Keep Gradle release outputs unsigned and signing material outside the repository. Do not publish to a store, sign other production releases without authorization or represent the branding as cleared. See [release checks](docs/RELEASE.md).
