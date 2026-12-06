package com.scoredeck.poker

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.poker.PokerPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone Poker Tracker & Pot Calculator app.
 *
 * Mounts only [PokerPlugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(PokerPlugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
