# Reporting a security or privacy problem

[Send a private report to the Suna maintainers](https://github.com/shresthashim/suna/security/advisories/new). In GitHub, open **Security → Advisories → Report a vulnerability**. Please keep sensitive details out of public issues and pull requests.

Include the Suna version, where you installed it from, your Android version and what happened. Explain what data or permission was involved and whether online music was enabled. If a sample helps, describe the behavior with made-up titles or a disposable media file.

Leave out personal recordings, playlists, backups, account details, device identifiers, signed stream URLs, credentials and raw logs. If you suspect a download was replaced, include the download location and the file’s SHA-256 digest. Keep the file private.

For an online resolver issue, include the Suna version, provider and operation that failed. A short description of the source format and Android version is enough. Use synthetic inputs for reproduction. See [what leaves the phone](docs/ONLINE.md#what-leaves-the-phone) and [how the bundled resolver is pinned](docs/DEPENDENCIES.md).

## Check a download

The [latest stable GitHub release](https://github.com/shresthashim/suna/releases/latest) includes the APK and checksums. See [installation](README.md#install-on-android) for the normal update path and [release verification](docs/RELEASE.md#verify-a-github-download) for certificate and package checks.

For ordinary playback or installation problems, [file a public bug report](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml) with personal details removed.
