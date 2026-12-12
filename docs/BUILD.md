# Build and release checklist

## Local build

The project needs JDK 17, Android SDK platform 34, Android Build Tools 34.0.0, and Android NDK 27.2.12479018. Set `ANDROID_HOME` or `ANDROID_SDK_ROOT` to the SDK installation; do not commit `local.properties`.

From the repository root:

```bash
chmod +x ./gradlew
./gradlew --no-daemon :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

The generated APKs are under `app/build/outputs/apk/release/`. The `Android build and tests` GitHub Actions workflow installs the same SDK components and uploads the APKs as an artifact.

## Release website synchronization

The `Sync release APKs to official site` workflow is separate from the Android build. It requires the repository secret `OFFICIAL_RELEASE_SYNC_SECRET`, matching the Worker-side `RELEASE_SYNC_SECRET`. The secret value must never be committed or printed.

A release-sync run from 2026-12-04 failed because that secret was absent. This is an infrastructure configuration problem, not an Android compilation failure. After the secret is configured, use a release tag matching `vYYYY.MM.DD.N` and publish all three assets named:

- `Sunshine-vYYYY.MM.DD.N-arm64-v8a.apk`
- `Sunshine-vYYYY.MM.DD.N-armeabi-v7a.apk`
- `Sunshine-vYYYY.MM.DD.N-universal.apk`

The sync script verifies the release metadata, size, SHA-256 digest, and official-site acknowledgement before advertising a manifest. It must fail closed when the secret or any APK is missing.
