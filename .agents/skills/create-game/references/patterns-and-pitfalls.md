# ScoreDeck Game Patterns & Pitfalls Reference

Quick reference for building `:games:<id>` and `:apps:<id>` modules without scanning the entire codebase.

## Existing Game Accent Colors
Pick a visually distinct `accentColorHex` so the new game stands out on the Hub shelf:

| Game | `accentColorHex` | Color Family |
| :--- | :--- | :--- |
| `:games:flipseven` | `0xFF059669` | Emerald green |
| `:games:wizard` | `0xFF7C3AED` | Royal violet |
| `:games:scrabble` | `0xFFD97706` | Warm amber |
| `:games:sushigo` | `0xFFE11D48` | Bright rose |
| `:games:commander` | `0xFFD97706` | Amber gold |
| `:games:kniffel` | `0xFF2563EB` | Cobalt blue |
| `:games:skullking` | `0xFFB91C1C` | Deep pirate crimson |
| `:games:poker` (disabled) | `0xFF0F766E` | Casino teal |
| `:games:spynet` (disabled) | `0xFF0EA5E9` | Sky cyan |

Good unused options: Indigo (`0xFF4F46E5`), Burnt Orange (`0xFFEA580C`), Lime/Olive (`0xFF65A30D`), Fuchsia (`0xFFC026D3`), Deep Slate/Navy (`0xFF1D4ED8`), Cyan-Teal (`0xFF0891B2`).

## Shared `:core` UI Components
Import from `com.scoredeck.core.ui.components`:
- **Buttons**: `PrimaryPillButton`, `TonalPillButton`, `OutlinedPillButton`
- **Selection**: `PillSegmentedControl`, `SelectablePillChip`, `MetaPillBadge`
- **Players & Ordering**: `PlayerAvatarBadge`, `PlayerOrderPreviewSection` (always wire `onUpdateGroupOrder` when `playerOrderMatters = true`)
- **Dialogs**: `ScoreGuardDialog` (for discard-round / destructive confirmation)
- **TV / Cast**: `TvScaffold`, `CastTvWaiting`, `RankedScoreboardTv`, `planTvRoundWindow`, `formatSignedScore`, and palette tokens (`TvAccent`, `TvBorder`, `TvGold`, `TvMuted`, `TvNegative`, `TvPositive`, `TvSurface`, `TvSurfaceHighlight`, `TvSurfaceLeader`, `TvSurfaceMuted`, `TvText`)

## Shared `:core` Strings (`com.scoredeck.core.R as CoreR`)
Reuse these instead of duplicating strings per game:
- `game_player_range_badge`, `game_choose_group`, `game_no_groups_hint`, `game_go_to_groups`, `game_start_button`
- `game_live_stats`, `game_previous_round`, `game_next_round`, `game_round_label`, `game_leader_badge`
- `game_winner_title`, `game_finish_save`, `game_reset_scores`, `game_end`, `game_save_and_end`, `game_discard`
- `game_history_title`, `game_history_empty`
- `game_discard_round_title`, `game_discard_round_body`, `game_discard_round_confirm`
- `game_end_confirm_title`, `game_end_confirm_body`, `action_cancel`, `action_close`
- `sync_banner_hosting`, `sync_banner_view_only`, `sync_banner_collab`, `sync_banner_manage`
- `cast_tv_total`, `cast_tv_waiting`, `cast_tv_round_short`

## Vector Icon Geometry
- **Standalone Launcher (`apps/<id>/src/main/res/drawable/ic_launcher_foreground.xml`)**:
  - `108dp × 108dp`, `viewportWidth="108"`, `viewportHeight="108"`.
  - Keep primary artwork inside the 66dp circular safe zone (`x, y` in `21..87`).
- **In-App Shared Icon (`games/<id>/src/main/res/drawable/ic_<id>_icon.xml`)**:
  - `48dp × 48dp`, `viewportWidth="72"`, `viewportHeight="72"`.
  - Reuse the exact same paths from `ic_launcher_foreground.xml` wrapped in `<group android:translateX="-18" android:translateY="-18">` so it fills the 72×72 viewport with zero wasted adaptive-icon padding.
- **Monochrome (`apps/<id>/src/main/res/drawable/ic_launcher_monochrome.xml`)**:
  - `108dp × 108dp`, solid `#000000` silhouette (use `android:fillType="evenOdd"` for cutouts).

## Common Pitfalls to Avoid
1. **Do not repeat the game title** in launcher headers or live match cards — `ScoreDeckTopBar` renders `descriptor.titleRes` automatically in both `:apps:hub` and `:apps:<id>`.
2. **Respect `syncState.canEditScores` and `syncState.isGuest`**:
   - View-only guests must not see edit controls or be able to mutate state.
   - Guests with `allowGuestEdits = true` must send `RemoteAction` JSON via `onSendRemoteAction` rather than mutating the local controller directly.
   - Hide Host-only actions (`End Match`, `Save & Finish`) when `syncState.isGuest` is true.
3. **360dp / German & French text safety**:
   - Always set `maxLines = 1` + `overflow = TextOverflow.Ellipsis` (or `softWrap = false` on short numeric badges) on pills, segmented controls, and card headers.
   - German and French labels are often 25–40% longer than English — keep segmented-control and chip labels to 1–2 short words.
4. **Versioning discipline**:
   - Never hand-edit `VERSIONS.md`; always update it through `syncVersionsDoc` / `bumpVersion`.
   - New `:games:<id>` and `:apps:<id>` modules start at `0.1.0` (`versionCode=1`) and are **not** bumped in their initial commit.
   - Always bump `:apps:hub` (`minor`) when bundling a new game into the Hub, then run `checkVersions`.
   - Always include `apps/<id>/CHANGELOG.md` with a `## [0.1.0] - YYYY-MM-DD` section or `checkVersions` will fail.
5. **Bottom padding in `LazyColumn`**:
   - Use `contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp)` so the bottom cards clear the floating ScoreDeck pill navigation bar.
6. **Concurrent dirty files**:
   - Always check `git status` before committing and stage only files belonging to the new game and its version/changelog updates.
