package com.scoredeck.kniffel

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.kniffel.KniffelPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone Kniffel Score Pad app.
 *
 * Mounts only [KniffelPlugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(KniffelPlugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
