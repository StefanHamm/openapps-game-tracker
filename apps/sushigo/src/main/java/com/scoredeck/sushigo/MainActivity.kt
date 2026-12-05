package com.scoredeck.sushigo

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.sushigo.SushiGoPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone Sushi Go! Score Tracker app.
 *
 * Mounts only [SushiGoPlugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(SushiGoPlugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
