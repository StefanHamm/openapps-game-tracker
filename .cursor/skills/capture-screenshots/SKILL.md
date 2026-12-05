---
name: capture-screenshots
description: >-
  Captures emulator screenshots of ScoreDeck game counters across locales
  (en, de, es, fr), screen widths (392dp, 360dp), and font scales, and
  automatically flags wrapped labels, sibling collisions, and off-screen
  clipping. Use whenever the user asks for screenshots, wants to visually
  inspect counters, or after UI layout/copy changes to verify fixes.
---

# Capture ScoreDeck Counter Screenshots

Use [`scripts/capture-screenshots.ps1`](../../../scripts/capture-screenshots.ps1) to capture real rendered screenshots of `:apps:hub` on a headless Android emulator with automatic layout-anomaly detection.

The script automatically:
- Discovers all `:games:*` modules from `settings.gradle.kts` and reads localized UI labels from `strings.xml`.
- Reuses an online `emulator-*` or boots a headless compact AVD (`Pixel_3a*` preferred) — it never touches connected physical phones unless `-Serial` is explicitly passed.
- Switches per-app locales (`cmd locale set-app-locales`), logical widths (`wm density`), and `font_scale`, and always restores them in a `finally` block.
- Inspects every captured `uiautomator` tree for `WRAPPED_LABEL`, `SIBLING_COLLISION`, and `CLIPPED_OFFSCREEN`, writing PNGs + `report.json` + `report.md`.

## Common Commands

```powershell
# List discovered games, AVDs, and running emulators
.\scripts\capture-screenshots.ps1 -List

# Fast targeted audit (e.g. Scrabble in EN & DE at 392dp and compact 360dp)
.\scripts\capture-screenshots.ps1 -Games scrabble -Locales en,de -Widths 392,360 -SkipBuild

# Full visual sweep across all counters in German at 392dp
.\scripts\capture-screenshots.ps1 -Games all -Locales de -Widths 392 -SkipBuild

# Iterative UI fix loop: keep the headless emulator alive between rebuilds
.\scripts\capture-screenshots.ps1 -Games scrabble,commander -Locales de -Widths 360 -KeepEmulator
# ...edit UI code, then re-run (builds :apps:hub:assembleDebug and reuses running emulator):
.\scripts\capture-screenshots.ps1 -Games scrabble,commander -Locales de -Widths 360 -StopEmulator
```

## Verification Workflow

1. Pass `-OutputDir` to write PNGs, `report.json`, and `report.md` (defaults to `build/screenshots/<timestamp>`, which is gitignored).
2. Read `report.json` to inspect flagged `WRAPPED_LABEL`, `SIBLING_COLLISION`, and `CLIPPED_OFFSCREEN` anomalies.
3. Visually inspect the generated PNGs to catch single-line ellipsis truncation (`...`) and alignment issues.
4. Omit `-KeepEmulator` (or pass `-StopEmulator` on the final run) so the headless emulator shuts down cleanly.
