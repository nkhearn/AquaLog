# AquaLog

**AquaLog** is an offline Android app for recording monthly sink-temperature checks and generating immutable HSG274 Part 2-style inspection reports.

Built with **Kotlin**, **Jetpack Compose**, **Room**, and **Material 3**, AquaLog keeps site information, sink configurations, monthly draft checks, and finalized reports entirely on the device.

> [!IMPORTANT]
> AquaLog is a temperature-recording and reporting aid. It does not replace a qualified water-safety risk assessment or professional interpretation of applicable statutory guidance.

[![Build Debug APK](https://github.com/nkhearn/AquaLog/actions/workflows/build.yml/badge.svg)](https://github.com/nkhearn/AquaLog/actions/workflows/build.yml)

## Features

- **Monthly sink checklists** organized by room
- **Automatic HSG274 evaluation** for cold, hot, delivery time, and blended outlet readings
- **Manual pass/failure overrides** with corrective notes
- **Built-in flush timer** with 1-minute hot and 2-minute cold targets
- **Immutable finalized reports** that preserve report snapshots and historical readings
- **PDF report generation** and Android share/save integration
- **Room and sink management** with configurable valve types
- **JSON settings export/import** for moving configuration between devices
- **Merge or replace import modes** for configuration migration
- **Offline local storage** using Room/SQLite
- **Responsive Compose interface** with phone navigation and tablet navigation rail support

## App workflow

1. Configure the building name, location, inspector, and blended temperature limit.
2. Create rooms and add the sinks assigned to each room.
3. Select a month and record readings for each sink.
4. AquaLog evaluates readings against its configured thresholds or accepts a manual override.
5. Finalize the month to create a snapshot-style report.
6. Review, delete, save, or share the generated PDF.

## Screenshots

Screenshots are not currently included in the repository.

## Temperature rules

The built-in evaluator is implemented in [`Hsg274Evaluator.kt`](app/src/main/java/com/example/domain/Hsg274Evaluator.kt).

| Reading | Built-in rule |
|---|---|
| Cold temperature | Pass when below `20.0°C` |
| Hot supply | Pass when `50.0°C` or higher |
| Time to hot | Pass when `60 seconds` or less |
| Blended outlet | Pass between `38.0°C` and the configured maximum |

The default blended outlet maximum is `46.0°C`. The care/washbasin preset is `41.0°C`, but the active site limit is configurable in Settings.

An entry is marked as a pass only when readings exist and no failure is detected. Missing readings are reported as “not recorded”; unavailable blended readings are marked “not applicable” for the `NONE` valve type.

## Valve types

AquaLog supports the following valve configurations:

- None
- Single tap/TMT
- Two tap/TMV

Valve types are stored with each sink and can be changed in Settings.

## Technology

- **Language:** Kotlin
- **UI:** Jetpack Compose and Material 3
- **Architecture:** ViewModel, repository, and local data layers
- **Database:** Room
- **Concurrency:** Kotlin coroutines and Flow
- **PDF:** Android PDF generation through `PdfDocument`
- **JSON:** Moshi
- **Code generation:** KSP
- **Build system:** Gradle Kotlin DSL
- **Minimum Android SDK:** 24
- **Target Android SDK:** 36
- **Java compatibility:** 11

### Key dependencies

- AndroidX Activity Compose
- Jetpack Compose BOM and Material 3
- Lifecycle Runtime/ViewModel Compose
- Room Runtime and KTX
- Kotlin Coroutines
- Moshi and Moshi Codegen
- KSP
- Android Gradle Plugin

## Project structure

```text
app/
├── src/
│   ├── main/
│   │   ├── java/com/example/
│   │   │   ├── MainActivity.kt       # Compose app shell and navigation
│   │   │   ├── data/
│   │   │   │   ├── local/            # Room entities, DAO, and database
│   │   │   │   ├── model/            # Valve types and app models
│   │   │   │   └── repository/       # Data and checklist operations
│   │   │   ├── domain/               # HSG274 rules, PDF, and settings migration
│   │   │   ├── ui/                   # ViewModel, screens, theme, and components
│   │   │   └── utils/                # Date and formatting helpers
│   │   └── res/                      # Resources, icons, themes, fonts, and file paths
│   ├── test/                         # JVM unit tests and Robolectric setup
│   └── androidTest/                  # Android instrumentation tests
├── build.gradle.kts
└── proguard-rules.pro

.github/workflows/build.yml           # Builds and uploads a debug APK
gradle/libs.versions.toml             # Centralized dependency versions
metadata.json                         # AI Studio project metadata
.env.example                          # Optional secrets template
```

## How it works

`MainActivity` hosts the three main Compose destinations:

- **Check:** review and enter monthly sink readings
- **Reports:** open finalized reports or save/share PDFs
- **Settings:** manage site details, rooms, sinks, and configuration migration

`AquaLogViewModel` exposes Room-backed `Flow` and `StateFlow` values to Compose. `InspectionRepository` coordinates settings, rooms, sink checks, and immutable report snapshots.

When a month is finalized, AquaLog creates:

- a finalized report entity containing site details and summary counts
- report row entities containing the readings and status at finalization time

Changing later settings or re-importing configuration does not overwrite existing report snapshots.

## Requirements

- Android Studio with Android SDK 36 support
- JDK 21 (used by the GitHub Actions build)
- Android device or emulator running API 24 or newer

## Build and run

Clone the repository:

```bash
git clone https://github.com/nkhearn/AquaLog.git
cd AquaLog
```

Build and install the debug app on a connected device or running emulator:

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Open **AquaLog** from the device launcher.

### Windows

```powershell
gradlew.bat :app:assembleDebug
gradlew.bat :app:installDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Run tests

Run local JVM tests:

```bash
./gradlew test
```

Run instrumented tests on a connected device or emulator:

```bash
./gradlew connectedAndroidTest
```

The project includes tests covering threshold evaluation, settings serialization, date transitions, and finalized report snapshot behavior.

## Settings migration

AquaLog can export/import a JSON file containing:

- building name
- site location
- inspector name
- blended outlet maximum
- rooms
- sinks
- sink names, notes, valve types, and sort order

Imports offer two modes:

- **Replace:** remove existing rooms and sinks before importing
- **Merge:** add imported configuration to existing configuration

Finalized reports and monthly reading history are not removed by settings migration.

## Data storage and privacy

AquaLog stores app data locally in its Room database. The app also uses Android file-sharing APIs and `FileProvider` to export JSON and PDF files.

- No remote database is configured in the main app dependencies.
- Room data remains in the app's private local database.
- Exported reports and settings are only shared or saved when the user initiates an action.
- The repository template references an optional `GEMINI_API_KEY`, but Gemini API dependencies are currently commented out in `app/build.gradle.kts`.

## Continuous integration

[`.github/workflows/build.yml`](.github/workflows/build.yml) runs on pushes and pull requests to `main` or `master`.

It:

1. checks out the repository
2. sets up JDK 21
3. accepts Android SDK licenses
4. restores or creates a debug keystore
5. assembles the debug APK
6. uploads `app/build/outputs/apk/debug/*.apk` as the `app-debug-apk` artifact

## Release signing

The Gradle configuration includes AI Studio-oriented signing settings:

- release keystore: `my-upload-key.jks`, or `KEYSTORE_PATH`
- release password: `STORE_PASSWORD`
- key password: `KEY_PASSWORD`
- debug keystore: `debug.keystore`, with Android debug credentials

Set the environment variables before a signed release build:

```bash
export KEYSTORE_PATH=/absolute/path/to/my-upload-key.jks
export STORE_PASSWORD='store-password'
export KEY_PASSWORD='key-password'
./gradlew :app:assembleRelease
```

Never commit production keystore files or passwords to the repository.

## Optional environment configuration

The Secrets Gradle Plugin is configured to read `.env` and fall back to `.env.example`.

```dotenv
# Optional: uncomment only if Gemini integration is enabled
# GEMINI_API_KEY=MY_GEMINI_API_KEY
```

Firebase Google Services, location, network, CameraX, and Gemini dependencies are currently optional or commented out. The app's core monthly logging workflow does not require a backend.

## Contributing

Contributions are welcome. Before submitting a change:

1. Create a focused branch.
2. Keep report calculations and historical snapshots covered by tests.
3. Run `./gradlew test` and `./gradlew :app:assembleDebug`.
4. Describe UI, migration, or reporting behavior changes clearly in the pull request.

## License

No license file is currently included in this repository. Until a license is added, no permission is granted to redistribute or reuse the project outside GitHub's applicable terms.

## Repository

- [Source](https://github.com/nkhearn/AquaLog)
- [Issues](https://github.com/nkhearn/AquaLog/issues)
- [Actions](https://github.com/nkhearn/AquaLog/actions)
