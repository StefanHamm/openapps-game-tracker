# ScoreDeck Agent Instructions

Follow these repository rules automatically on every task without waiting to be asked (unless the user explicitly opts out).

## 1. Auto-Commit Changes

After finishing a task that modifies repository files — including code changes, version bumps (`versions.properties`, `VERSIONS.md`, `apps/*/CHANGELOG.md`), build configuration, tests, or documentation — automatically create a local git commit before finishing.

- **Skip auto-committing** only if the user explicitly asked not to commit, or if relevant verification (builds, unit tests, or `checkVersions`) fails and the work is incomplete.
- **Keep code and version bumps atomic**: Run version bumps *before* committing so code changes, `versions.properties`, `VERSIONS.md`, and `apps/*/CHANGELOG.md` land in the same commit.
- **Stage carefully**: Inspect `git status` first. Stage only files belonging to the current task and its generated version/changelog updates. Do not include unrelated pre-existing dirty files unless the user asked to commit them, and never stage secrets or local artifacts (`local.properties`, `pulled_apks/`, etc.).
- **Write clear commit messages**: Summarize the change in the subject line; when version bumps are included, list the bumped modules and versions in the commit body.
- **Stay local**: Do **not** run `git push`, create git tags, amend existing commits, or rewrite history unless explicitly asked.
- **Report in summary**: Include the commit hash, subject, and any module version bumps in your final response.

Canonical rule: [`.cursor/rules/auto-commit.mdc`](.cursor/rules/auto-commit.mdc).

## 2. Module Version Bumps

When you change shipping code, bump each affected module before committing. Decide yourself; do not ask first. Versions live in `versions.properties` and `VERSIONS.md` and must be changed only through Gradle (`.\gradlew.bat` on Windows, `./gradlew` elsewhere).

Skip bumping when the edit is test-only or markdown-only, when adding a new module at its initial `0.1.0`, or when the user asked not to bump.

1. Run `versionImpact`.
2. Bump every module marked `BUMP` (libraries and trackers `:core`, `:cast`, `:stats`, `:sync`, `:games:*` before `:apps:*`):
   - `CHANGED` + `BUMP`: `patch` (fix/copy/theme/same behavior), `minor` (backward-compatible feature), `major` (breaking contract/sync protocol/saved data). When unsure between patch and minor, use `patch`.
   - `DEPENDENCY` or `BUILD_CONFIG` + `BUMP`: app modules only, always `patch`.
   - `REVIEW`, `NEW`, `CLEAN`: do not bump.
   - `BUMPED` (`COMMIT`): already bumped in this working tree; leave the version as-is and commit it with the code changes.
3. Run:
   ```bash
   gradlew bumpVersion -Pmodule=apps/hub -Ppart=patch -Pnote='User-facing summary'
   ```
   For `:apps:*`, `-Pnote` is written as the user-facing line in `apps/<name>/CHANGELOG.md` and `VERSIONS.md`. Do not pass `-Pstack=true`.
4. Run `checkVersions`.
5. Commit the code changes together with `versions.properties`, `VERSIONS.md`, and updated `apps/*/CHANGELOG.md` files.

Canonical rule & full rubric: [`.cursor/rules/module-versioning.mdc`](.cursor/rules/module-versioning.mdc) and [`.cursor/skills/bump-module-version/SKILL.md`](.cursor/skills/bump-module-version/SKILL.md).

## 3. Dual-Ship Game Architecture

Every game counter / score tracker must ship **both** as a reusable library (`:games:<game>`, bundled in `:apps:hub`) and as a standalone app (`:apps:<game>`). Use the `create-game` skill ([`.agents/skills/create-game/SKILL.md`](.agents/skills/create-game/SKILL.md)) and its scaffolding script (`.agents/skills/create-game/scripts/scaffold-game.ps1`) when adding a new game. See [`.cursor/rules/game-app-architecture.mdc`](.cursor/rules/game-app-architecture.mdc) for the complete checklist.

## 4. Visual Screenshot Capture & Layout Audit

When asked for screenshots or verifying UI layout/text wrapping across counters, use [`scripts/capture-screenshots.ps1`](scripts/capture-screenshots.ps1) (skill: [`.agents/skills/capture-screenshots/SKILL.md`](.agents/skills/capture-screenshots/SKILL.md)). It runs `:apps:hub` on a headless emulator across locales (`en`, `de`, `es`, `fr`), widths (`392`, `360`), and font scales, outputs PNGs + `report.json` + `report.md`, and flags wrapped labels, sibling overlaps, and off-screen clipping without touching connected physical phones.
