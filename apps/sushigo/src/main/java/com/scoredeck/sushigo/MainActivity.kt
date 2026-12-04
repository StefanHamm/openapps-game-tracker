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

    override val appTitle: String
        get() = getString(R.string.app_name)

    override val appSubtitle: String
        get() = getString(R.string.app_tagline)

    override val versionLabel: String
        get() = getString(R.string.sushigo_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
}
