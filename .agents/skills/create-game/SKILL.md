---
name: create-game
description: >-
  Scaffolds and implements a new dual-ship ScoreDeck game counter/tracker
  (`:games:<id>` bundled in `:apps:hub` plus standalone `:apps:<id>`), complete
  with rules engine, JSON sync, Pill UI, TV scoreboard, custom vector icons,
  4-locale strings, unit tests, version bump, and atomic commit. Use whenever
  the user asks to add, create, build, or scaffold a new game or score tracker.
---

# Create a New ScoreDeck Game

Use this skill whenever adding a new game tracker to ScoreDeck so every game ships consistently as **both** `:games:<id>` (bundled in `:apps:hub`) and standalone `:apps:<id>`, without recreating boilerplate from scratch.

## Workflow

### 1. Pick the Closest Reference Archetype
Before coding, inspect one existing `:games:*` module that best matches the new game's mechanics so UI ergonomics, sync codecs, and TV layouts stay consistent:

| Game Archetype | Closest Reference Module | Key Patterns to Reuse |
| :--- | :--- | :--- |
| Trick-taking / bidding + bonuses | `:games:skullking`, `:games:wizard` | Two-phase `Bids` / `Tricks` segmented bar, number grid, relative `±` stepper + auto-fill remaining, itemized `ModalBottomSheet` |
| Push-your-luck / target-score rounds | `:games:flipseven` | Target score presets, round accumulator, bust/bonus modifiers |
| Hand / set collection / drafting | `:games:sushigo` | Multi-category card pickers, round + end-game scoring |
| Grid / category score sheet | `:games:kniffel` | Per-player structured score sheet, upper/lower bonuses |
| Turn-based / word / variable score entry | `:games:scrabble` | Quick score entry, turn history, running totals |
| Life / resource / tabletop counters | `:games:commander` | Multi-player live counters, sub-counters, resettable tabletop state |

### 2. Scaffold Boilerplate with `scaffold-game.ps1`
Run [scripts/scaffold-game.ps1](./scripts/scaffold-game.ps1) (use `-DryRun` first if you want to preview):

```powershell
.\.agents\skills\create-game\scripts\scaffold-game.ps1 `
    -Id <slug> `
    -ClassName <PascalPrefix> `
    -DisplayName "<Game Title>" `
    -Tagline "<Short tagline>" `
    -Subtitle "<Short launcher subtitle>" `
    -AccentHex "#RRGGBB" `
    -MinPlayers 2 -MaxPlayers 6 `
    [-LowestScoreWins] [-PlayerOrderMatters]
```

This creates the entire dual-ship skeleton (`:games:<id>`, `:apps:<id>`, `CHANGELOG.md`, `AndroidManifest.xml`, `MainActivity.kt`, 4-locale starter `strings.xml`, obsidian-slate `ic_launcher_background.xml`, stub Kotlin files & unit test) and wires `settings.gradle.kts`, `apps/hub/build.gradle.kts`, `GameRegistry.kt`, and `versions.properties`.

Pick a distinct `AccentHex` — see [references/patterns-and-pitfalls.md](./references/patterns-and-pitfalls.md) for colors already used by other games.

### 3. Implement Rules, Models, Controller & Sync
Replace the generated stubs in `games/<id>/src/main/java/com/scoredeck/games/<id>/`:
1. **`<Name>Models.kt`**:
   - `@Serializable` match state, round records, player entries, variants/modes, and pure Kotlin scoring functions.
   - `toCastScoreboard(gameTitle)` and `toMatchRecord(gameTitle, completedAtEpochMs, isLive)` with meaningful round `tags` and `GameStatHighlight`s.
   - `<Name>ActionType`, `<Name>RemoteAction`, and `<Name>SyncCodec` (`Json { ignoreUnknownKeys = true; encodeDefaults = true }`).
2. **`<Name>Controller.kt`**:
   - Implements `GameController`: `stateVersion`, `hasActiveMatch`, `currentRound`, `activeGroupName`, `castScoreboard`, `startMatch`, `endMatch`, `exportSyncSnapshotJson`, `applySyncSnapshotJson`, `applyRemoteActionJson`, `buildCompletedMatchRecord`, `buildLiveMatchSnapshot`.
   - Support undo / `previousRound()` restoring prior scores & entries, plus `rematch()` preserving players and match settings.
3. **`<Name>Plugin.kt`**:
   - Complete `GameDescriptor` (choose a fitting `Icons.Rounded.*` fallback icon, `iconDrawableRes = R.drawable.ic_<id>_icon`, official `minPlayers`/`maxPlayers`, `lowestScoreWins`, `playerOrderMatters`).
   - Route every guest edit through `dispatch(action) { localBlock() }` checking `syncState.isGuest` and `syncState.allowGuestEdits`.

### 4. Build Pill UI, TV Scoreboard, Icons & Localizations
See [references/patterns-and-pitfalls.md](./references/patterns-and-pitfalls.md) for exact component APIs and layout guidelines.
1. **`<Name>Screen.kt`**:
   - **Launcher view**: `All Games` back button when `onSwitchGame != null`, player-range + subtitle `MetaPillBadge`s, Group picker card (with `PlayerOrderPreviewSection` when `playerOrderMatters = true`), variant/mode cards, `PrimaryPillButton` to start.
   - **Live view**: Active Local Sync status banner (`syncState.isHost || syncState.isGuest`), Match Header Card (do **not** repeat the game title — the shared top bar displays `descriptor.titleRes`), `LinearWavyProgressIndicator`, Live Stats icon button (`onOpenLiveStats`), player score/input cards gated by `syncState.canEditScores`, winner banner with Save & Finish / Rematch, collapsible round history, Reset/End controls with `ScoreGuardDialog` and save-or-discard confirmation dialog.
2. **`<Name>TvScreen.kt`**:
   - Dedicated dark-mode TV scoreboard using `TvScaffold`, `planTvRoundWindow`, `PlayerAvatarBadge`, and `CastTvWaiting` when `match == null`.
3. **Custom Vector Icons** (replace the placeholder diamond):
   - `games/<id>/src/main/res/drawable/ic_<id>_icon.xml` — artwork only, `viewportWidth="72" viewportHeight="72"` wrapping the 108×108 foreground paths inside `<group android:translateX="-18" android:translateY="-18">`.
   - `apps/<id>/src/main/res/drawable/ic_launcher_foreground.xml` — 108×108 bespoke artwork centered inside the 66dp safe zone (`21..87`).
   - `apps/<id>/src/main/res/drawable/ic_launcher_monochrome.xml` — crisp `#000000` 108×108 silhouette.
   - Keep `apps/<id>/src/main/res/drawable/ic_launcher_background.xml` in the shared obsidian-slate style (already generated with your accent color).
4. **4-Locale Strings**:
   - Translate every string key cleanly in `values/strings.xml` (`en`), `values-de/strings.xml`, `values-es/strings.xml`, and `values-fr/strings.xml`.
   - Keep pill/chip labels concise so nothing wraps or truncates on 360dp phones.
   - Keep `apps/<id>/src/main/res/values/strings.xml` strictly as `<string name="app_name">@string/<id>_game_title</string>` (no per-locale overrides in `:apps:<id>`).

### 5. Write Unit Tests
Create thorough JUnit 4 tests in `games/<id>/src/test/java/com/scoredeck/games/<id>/`:
- **`<Name>RulesScoringTest.kt`**: every scoring formula, edge case, bonus/penalty rule, variant/mode, and tie/winner behavior.
- **`<Name>ControllerTest.kt`**: match lifecycle, round advance + `previousRound()` rollback, `rematch()`, `endMatch()`, `buildCompletedMatchRecord()` / highlights, and JSON sync snapshot + remote action round-trips (including malformed JSON handling).

### 6. Verify, Bump Versions & Commit
1. Run tests and debug builds (on Windows, Gradle needs unsandboxed execution for the wrapper lock file):
   ```powershell
   .\gradlew.bat :games:<id>:testDebugUnitTest :apps:<id>:assembleDebug :apps:hub:assembleDebug :apps:hub:testDebugUnitTest
   ```
2. Update version docs and bump `:apps:hub`:
   - Leave `:games:<id>` and `:apps:<id>` at their initial `0.1.0` (do **not** bump new modules).
   - Run `.\gradlew.bat versionImpact` to confirm required bumps.
   - Bump `:apps:hub` with `minor` (unless already bumped in the working tree):
     ```powershell
     .\gradlew.bat bumpVersion -Pmodule=apps/hub -Ppart=minor -Pnote='Add <Game Title> score tracker'
     ```
   - Run `.\gradlew.bat syncVersionsDoc checkVersions`.
3. Optional visual QA: run the `capture-screenshots` skill on `-Games <id> -Locales en,de -Widths 392,360` if visual verification is requested.
4. Inspect `git status`, stage only this game's files plus the version/changelog updates, and create a local git commit (do not push or tag).
