# Release process

## Versioning

Version information lives in `app-tv/build.gradle.kts`:

```kotlin
versionCode = 12
versionName = "0.12.0"
```

Increment `versionCode` by 1 and bump `versionName` for every release, update `CHANGELOG.md`, and commit the change with the release work.

## Signing key & secrets

- Release keystore: `~/keystores/miljonaren-release.jks` (PKCS12, alias `miljonaren`, RSA 4096, valid 10,000 days).
- Local Gradle properties: `keystore.properties` in the repo root (gitignored).
- Both files are required to sign release builds. **Back them up somewhere safe** (password manager + offline copy). If they are lost, installed copies can never be updated again and the app would have to ship under a new application ID.
- Never commit `keystore.properties`, `*.jks`, `*.keystore` or passwords. `keystore.properties.example` documents the expected keys.
- CI intentionally builds an **unsigned** release APK only to validate R8/resource shrinking; signing happens locally where the key lives.

Gradle reads `keystore.properties` if present and configures the `release` signing config automatically. Without it, release output is unsigned.

## Release build configuration

- `isMinifyEnabled = true` and `isShrinkResources = true` for release.
- `app-tv/proguard-rules.pro` keeps Gson-serialized snapshot models (`SavedGame`, `SavedGameStats`, `LifelineAdvice`, the whole `domain.model` package), annotations, generic signatures and inner-class metadata. Without these keeps, saved-game restore breaks in release builds.
- R8 mapping output: `app-tv/build/outputs/mapping/release/mapping.txt`.

## Pre-release checklist

```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"

# 1. Question library audit
python3 tools/audit-questions.py --strict

# 2. Unit tests, lint, debug build, instrumented-test compile, signed release build
./gradlew :app-tv:testDebugUnitTest :domain:domain-usecase:test \
  :data:data-repository:testDebugUnitTest :data:data-local-content:test \
  :app-tv:lintDebug :app-tv:assembleDebug :app-tv:compileDebugAndroidTestKotlin \
  :app-tv:assembleRelease
```

Verify the release APK:

```bash
APKSIGNER="$HOME/Library/Android/sdk/build-tools/35.0.0/apksigner"
AAPT2="$HOME/Library/Android/sdk/build-tools/35.0.0/aapt2"
APK=app-tv/build/outputs/apk/release/app-tv-release.apk

"$APKSIGNER" verify --verbose --print-certs "$APK"
"$AAPT2" dump badging "$APK" | grep '^package:'
```

Confirm the certificate DN matches `CN=Miljonaren TV`, versionCode/versionName are correct, and optionally check the mapping file retains the Gson classes.

Stage deliverables and hashes:

```bash
cp app-tv/build/outputs/apk/debug/app-tv-debug.apk ~/Downloads/app-tv-debug.apk
cp app-tv/build/outputs/apk/release/app-tv-release.apk ~/Downloads/app-tv-release.apk
shasum -a 256 ~/Downloads/app-tv-debug.apk ~/Downloads/app-tv-release.apk
```

Commit and push to `main`; GitHub Actions runs the CI workflow (`.github/workflows/ci.yml`).

## Installing on the TV

### Debug playtest flow

```bash
adb connect 192.168.1.181:5555
adb -s 192.168.1.181:5555 install -r ~/Downloads/app-tv-debug.apk
adb -s 192.168.1.181:5555 shell am start -n se.yourcompany.miljonaren.tv/.MainActivity
```

### Signed release flow

Debug and release APKs are signed with different keys, so the first switch requires uninstalling the debug app (local history/settings are lost):

```bash
adb -s 192.168.1.181:5555 uninstall se.yourcompany.miljonaren.tv
adb -s 192.168.1.181:5555 install ~/Downloads/app-tv-release.apk
```

Subsequent release updates install with `adb ... install -r ~/Downloads/app-tv-release.apk`.

## CI

`.github/workflows/ci.yml` runs on pushes to `main`, pull requests and manual dispatch:

1. Question audit (`--strict`)
2. Unit tests for all modules
3. Android Lint (`:app-tv:lintDebug`; configured with `abortOnError = true`)
4. Kover test coverage reports (`koverXmlReport koverHtmlReport`)
5. Debug APK + instrumented-test compilation
6. Unsigned release build with R8/resource shrinking
7. Upload debug APK and coverage report artifacts

Instrumented tests are compile-checked in CI; run them on a TV/emulator with `./gradlew :app-tv:connectedDebugAndroidTest`.
