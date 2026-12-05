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

Run outside the sandbox (since ADB and the Android emulator require loopback/hypervisor access):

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

## Presenting Screenshots to the User

1. Pass `-OutputDir "<Artifact Directory Path>\screenshots"` so PNGs land directly in the conversation artifact directory and can be embedded in a markdown artifact without copying.
2. Read `<OutputDir>\report.json` first to see which screenshots were flagged with layout anomalies (`WRAPPED_LABEL`, `SIBLING_COLLISION`, `CLIPPED_OFFSCREEN`).
3. Open the relevant PNGs with `read_file` to visually verify wrapping, ellipsized buttons (`...`), and spacing (some truncated single-line texts only show visually).
4. Always stop a script-booted emulator when finished (omit `-KeepEmulator`, or pass `-StopEmulator` on the final run).
