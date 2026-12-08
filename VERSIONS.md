# ScoreDeck Versions

Single-source-of-truth version tracker for every **Android app module** (`:apps:*`), **reusable game tracker** (`:games:*`), and **shared platform module** (`:core`, `:stats`, `:sync`).

> Machine-readable source of truth: [`versions.properties`](versions.properties)  
> Gradle automation: [`gradle/versioning.gradle.kts`](gradle/versioning.gradle.kts)

## Current Versions

<!-- VERSIONS_TABLE_START -->
| Module | Type | Version | Code | Release Tag |
| :--- | :--- | :--- | :--- | :--- |
| `:apps:commander` | App | `0.1.10` | 11 | `commander/v0.1.10` |
| `:apps:flipseven` | App | `0.1.12` | 13 | `flipseven/v0.1.12` |
| `:apps:hub` | App | `0.9.3` | 28 | `hub/v0.9.3` |
| `:apps:kniffel` | App | `0.1.7` | 8 | `kniffel/v0.1.7` |
| `:apps:scrabble` | App | `0.1.11` | 12 | `scrabble/v0.1.11` |
| `:apps:sixnimmt` | App | `0.1.1` | 2 | `sixnimmt/v0.1.1` |
| `:apps:skullking` | App | `0.1.2` | 3 | `skullking/v0.1.2` |
| `:apps:skyjo` | App | `0.1.1` | 2 | `skyjo/v0.1.1` |
| `:apps:sushigo` | App | `0.1.13` | 14 | `sushigo/v0.1.13` |
| `:apps:template` | App | `0.1.10` | 11 | `template/v0.1.10` |
| `:apps:wizard` | App | `0.1.13` | 14 | `wizard/v0.1.13` |
| `:games:commander` | Tracker | `0.2.4` | — | `games/commander/v0.2.4` |
| `:games:flipseven` | Tracker | `0.1.5` | — | `games/flipseven/v0.1.5` |
| `:games:kniffel` | Tracker | `0.2.1` | — | `games/kniffel/v0.2.1` |
| `:games:scrabble` | Tracker | `0.2.0` | — | `games/scrabble/v0.2.0` |
| `:games:sixnimmt` | Tracker | `0.1.0` | — | `games/sixnimmt/v0.1.0` |
| `:games:skullking` | Tracker | `0.1.1` | — | `games/skullking/v0.1.1` |
| `:games:skyjo` | Tracker | `0.1.0` | — | `games/skyjo/v0.1.0` |
| `:games:sushigo` | Tracker | `0.2.0` | — | `games/sushigo/v0.2.0` |
| `:games:wizard` | Tracker | `0.3.1` | — | `games/wizard/v0.3.1` |
| `:cast` | Platform | `0.2.0` | — | `cast/v0.2.0` |
| `:core` | Platform | `0.3.0` | — | `core/v0.3.0` |
| `:stats` | Platform | `0.1.3` | — | `stats/v0.1.3` |
| `:sync` | Platform | `0.1.6` | — | `sync/v0.1.6` |
<!-- VERSIONS_TABLE_END -->

## Managing Versions

```bash
# View all tracked module & tracker versions
./gradlew printVersions

# Validate versions.properties coverage, SemVer syntax, and VERSIONS.md sync
./gradlew checkVersions

# Bump an app module (increments SemVer + versionCode, updates versions.properties & VERSIONS.md)
./gradlew bumpVersion -Pmodule=apps/hub -Ppart=patch -Pnote="Describe change"

# Bump a game tracker (updates BuildConfig.TRACKER_VERSION, GameDescriptor.version & VERSIONS.md)
./gradlew bumpVersion -Pmodule=games/flipseven -Ppart=minor -Pnote="Describe change"

# Set an explicit version
./gradlew bumpVersion -Pmodule=apps/flipseven -PsetVersion=1.0.0 -Pnote="Initial Play Store release"

# Re-sync the Current Versions table after manual edits to versions.properties
./gradlew syncVersionsDoc

# Show which modules changed since their last version bump
./gradlew versionImpact

# Fail the build when a shipping change still needs a bump (useful in CI)
./gradlew versionImpact -PfailOnPending=true
```

On Windows, use `gradlew.bat` and single quotes around the note: `-Pnote='Describe change'`.

## When to bump

Bump a module when its shipped artifact changes. `versionImpact` compares each module with the last commit that changed its `versionName`.

| Status | Action | What to do |
| :--- | :--- | :--- |
| `CHANGED` | `BUMP` | The module's own shipping files changed. Pick a SemVer part. |
| `DEPENDENCY` / `BUILD_CONFIG` | `BUMP` on apps, `REVIEW` on libraries | Apps need a bump so `versionCode` increases. Libraries stay put unless their own API or behavior changed. |
| `BUMPED` | `COMMIT` | This working tree already bumped the module. Do not bump it again. |
| `NEW` | `NONE` | No committed baseline yet. Keep the version already in `versions.properties`. |
| `CLEAN` | `NONE` | Nothing shipped since the last bump. |

Tests (`src/test`, `src/androidTest`) and markdown do not require a bump on their own.

### SemVer part

- **patch** — bugfix, copy, visual tweak, translation, or a refactor that keeps the same behavior. Also the right part for an app whose only change is a dependency or shared Gradle config.
- **minor** — new feature or API that existing callers can ignore.
- **major** — breaking plugin contract, incompatible sync protocol, or saved match data older apps cannot read.

While versions are still `0.x.y`, use the same three levels. Do not jump to `1.0.0` unless you mean that milestone.

Run `bumpVersion` once per affected module, libraries and trackers before the apps that ship them. A second call in the same uncommitted change set recomputes from the committed version and replaces the pending bump, including its history line and (for apps) `versionCode`. Pass `-Pstack=true` only when you intentionally want two releases before the next commit.

## App changelogs

Each installable app keeps a user-facing changelog next to its sources:

- [`apps/hub/CHANGELOG.md`](apps/hub/CHANGELOG.md)
- [`apps/flipseven/CHANGELOG.md`](apps/flipseven/CHANGELOG.md)
- [`apps/wizard/CHANGELOG.md`](apps/wizard/CHANGELOG.md)
- [`apps/scrabble/CHANGELOG.md`](apps/scrabble/CHANGELOG.md)
- [`apps/template/CHANGELOG.md`](apps/template/CHANGELOG.md)

`bumpVersion` writes the `-Pnote` as the newest bullet in that file (`## [version] - date`). The same note is stored in the version history below. Library and tracker bumps stay in this document only. Do not edit an app changelog by hand; `checkVersions` fails if the current `versionName` has no section.

New modules start at `0.1.0` (`versionCode=1` for apps). Add those keys by hand, then run `syncVersionsDoc`. After that, change versions only through `bumpVersion`.

Agents working in this repo follow [`AGENTS.md`](AGENTS.md), [`.cursor/rules/module-versioning.mdc`](.cursor/rules/module-versioning.mdc), [`.cursor/rules/auto-commit.mdc`](.cursor/rules/auto-commit.mdc), and the `bump-module-version` skill: they run `versionImpact` after shipping changes, bump without waiting to be asked, and automatically commit the code changes together with their version bumps and changelogs.

## Version History

### `:apps:hub`
- **2026-12-08** — `v0.9.3` (code `28`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.9.2` (code `27`): Wizard and Skull King no longer offer a custom round count
- **2026-12-08** — `v0.9.1` (code `26`): Align MTG Commander seating preview vertically like a phone screen with single-tap clockwise order
- **2026-12-08** — `v0.9.0` (code `25`): Add 6 nimmt! score tracker (Classic & Tactics) with Quick Keypad and Bullhead Card Tally
- **2026-12-08** — `v0.8.0` (code `24`): Add Skyjo score tracker (Classic & Action) with Quick Score keypad, color-coded Card Tally, and automatic doubling
- **2026-12-08** — `v0.7.1` (code `23`): Add Sushi Go Party! mode with 8 official presets, custom menus, and 2-8 player scoring
- **2026-12-08** — `v0.7.0` (code `22`): Add Skull King pirate trick-taking score tracker
- **2026-12-08** — `v0.6.0` (code `21`): Add configurable menu swipe and collapsed bubble swipe navigation, inline game search, nav bar placement, and group reordering
- **2026-12-07** — `v0.5.2` (code `20`): Disable Poker calculator tracker
- **2026-12-07** — `v0.5.1` (code `19`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-07** — `v0.5.0` (code `18`): Add Poker chip tracker and side/split-pot calculator
- **2026-12-06** — `v0.4.7` (code `17`): Keep running matches when closing the app
- **2026-12-06** — `v0.4.6` (code `16`): Disable SpyNet game counter
- **2026-12-05** — `v0.4.5` (code `15`): Clean up MTG Commander tabletop layout so life totals stay prominent and enlarge the per-player Counters button
- **2026-12-05** — `v0.4.4` (code `14`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.4.3` (code `13`): Commander life totals stay put, and -1 and +1 are real buttons
- **2026-12-05** — `v0.4.2` (code `12`): Show the dice game under its local name: Yahtzee, Yams, or Generala
- **2026-12-05** — `v0.4.1` (code `11`): Rearrange player order on game start for Wizard, Scrabble, Kniffel, and Commander, saving the new order to the group
- **2026-12-05** — `v0.4.0` (code `10`): Add Kniffel 5-dice score pad with 13 categories, upper bonus tracking, extra Kniffels, TV scoreboard, and local sync
- **2026-12-05** — `v0.3.2` (code `9`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.3.1` (code `8`): Wizard: show all bid numbers directly during bidding and use ± stepper with grid dropdown for tricks in every round
- **2026-12-05** — `v0.3.0` (code `7`): Add MTG Commander flat-tabletop life & commander damage tracker
- **2026-12-05** — `v0.2.3` (code `6`): Rework TV screen-share layouts across all games so rounds and players always fit on screen
- **2026-12-05** — `v0.2.2` (code `5`): Improve TV casting sync reliability and prevent brief black flickers
- **2026-12-05** — `v0.2.1` (code `4`): Add Wizard Extended (Bomb & Cloud), Wizard Extreme (seals & Black Magician), and custom max rounds. The top bar names the open game without repeating it on setup or live cards, with sharper in-app game icons and an aligned launcher background
- **2026-12-05** — `v0.2.0` (code `3`): Ship SpyNet mission-star scoring. The game overview starts empty: add games from search, and hold one to remove it. The home screen is now Score Night, with a warmer game-night icon.
- **2026-12-04** — `v0.1.1` (code `2`): Complete Material 3 Expressive UI upgrade across Hub and modules
- **2026-12-04** — `v0.1.0` (code `1`): Initial ScoreDeck All-in-One Hub app release with Game Picker, Flip 7 tracker, and local multiplayer sync.

### `:apps:flipseven`
- **2026-12-08** — `v0.1.12` (code `13`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.1.11` (code `12`): Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-07** — `v0.1.10` (code `11`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-06** — `v0.1.9` (code `10`): Keep running matches when closing the app
- **2026-12-05** — `v0.1.8` (code `9`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.7` (code `8`): Update shared ScoreDeck core and sync modules
- **2026-12-05** — `v0.1.6` (code `7`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.1.5` (code `6`): Rework Flip 7 TV scoreboard into a responsive multi-column grid that fits all players
- **2026-12-05** — `v0.1.4` (code `5`): Improve TV casting sync reliability and prevent brief black flickers
- **2026-12-05** — `v0.1.3` (code `4`): Top bar shows the game name without a subtitle, removes the repeated title on the setup and live cards, aligns localized app naming, and ships sharper in-app icons
- **2026-12-05** — `v0.1.2` (code `3`): Show the Flip 7 icon without the dark launcher background
- **2026-12-04** — `v0.1.1` (code `2`): Ship Material 3 Expressive UI upgrade across Flip 7 and shared modules
- **2026-12-04** — `v0.1.0` (code `1`): Initial standalone Flip 7 Score app release built on `:core`, `:sync`, and `:games:flipseven`.

### `:apps:wizard`
- **2026-12-08** — `v0.1.13` (code `14`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.1.12` (code `13`): Match length follows the cards in the deck
- **2026-12-08** — `v0.1.11` (code `12`): Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-07** — `v0.1.10` (code `11`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-06** — `v0.1.9` (code `10`): Keep running matches when closing the app
- **2026-12-05** — `v0.1.8` (code `9`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.7` (code `8`): Rearrange player order on game start and save the new order to the group
- **2026-12-05** — `v0.1.6` (code `7`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.1.5` (code `6`): Show all bid numbers directly during bidding and use ± stepper with grid dropdown for tricks in every round
- **2026-12-05** — `v0.1.4` (code `5`): Rework Wizard TV scoreboard with proportional columns and automatic earlier-round folding
- **2026-12-05** — `v0.1.3` (code `4`): Improve TV casting sync reliability and prevent brief black flickers
- **2026-12-05** — `v0.1.2` (code `3`): Add Wizard Extended (Bomb & Cloud), Wizard Extreme (seals & Black Magician), and custom max rounds; top bar shows the game name without a subtitle, removes the repeated title on setup and live cards, aligns localized app naming, and ships sharper in-app icons
- **2026-12-05** — `v0.1.1` (code `2`): Show the Wizard icon without the dark launcher background
- **2026-12-04** — `v0.1.0` (code `1`): Initial standalone Wizard Score app release built on `:core`, `:sync`, and `:games:wizard`.

### `:apps:scrabble`
- **2026-12-08** — `v0.1.11` (code `12`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.1.10` (code `11`): Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-07** — `v0.1.9` (code `10`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-06** — `v0.1.8` (code `9`): Keep running matches when closing the app
- **2026-12-05** — `v0.1.7` (code `8`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.6` (code `7`): Rearrange player order on game start and save the new order to the group
- **2026-12-05** — `v0.1.5` (code `6`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.1.4` (code `5`): Rework Scrabble TV scoreboard into a split standings and bounded recent-plays layout
- **2026-12-05** — `v0.1.3` (code `4`): Improve TV casting sync reliability and prevent brief black flickers
- **2026-12-05** — `v0.1.2` (code `3`): Top bar shows the game name without a subtitle, removes the repeated title on the setup and live cards, aligns localized app naming, and ships sharper in-app icons
- **2026-12-05** — `v0.1.1` (code `2`): Show the Scrabble icon without the dark launcher background
- **2026-12-04** — `v0.1.0` (code `1`): Initial standalone Scrabble Score app release built on `:core`, `:sync`, and `:games:scrabble`.

### `:apps:template`
- **2026-12-08** — `v0.1.10` (code `11`): Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-07** — `v0.1.9` (code `10`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-05** — `v0.1.8` (code `9`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.7` (code `8`): Update shared ScoreDeck core module
- **2026-12-05** — `v0.1.6` (code `7`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.1.5` (code `6`): Rework Template TV scoreboard with proportional columns and automatic earlier-round folding
- **2026-12-05** — `v0.1.4` (code `5`): Improve TV casting sync reliability and prevent brief black flickers
- **2026-12-05** — `v0.1.3` (code `4`): Align top bar, setup header, and live score card with the shared ScoreDeck template UI and sharper in-app icons
- **2026-12-05** — `v0.1.2` (code `3`): Ship the shared icon display update
- **2026-12-04** — `v0.1.1` (code `2`): Upgrade TemplateGameScreen and shared modules to Material 3 Expressive
- **2026-12-04** — `v0.1.0` (code `1`): Initial ScoreDeck starter template app release.

### `:games:flipseven`
- **2026-12-05** — `v0.1.5`: Align GameContent signature with shared plugin contract
- **2026-12-05** — `v0.1.4`: Rework Flip 7 TV scoreboard into responsive ranked multi-column grid
- **2026-12-05** — `v0.1.3`: Hide the repeated game name on setup and the live score card
- **2026-12-05** — `v0.1.2`: Use the Flip 7 icon artwork without the launcher background
- **2026-12-04** — `v0.1.1`: Upgrade Flip7Screen tiles, progress, and cards to Material 3 Expressive
- **2026-12-04** — `v0.1.0`: Initial Flip 7 reusable game tracker (`Flip7Plugin`, card scoring rules, and sync codec).

### `:games:wizard`
- **2026-12-08** — `v0.3.1`: Match length follows the cards in the deck
- **2026-12-05** — `v0.3.0`: Add player-order rearrangement menu on game start that overwrites group order
- **2026-12-05** — `v0.2.2`: Show full number grid for bidding and stepper with dropdown for tricks in all rounds
- **2026-12-05** — `v0.2.1`: Rework Wizard TV scoreboard with proportional columns and folded earlier-rounds windowing
- **2026-12-05** — `v0.2.0`: Add Wizard Extended (Bomb & Cloud), Wizard Extreme (seals & Black Magician), custom max rounds, and hide repeated game name on setup and live cards
- **2026-12-05** — `v0.1.1`: Use the Wizard icon artwork without the launcher background
- **2026-12-04** — `v0.1.0`: Initial Wizard reusable game tracker (`WizardPlugin`, trick-taking bidding/scoring rules, TV scoreboard, and sync codec).

### `:games:scrabble`
- **2026-12-05** — `v0.2.0`: Add player-order rearrangement menu on game start that overwrites group order
- **2026-12-05** — `v0.1.3`: Rework Scrabble TV scoreboard into adaptive split layout with bounded recent plays
- **2026-12-05** — `v0.1.2`: Hide the repeated game name on setup and the live score card
- **2026-12-05** — `v0.1.1`: Use the Scrabble icon artwork without the launcher background
- **2026-12-04** — `v0.1.0`: Initial Scrabble reusable game tracker (`ScrabblePlugin`, EN/DE/ES/FR tile sets, interactive Word Calculator, official end-game rack tally, TV scoreboard, and sync codec).

### `:core`
- **2026-12-08** — `v0.3.0`: Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-05** — `v0.2.1`: Separate life-total match stats from points games
- **2026-12-05** — `v0.2.0`: Add shared player-order rearrangement menu and group order persistence
- **2026-12-05** — `v0.1.4`: Add responsive TV viewport layout planner and multi-column ranked TV scoreboard
- **2026-12-05** — `v0.1.3`: Draw in-app launcher artwork at full size so it stays sharp
- **2026-12-05** — `v0.1.2`: Show the scoreboard on Cast TVs
- **2026-12-04** — `v0.1.1`: Upgrade Cast, Groups, and Settings UI to Material 3 Expressive
- **2026-12-04** — `v0.1.0`: Initial ScoreDeck Core module (Pill UI, themes, i18n, Groups, Settings, Cast, and `GameTrackerPlugin` contract).

### `:stats`
- **2026-12-05** — `v0.1.3`: Read Commander life as life instead of a points score
- **2026-12-05** — `v0.1.2`: The live match button shows the group name and LIVE
- **2026-12-04** — `v0.1.1`: Upgrade Stats screens, sheets, and charts to Material 3 Expressive
- **2026-12-04** — `v0.1.0`: Initial cross-app Score Stats module (match history persistence, score progression line charts, wins distribution chart, player profiles, and auto-computed + game-specific match highlights).

### `:sync`
- **2026-12-08** — `v0.1.6`: Joined phones follow a host game change without crashing
- **2026-12-06** — `v0.1.5`: Persist running matches across app restarts
- **2026-12-05** — `v0.1.4`: Wire group player-order updates from SyncedScoreDeckActivity into game plugins
- **2026-12-05** — `v0.1.3`: The live game button shows the group name
- **2026-12-05** — `v0.1.2`: Show the selected game icon in the top bar without the launcher background
- **2026-12-04** — `v0.1.1`: Upgrade LocalSyncSheet cards and typography to Material 3 Expressive
- **2026-12-04** — `v0.1.0`: Initial Local Sync module (Google Nearby Connections Bluetooth/WLAN co-op protocol and UI sheet).

### `:games:spynet`
- **2026-12-05** — `v0.2.3`: Align GameContent signature with shared plugin contract
- **2026-12-05** — `v0.2.2`: Rework SpyNet TV scoreboard into responsive grid layout with clean team breakdowns
- **2026-12-05** — `v0.2.1`: Hide the repeated game name on setup and the live score card
- **2026-12-05** — `v0.2.0`: Score missions by stars, with team totals and a funding tiebreak

### `:apps:spynet`
- **2026-12-05** — `v0.1.7` (code `8`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.5` (code `6`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.1.4` (code `5`): Rework SpyNet TV scoreboard into a responsive card grid for solo and team matches
- **2026-12-05** — `v0.1.3` (code `4`): Improve TV casting sync reliability and prevent brief black flickers
- **2026-12-05** — `v0.1.2` (code `3`): Top bar shows the game name without a subtitle, removes the repeated title on the setup and live cards, aligns localized app naming, and ships sharper in-app icons
- **2026-12-05** — `v0.1.1` (code `2`): Score SpyNet by mission stars, team totals, and a funding tiebreak

### `:apps:sushigo`
- **2026-12-08** — `v0.1.13` (code `14`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.1.12` (code `13`): Add Sushi Go Party! mode with 8 official presets, custom menus, and 2-8 player scoring
- **2026-12-08** — `v0.1.11` (code `12`): Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-07** — `v0.1.10` (code `11`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-06** — `v0.1.9` (code `10`): Keep running matches when closing the app
- **2026-12-05** — `v0.1.8` (code `9`): Release builds of Sushi Go can be packaged
- **2026-12-05** — `v0.1.7` (code `8`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.6` (code `7`): Update shared ScoreDeck core and sync modules
- **2026-12-05** — `v0.1.5` (code `6`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.1.4` (code `5`): Rework Sushi Go TV scoreboard with proportional columns and a pinned Pudding summary row
- **2026-12-05** — `v0.1.3` (code `4`): Improve TV casting sync reliability and prevent brief black flickers
- **2026-12-05** — `v0.1.2` (code `3`): Top bar shows the game name without a subtitle, removes the repeated title on the setup and live cards, aligns localized app naming, and ships sharper in-app icons
- **2026-12-05** — `v0.1.1` (code `2`): Show the Sushi Go icon without the dark launcher background

### `:games:sushigo`
- **2026-12-08** — `v0.2.0`: Add Sushi Go Party mode with presets, custom menus, and 2-8 player scoring
- **2026-12-05** — `v0.1.5`: Add the consumer ProGuard file release builds need
- **2026-12-05** — `v0.1.4`: Align GameContent signature with shared plugin contract
- **2026-12-05** — `v0.1.3`: Rework Sushi Go TV scoreboard with proportional columns and pinned Pudding footer
- **2026-12-05** — `v0.1.2`: Hide the repeated game name on setup and the live score card
- **2026-12-05** — `v0.1.1`: Use the Sushi Go icon artwork without the launcher background

### `:cast`
- **2026-12-07** — `v0.2.0`: Add Samsung Tizen TV cast, Wireless Display shortcut, DLNA coalescing/fallback, and stable Web Cast port
- **2026-12-05** — `v0.1.3`: Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker
- **2026-12-05** — `v0.1.2`: Keep TV preview close bar above scoreboard content without overlapping
- **2026-12-05** — `v0.1.1`: Fix TV cast sync drops and brief black flickers

### `:apps:commander`
- **2026-12-08** — `v0.1.10` (code `11`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.1.9` (code `10`): Align MTG Commander seating preview vertically like a phone screen with single-tap clockwise order
- **2026-12-08** — `v0.1.9` (code `10`): Align MTG Commander seating preview vertically like a phone screen with single-tap clockwise order
- **2026-12-08** — `v0.1.8` (code `9`): Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-07** — `v0.1.7` (code `8`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-06** — `v0.1.6` (code `7`): Keep running matches when closing the app
- **2026-12-05** — `v0.1.5` (code `6`): Clean up MTG Commander tabletop layout so life totals stay prominent and enlarge the per-player Counters button
- **2026-12-05** — `v0.1.4` (code `5`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.3` (code `4`): Life totals stay put, and -1 and +1 are real buttons
- **2026-12-05** — `v0.1.2` (code `3`): Rearrange player order from the shared menu and save seating order to the group on game start
- **2026-12-05** — `v0.1.1` (code `2`): Batch rapid Google Cast scoreboard updates to reduce Default Media Receiver reload flicker

### `:games:kniffel`
- **2026-12-05** — `v0.2.1`: Use Yahtzee, Kniffel, Yams, and Generala as the local name
- **2026-12-05** — `v0.2.0`: Add player-order rearrangement menu on game start that overwrites group order

### `:games:commander`
- **2026-12-08** — `v0.2.4`: Portrait phone-aligned seating preview and single-tap clockwise seat order
- **2026-12-08** — `v0.2.4`: Portrait phone-aligned seating preview and single-tap clockwise seat order
- **2026-12-05** — `v0.2.3`: Clean up MTG Commander tabletop seat layout so life totals stay prominent and enlarge the per-player Counters button
- **2026-12-05** — `v0.2.2`: Record Commander turns as life changes and rank the last player standing
- **2026-12-05** — `v0.2.1`: Keep life totals still and use explicit life buttons
- **2026-12-05** — `v0.2.0`: Add shared player-order menu and overwrite group order with seating on game start

### `:apps:kniffel`
- **2026-12-08** — `v0.1.7` (code `8`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.1.6` (code `7`): Add configurable menu swipe and collapsed bubble swipe navigation, nav bar placement, and group reordering
- **2026-12-07** — `v0.1.5` (code `6`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port
- **2026-12-06** — `v0.1.4` (code `5`): Keep running matches when closing the app
- **2026-12-05** — `v0.1.3` (code `4`): Commander stats follow life and the winner, not starting life as points
- **2026-12-05** — `v0.1.2` (code `3`): Show the local name: Yahtzee, Kniffel, Yams, or Generala
- **2026-12-05** — `v0.1.1` (code `2`): Rearrange player order on game start and save the new order to the group

### `:apps:poker`
- **2026-12-07** — `v0.1.1` (code `2`): Add Samsung TV casting, Wireless Display shortcut, smoother DLNA casting, and bookmarkable Web Cast port

### `:games:skullking`
- **2026-12-08** — `v0.1.1`: Standard voyage stays at 10 rounds

### `:apps:skullking`
- **2026-12-08** — `v0.1.2` (code `3`): Switching the live game no longer crashes joined phones
- **2026-12-08** — `v0.1.1` (code `2`): Standard voyage is always 10 rounds

### `:apps:sixnimmt`
- **2026-12-08** — `v0.1.1` (code `2`): Switching the live game no longer crashes joined phones

### `:apps:skyjo`
- **2026-12-08** — `v0.1.1` (code `2`): Switching the live game no longer crashes joined phones
