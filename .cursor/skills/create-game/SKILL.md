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

Canonical skill definition and helper assets live under [`.agents/skills/create-game/`](../../../.agents/skills/create-game/SKILL.md).

## Quick Start

1. Read [`.agents/skills/create-game/SKILL.md`](../../../.agents/skills/create-game/SKILL.md) and [`.agents/skills/create-game/references/patterns-and-pitfalls.md`](../../../.agents/skills/create-game/references/patterns-and-pitfalls.md).
2. Scaffold the dual-ship boilerplate (`:games:<id>`, `:apps:<id>`, Hub wiring, `settings.gradle.kts`, `versions.properties`, adaptive launcher background, changelog, and starter 4-locale strings):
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
3. Implement game rules/models/controller/sync, Compose Pill UI, TV scoreboard, custom vector icons (`ic_<id>_icon.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`), 4-locale strings (`en`, `de`, `es`, `fr`), and unit tests.
4. Run `:games:<id>:testDebugUnitTest`, `:apps:<id>:assembleDebug`, and `:apps:hub:assembleDebug`.
5. Run `syncVersionsDoc`, bump `:apps:hub` (`minor`), run `checkVersions`, and commit locally.
