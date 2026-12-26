# Changelog

## 4.3.0
- Added a Wi-Fi health card with last scan and measurement history, plus connection diagnostics.
- Added per-network trusted devices and password-encrypted list backups.
- Added pinned tool favorites with gold stars and weekly firewall schedules.
- Added floor-plan Wi-Fi heatmaps and QR-based local file transfer with receiver acceptance.
- See the [Arabic and English release notes](RELEASE-NOTES.md).

## 4.2.1
- Fixed the Wi-Fi tab reading the previous Android scan cache before a scan finished. The tab now waits for Android to report completion and labels saved results, timeouts and failures.
- Added visible scan progress and guidance for Wi-Fi, Location services and Location permission in English, Arabic and French.

## 4.1.0
- Added a local network topology view based on devices discovered by the existing LAN scanner.
- Added a Security Center checklist for trusted-device baseline, latest scan, unknown devices, and local app firewall status.
- Added a persistent Network History screen for device first/last sightings and saved traffic samples.
- Live traffic meter now saves periodic samples to local history.
- Hardened LAN file receiving: one pending transfer at a time, a 2 GiB size cap, and temporary-file staging so interrupted transfers do not appear as completed files.
- Updated GitHub Actions to accept the user's ZIP-based workflow and build a release APK, with optional release signing secrets.

## 4.0.0
- Added a network overview card to the Devices screen.
- Added live device filtering by IP address, hostname, MAC address, vendor, and saved nickname.
- Request Bluetooth scan permission on Android 12 and newer before using BLE scanning.
- Reworked TLS inspection to use Android's default trust store and HTTPS hostname verification. The previous permissive trust manager has been removed.
- Added a GitHub Actions workflow that builds a debug APK and uploads it as an artifact.

## 3.0
- Initial project version supplied in the source archive.
