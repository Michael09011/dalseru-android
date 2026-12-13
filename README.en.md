# DALSERU

[Korean](README.md)

DALSERU is an Android on-device assistant. Chat, encrypted local memory,
optional backups, and opt-in proactive notifications run without a server
after the user downloads/imports a compatible LiteRT-LM model. The assistant
name and personality are independent of the app name and editable in Settings.

This ARM64 alpha targets Android 16 and installs on API 28+. DALSERU has its
own package ID, so it installs alongside the Local Agent prototype and does
not inherit its data. Export/import an encrypted backup from the apps to
try transferring supported records; on-device migration is not yet verified.

Build with JDK 21, Android platform 37.0 and build tools 37.0.0:
```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```
Settings → Open source licenses displays the packaged notices offline.
See [models](docs/MODELS.md), [security notes](docs/SECURITY.md),
[device testing](docs/S22-PLUS-TEST-KO.md), [third-party notices](THIRD_PARTY_NOTICES.md)
and the [CycloneDX SBOM](docs/sbom.cdx.json). Model weights and signing keys
are deliberately excluded. Tests and package checks are distinct from
physical device verification; WorkManager notifications are best-effort.
