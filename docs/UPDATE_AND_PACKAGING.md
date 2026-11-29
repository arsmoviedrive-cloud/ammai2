# Amma AI V10 — Android Packaging & GitHub Dual Update Guide

## 1. Repository & Application Identity

- **Platform**: Native Android (Kotlin, Jetpack Compose, Material 3, Gradle)
- **Application Name**: `Amma AI`
- **Application ID**: `com.aistudio.ammaai.kmpzvx`
- **Current Release Version**: `1.0.1` (`versionCode = 2`)
- **GitHub Repository**: `https://github.com/arsmoviedrive-cloud/ammai2`
- **Release Tag**: `v1.0.1`

## 2. GitHub Release Assets

The prebuilt distribution folder `apk-distribution/` contains:

- `AmmaAI-v1.0.1.apk` — Signed debug APK verified with `unzip -tq`, `aapt2`, and `apksigner`
- `AmmaAI-source-v1.0.1.zip` — Clean project source archive (excludes `.env`, keystores, and Gradle build outputs)
- `release.json` — Structured release manifest with file sizes, `sha256:` digests, and verified download URLs
- `app-debug.apk` & `app-debug.apk.sha256` — Byte-identical alias supporting the permanent `/releases/latest/download/app-debug.apk` link

## 3. Automatic GitHub Release Publishing

`.github/workflows/publish-apk.yml` triggers automatically on pushes to `main` or `master` when files in `apk-distribution/**` change (and supports manual `workflow_dispatch`):

1. Validates `release.json`, `AmmaAI-v1.0.1.apk`, `AmmaAI-source-v1.0.1.zip`, and `app-debug.apk`.
2. Verifies ZIP archive integrity (`unzip -tq`) and SHA-256 digests (`sha256sum -c` + `release.json` match).
3. Publishes the GitHub Release using built-in `GITHUB_TOKEN` (`permissions: contents: write`) with `--latest` and uploads all assets without rebuilding in GitHub Actions.

## 4. Security & Google Play Compliance

- Zero GitHub tokens or private keys are embedded in the Android app; public GitHub Releases REST endpoints are queried read-only over HTTPS.
- All release URLs returned by GitHub are strictly validated against `https://github.com/arsmoviedrive-cloud/ammai2/...` before opening in the device browser.
- To comply with Google Play Device & System Integrity policy, the app never programmatically downloads or executes external `.apk` files in-app; it displays the verified SHA-256 digest and opens the verified GitHub Release page in the system browser.

## 5. Testing Commands

Run all JVM and Robolectric Compose UI tests locally:

```bash
gradle :app:testDebugUnitTest
```

Build and verify the debug APK:

```bash
gradle :app:assembleDebug
unzip -tq app/build/outputs/apk/debug/app-debug.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk
```
