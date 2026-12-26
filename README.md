# Miljonaren TV

[![CI](https://github.com/jahlqvis/millionaire/actions/workflows/ci.yml/badge.svg)](https://github.com/jahlqvis/millionaire/actions/workflows/ci.yml)

Miljonaren TV is a Swedish, family-friendly local multiplayer quiz game for Android TV / Google TV, inspired by classic quiz-show formats with original branding, content and assets.

## Features

- **1–4 players** on one TV, taking turns with the remote (D-pad + OK); turn order can be shuffled at setup.
- **3, 5 or 10 rounds**, with the same number of turns for every player.
- **Optional 30-second timer** per question and a **difficulty arc** across rounds.
- **Lifelines** — once per player per game: 50/50, Ask the audience, Phone a friend (about 80 % accurate, limited to remaining answers after 50/50).
- **Tie-breakers** — tied leaders enter elimination rounds (up to three) with harder questions.
- **Pause & resume** — Back pauses to the menu, which shows the paused theme, round and scores; the saved game survives app restarts/process death, and **Avsluta spel** discards it with confirmation.
- **Two bundled themes:** **Blandat** with 600 reviewed Swedish questions (`q001`–`q600`) across 15 categories and a **Sverige** themed pack with 150 questions across 9 categories (`sverige-001`–`sverige-150`), each with a short **“Visste du att?”** explanation shown after the reveal; balanced difficulty, category variety and no-repeat tracking across recent games.
- **Flag a question** from the paused menu; flagged questions are listed in Settings for batch review.
- **Results & history** — stats (longest streak, fastest answer), a missed-question review grouped by player (including explanations), rematch with same setup, configurable history retention and history browsing.
- **Audio** — original sound effects and background music (separate toggles); ducking during lifelines/reveal, menu/gameplay/tie-break music.
- **TV polish** — focus management, live-region accessibility announcements, state descriptions, colour + icon cues, original retro-TV banner and adaptive launcher icon.

## Tech stack

- Kotlin 1.9.24, Jetpack Compose (Material 3 + TV Material, BOM 2024.06.00), Navigation Compose
- Hilt, Room (game history), Gson (saved-game snapshots), SharedPreferences (settings, usage, flagged questions)
- Gradle 8.7 / Android Gradle Plugin 8.4.2, version catalog in `gradle/libs.versions.toml`
- `compileSdk` / `targetSdk` 35, `minSdk` 24 (Android 7.0), JDK 17
- JUnit unit tests, Compose instrumentation tests, Android Lint, GitHub Actions CI

## Project structure

- `app-tv` — Android TV application, navigation host, ViewModels, SavedGame snapshot store, wiring
- `core/core-ui` — Compose TV theme, buttons, option cards, focus helper
- `core/core-audio` — SoundPool effects and MediaPlayer music with life-cycle/focus/ducking
- `core/core-navigation` — route constants
- `domain/domain-model` — game, history and flagged-question models
- `domain/domain-usecase` — game rules, lifelines, scoring, tie-breakers, history/settings contracts
- `data/data-local-content` — bundled question packs, parser/validation and content-quality tests
- `data/data-local-db` — Room database and DAO for game history
- `data/data-repository` — question selection, history repository and SharedPreferences stores
- `feature/*` — presentation-only screens (home, player setup, gameplay, results, history, settings)
- `tools/` — question audit (`audit-questions.py`), TV banner/icon generator (`generate-tv-assets.py`), sound generator (`generate-sounds.mjs`)
- `docs/` — product specification, question pack format, release process, archived sprint checklists

## Getting started

### Prerequisites

- JDK 17
- Android SDK with Platform Tools, Platform `android-35` and Build Tools `35.0.0`
- `local.properties` in the repo root:

```properties
sdk.dir=/Users/<your-user>/Library/Android/sdk
```

On macOS with Homebrew JDK 17:

```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
```

### Build & test

```bash
# Unit tests (all modules)
./gradlew :app-tv:testDebugUnitTest :domain:domain-usecase:test \
  :data:data-repository:testDebugUnitTest :data:data-local-content:test

# Question library audit (strict balance + editorial rules)
python3 tools/audit-questions.py --strict

# Lint, debug APK and compile instrumented tests
./gradlew :app-tv:lintDebug :app-tv:assembleDebug :app-tv:compileDebugAndroidTestKotlin

# Coverage reports (Kover, per module under build/reports/kover)
./gradlew koverXmlReport koverHtmlReport

# Signed, minified release APK (requires keystore.properties, see below)
./gradlew :app-tv:assembleRelease
```

Outputs:
- Debug: `app-tv/build/outputs/apk/debug/app-tv-debug.apk`
- Release: `app-tv/build/outputs/apk/release/app-tv-release.apk`

### Install on Android TV / Google TV

```bash
adb connect 192.168.1.181:5555          # example TV address
adb -s 192.168.1.181:5555 install -r app-tv/build/outputs/apk/debug/app-tv-debug.apk
adb -s 192.168.1.181:5555 shell am start -n se.yourcompany.miljonaren.tv/.MainActivity
```

Debug playtest builds are copied to `~/Downloads/app-tv-debug.apk`; release builds are built separately and signed with the release key (see `docs/release-process.md`). Switching the TV from the debug build to the release build requires a one-time uninstall because the signing keys differ.

### Instrumented tests

Instrumented tests (`app-tv/src/androidTest`, `data/data-local-db/src/androidTest`) include smoke tests, usage/settings stores, saved-game store and sound asset checks. They are compile-checked in CI and can be run on a connected TV/emulator:

```bash
./gradlew :app-tv:connectedDebugAndroidTest
```

## Question library

- **Blandat:** `data/data-local-content/src/main/resources/questions.json` contains 600 questions (`q001`–`q600`) across 15 categories (176 EASY / 265 MEDIUM / 159 HARD). Every category has at least 10 HARD questions, and correct-answer positions are exactly balanced 150/150/150/150.
- **Sverige:** `data/data-local-content/src/main/resources/question-packs/sverige.json` contains 150 questions (`sverige-001`–`sverige-150`) across 9 categories (45 EASY / 68 MEDIUM / 37 HARD), with balanced answer positions and no duplicate question or explanation text across packs.
- Every question includes a reviewed `explanationSv` (20–160 characters) validated by the strict audit and quality tests.
- Format and how to add themed packs: `docs/question-pack-format.md`.
- Auditing: `python3 tools/audit-questions.py --strict` audits all packs (or use `--pack sverige`); content rules are enforced by `QuestionLibraryQualityTest`, `ThemedQuestionPackQualityTest`, `BundledQuestionPacksTest` and `QuestionPackParserTest`.
- Flagging during play: pause with Back → **Rapportera frågan**; review/clear the list in **Inställningar → Markerade frågor**.
- Generated assets: `python3 tools/generate-tv-assets.py` (icon/banner), `node tools/generate-sounds.mjs` (SFX/music).

## Release & CI

- CI (`.github/workflows/ci.yml`) runs on pushes/PRs: question audit, all unit tests, lint, Kover coverage reports, debug APK, instrumented-test compile and an unsigned R8 release build; the debug APK and coverage reports are uploaded as artifacts.
- Release signing uses `keystore.properties` in the repo root (gitignored; template in `keystore.properties.example`) pointing at `~/keystores/miljonaren-release.jks`. **Back up the keystore and properties file — losing them prevents future updates.**
- Full release checklist, R8 keep rules and verification steps: `docs/release-process.md`.

## Documentation

- Product specification: `docs/product-specification.md`
- Question pack format: `docs/question-pack-format.md`
- Release process: `docs/release-process.md`
- Changelog: `CHANGELOG.md`
- Archived sprint checklists: `docs/archive/`
