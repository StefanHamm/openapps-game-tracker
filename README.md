# ScoreDeck Monorepo

Modern Jetpack Compose + Material 3 Expressive Android monorepo powering both **specialized per-game score tracker apps** and an **All-in-One Hub app** — with zero duplicated game logic and built-in **Bluetooth + WLAN local multiplayer sync**.

## Screenshots

The All-in-One Hub on a phone: the game shelf, then a few live counters.

<p align="center">
  <img src="docs/screenshots/hub-shelf.png" width="230" alt="ScoreDeck Hub game shelf" />
  <img src="docs/screenshots/commander.png" width="230" alt="MTG Commander tabletop life tracker" />
  <img src="docs/screenshots/flip-7.png" width="230" alt="Flip 7 live score tracker" />
</p>
<p align="center">
  <img src="docs/screenshots/scrabble.png" width="230" alt="Scrabble word calculator" />
  <img src="docs/screenshots/wizard.png" width="230" alt="Wizard bid and trick tracker" />
  <img src="docs/screenshots/sushi-go.png" width="230" alt="Sushi Go card counter" />
</p>

## 4-Layer Architecture

```text
.
├── gradle/
│   └── libs.versions.toml         # Shared dependency & plugin versions
├── core/                          # :core — Shared Pill UI, theme, i18n, Groups, Settings & GameTrackerPlugin contract
├── cast/                          # :cast — Google Cast, wireless display Presentation, LAN snapshot mirror & TV preview UI
├── stats/                         # :stats — Cross-app game statistics, score progression charts, player profiles & match history
├── sync/                          # :sync — Google Nearby Connections (Bluetooth + Wi-Fi Direct/WLAN) local co-op engine & UI sheet
├── games/
│   ├── flipseven/                 # :games:flipseven — Reusable Flip 7 rules, UI & sync codec (written once!)
│   └── wizard/                    # :games:wizard — Reusable Wizard rules, UI & sync codec (written once!)
└── apps/
    ├── hub/                       # :apps:hub — All-in-One ScoreDeck app (bundles all :games:* modules + Game Picker)
    ├── flipseven/                 # :apps:flipseven — Standalone Flip 7 app (mounts only :games:flipseven)
    ├── wizard/                    # :apps:wizard — Standalone Wizard app (mounts only :games:wizard)
    └── template/                  # :apps:template — Minimal starter template app
```

### Key Highlights
- **Write Each Game Once**: Every game lives in `:games:<game>` implementing `GameTrackerPlugin` + `GameController`. Both its standalone Play Store app (`:apps:<game>`) and the All-in-One Hub (`:apps:hub`) mount the exact same module.
- **Cross-App Local Multiplayer (Bluetooth & WLAN)**: Built on **Google Nearby Connections API** (`Strategy.P2P_STAR`) using a shared `SERVICE_ID` (`com.scoredeck.local.sync.v1`). A friend using the standalone **Flip 7** app can discover and join a local match hosted by someone using the **ScoreDeck Hub** app (and vice versa).
- **Collaborative + View-Only Mode**: Hosts broadcast authoritative match snapshots to all connected peers. Guests can submit score updates collaboratively in real time, and the host can toggle **Allow Guest Score Edits** on or off live to switch guests into **View-Only** scoreboard mode.
- **Shared Core Experience**: Material 3 Expressive Pill UI (spring motion, shape-morphing buttons & connected button groups), Light/Dark + Material You dynamic color themes, instant in-app localization (`en`, `de`, `es`, `fr`), reusable Player Groups, Keep-Screen-On, and Cast / Big Screen scoreboard presentation.
- **Cross-App Score & Stats Module (`:stats`)**: Works seamlessly across `:apps:hub`, `:apps:flipseven`, `:apps:template`, and future sub-apps — featuring interactive multi-player score progression line charts, live in-progress match analytics, wins distribution charts, unified cross-game player profiles, round-by-round breakdowns, and universal + game-specific match awards.

## Building & Testing

```bash
# Build all apps (Hub, standalone Flip 7, and Template)
./gradlew assembleDebug

# Build the release (non-debug) APK for every app
./gradlew assembleAppsRelease

# Build a single app
./gradlew :apps:hub:assembleDebug
./gradlew :apps:hub:assembleRelease
./gradlew :apps:flipseven:assembleDebug

# Run all unit tests (sync wire protocol + Flip 7 rules & sync round-trips)
./gradlew testDebugUnitTest

# Install directly to a connected device/emulator
./gradlew :apps:hub:installDebug
./gradlew :apps:flipseven:installDebug
```

## Deploying to End Devices

Use [`scripts/deploy.ps1`](scripts/deploy.ps1) (Windows PowerShell) or [`scripts/deploy.sh`](scripts/deploy.sh) (Linux/macOS/Git Bash) to repeatably build and upload apps to one or more connected Android devices via ADB. Both scripts automatically discover every `:apps:*` module from `settings.gradle.kts` and locate `adb` from `PATH` or `local.properties`.

```powershell
# Inspect discovered apps, APK status, and connected devices
.\scripts\deploy.ps1 -List

# Build and upload all apps (debug) to the connected device
.\scripts\deploy.ps1

# Build and upload specific apps to all connected devices (great for local multiplayer testing)
.\scripts\deploy.ps1 -Apps hub,flipseven -AllDevices

# Fast re-upload without rebuilding, clean-reinstalling and launching Hub
.\scripts\deploy.ps1 -Apps hub -SkipBuild -CleanInstall -Launch

# Connect via one or more Wireless ADB endpoints and deploy to all online devices
.\scripts\deploy.ps1 -Connect 192.168.1.50:5555,192.168.1.51:5555 -AllDevices -Apps flipseven

# Preview Gradle + ADB commands without running them
.\scripts\deploy.ps1 -DryRun
```

```bash
# Equivalent Bash usage (Linux / macOS / Git Bash)
./scripts/deploy.sh --list
./scripts/deploy.sh --apps hub,flipseven --all-devices
./scripts/deploy.sh --apps hub --skip-build --clean-install --launch
./scripts/deploy.sh --connect 192.168.1.50:5555,192.168.1.51:5555 --all-devices --apps flipseven
```

## Adding a New Game

Every game ships **both** as its own standalone app (`:apps:<game>`) and inside the All-in-One Hub (`:apps:hub`), sharing the same reusable `:games:<game>` library module:

1. Create `:games:<game>` implementing `GameTrackerPlugin` and `GameController` (including JSON snapshot & remote action serialization for local sync), wiring `buildConfigField("String", "TRACKER_VERSION", "\"$moduleVersionName\"")` into `GameDescriptor.version`.
2. Add `include(":games:<game>")` to `settings.gradle.kts` and register `games.<game>.versionName=0.1.0` in `versions.properties`.
3. **Add to the All-in-One Hub**: add `implementation(project(":games:<game>"))` in `apps/hub/build.gradle.kts` and append your plugin to `GameRegistry.allPlugins` in `apps/hub/src/main/java/com/scoredeck/hub/GameRegistry.kt`.
4. **Ship as a Standalone Per-Game App**: copy `apps/flipseven/` (or `apps/wizard/`) to `apps/<game>/`, set its unique `namespace` / `applicationId`, launcher icon, localized strings, and `CHANGELOG.md`, point `MainActivity` to your plugin, register `include(":apps:<game>")` in `settings.gradle.kts`, add `apps.<game>.versionName=0.1.0` + `apps.<game>.versionCode=1` to `versions.properties`, and run `./gradlew syncVersionsDoc`.

## Module & Tracker Versioning

All app modules (`:apps:*`), game trackers (`:games:*`), and platform modules (`:core`, `:cast`, `:stats`, `:sync`) are versioned from a single source of truth in [`versions.properties`](versions.properties) and logged in [`VERSIONS.md`](VERSIONS.md). Versions are automatically injected into Android `versionName`/`versionCode`, module `BuildConfig`s, `GameDescriptor.version`, the Hub Game Picker, and Settings → About.

```bash
# List all app & tracker versions
./gradlew printVersions

# Verify every module has a valid version and VERSIONS.md is in sync
./gradlew checkVersions

# See which modules still need a bump after a change
./gradlew versionImpact

# Bump a version (updates versions.properties, VERSIONS.md, app versionCode, and the app changelog)
./gradlew bumpVersion -Pmodule=apps/hub -Ppart=patch -Pnote="Describe change"
./gradlew bumpVersion -Pmodule=games/flipseven -Ppart=minor -Pnote="Describe change"
```

`versionImpact` is the decision point: bump modules it marks `BUMP`, leave `REVIEW` libraries alone unless their own behavior changed, and do not bump a module twice in one uncommitted change set (a second `bumpVersion` replaces the pending bump). An app bump also writes the note into that app's `CHANGELOG.md`. Part meanings, the double-bump guard, and the agent policy are in [`VERSIONS.md`](VERSIONS.md).

### Release Tagging Convention

Keep all modules on `main` and use scoped tags to trigger per-app or per-tracker releases:

- Apps: `hub/v0.1.0`, `flipseven/v0.1.0`, `wizard/v0.1.0`, `scrabble/v0.1.0`, `sushigo/v0.1.0`, `template/v0.1.0`
- Trackers: `games/flipseven/v0.1.0`, `games/wizard/v0.1.0`, `games/scrabble/v0.1.0`, `games/sushigo/v0.1.0`
- Platform: `core/v0.1.0`, `cast/v0.1.0`, `stats/v0.1.0`, `sync/v0.1.0`
