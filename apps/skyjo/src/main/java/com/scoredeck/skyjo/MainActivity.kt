package com.scoredeck.skyjo

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.skyjo.SkyjoPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone Skyjo score tracker app.
 *
 * Mounts only [SkyjoPlugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(SkyjoPlugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
