---
name: bump-module-version
description: >-
  Detects which ScoreDeck modules need a version bump and applies it with
  Gradle versionImpact and bumpVersion. Use when changing shipping code under
  apps, games, core, stats, or sync, or when the user mentions version bumps,
  versionCode, versions.properties, VERSIONS.md, or a release tag.
---

# Bump ScoreDeck module versions

Modules are versioned only through Gradle. The source of truth is `versions.properties`. `VERSIONS.md` is generated from it. Do not hand-edit either file, except the initial `0.1.0` keys for a module you just added (`versionCode=1` on apps), followed by `syncVersionsDoc`.

On Windows run `.\gradlew.bat`. Elsewhere run `./gradlew`. Examples below use `gradlew`.

## Workflow

1. Finish the code change.
2. Run `gradlew versionImpact`.
3. Bump every module whose action is `BUMP`. Skip `REVIEW`, `COMMIT`, `NEW`, and `CLEAN`.
4. Run `gradlew checkVersions`.
5. Stage and commit the code changes together with `versions.properties`, `VERSIONS.md`, and any updated `apps/*/CHANGELOG.md` files (unless the user asked not to commit). Do not push or create git tags unless asked.
6. Tell the user the commit hash/message and which modules moved, from which version, to which version, and why.

Do this without asking. If the user said not to bump, stop after reporting what `versionImpact` would have bumped. If the user said not to commit, leave the changes and bumps uncommitted.

## What each row means

| Status | Action | Decision |
| :--- | :--- | :--- |
| `CHANGED` | `BUMP` | That module's own shipping files changed. Choose a SemVer part from the rubric. |
| `DEPENDENCY` | `BUMP` (apps) or `REVIEW` (libraries, trackers) | An app must get a `patch` bump so `versionCode` increases. A library or tracker was not edited; leave it. |
| `BUILD_CONFIG` | `BUMP` (apps) or `REVIEW` (libraries, trackers) | Same as `DEPENDENCY`. Shared files: `gradle/libs.versions.toml`, root `build.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`. |
| `BUMPED` | `COMMIT` | Already bumped and not committed. Leave the version as-is and commit it together with the code changes (unless the user asked not to commit). |
| `NEW` | `NONE` | No committed baseline. The number in `versions.properties` is the initial version. |
| `CLEAN` | `NONE` | No shipping change since the last bump. |

`src/test`, `src/androidTest`, and `*.md` never count as shipping changes.

Bump order: `:core`, `:cast`, `:stats`, `:sync`, `:games:*`, then `:apps:*`. One bump per module. The second `bumpVersion` for the same module replaces the pending bump (version, app `versionCode`, and the history line) instead of stacking. Never pass `-Pstack=true` unless the user explicitly wants two releases in one change set.

## SemVer part

Apply this to the module that actually changed. Apps that only absorb a dependency or Gradle config change always use `patch`.

- **patch** — bugfix, copy, theme, translation, or internal refactor with the same behavior.
- **minor** — new user-facing feature, or a new API existing callers can ignore.
- **major** — breaking `GameTrackerPlugin` / controller contract, a sync protocol peers on the previous version cannot speak, or match data already saved on device cannot be read.

Stay on `0.x.y` until the user asks for a `1.0.0` release. If patch vs minor is unclear, use patch.

## Commands

```bash
gradlew versionImpact
gradlew versionImpact -Pverbose=true
gradlew bumpVersion -Pmodule=core -Ppart=patch -Pnote='Fix pill contrast in dark theme'
gradlew bumpVersion -Pmodule=games/flipseven -Ppart=minor -Pnote='Add round-end bonus scoring'
gradlew bumpVersion -Pmodule=apps/hub -Ppart=patch -Pnote='Ship core contrast fix'
gradlew checkVersions
```

Module keys accept `apps/hub` or `apps.hub`. Keep notes free of single quotes. On PowerShell, wrap the note in single quotes.

## App changelog

For `:apps:*`, `-Pnote` is the user-facing changelog line. `bumpVersion` writes it to `apps/<name>/CHANGELOG.md` as:

```markdown
## [0.1.1] - 2026-12-04

- What changed for someone using this app.
```

The same note is appended in `VERSIONS.md`. Library and tracker bumps are recorded only in `VERSIONS.md`. Do not edit `CHANGELOG.md` by hand. Replacing a pending bump removes that version's changelog section and writes the new one. `checkVersions` fails if the current app version has no section.

To correct a pending bump's part or note, run `bumpVersion` again. It recomputes from the committed version (or from the pre-bump version if that key is not in `HEAD` yet).

`-PsetVersion=x.y.z` sets an explicit version instead of a part. `-PfailOnPending=true` makes `versionImpact` fail while any `BUMP` row remains.

## Adding a module

1. Add `name.versionName=0.1.0` to `versions.properties`. Apps also get `name.versionCode=1`.
2. Run `gradlew syncVersionsDoc`.
3. Do not bump that initial version in the same change that introduces the module.
