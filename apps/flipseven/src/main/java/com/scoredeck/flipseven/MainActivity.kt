package com.scoredeck.flipseven

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.flipseven.Flip7Plugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone Flip 7 Score Tracker app.
 *
 * Mounts only [Flip7Plugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(Flip7Plugin)

    override val appTitle: String
        get() = getString(R.string.app_name)

    override val appSubtitle: String
        get() = getString(R.string.app_tagline)

    override val versionLabel: String
        get() = getString(R.string.flip7_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
}
