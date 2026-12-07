package com.scoredeck.sixnimmt

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.sixnimmt.SixNimmtPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone 6 nimmt! score tracker app.
 *
 * Mounts only [SixNimmtPlugin] while automatically inheriting the shared :core Pill UI,
 * Groups, Themes, Multi-Language, Cast, and :sync Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(SixNimmtPlugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}