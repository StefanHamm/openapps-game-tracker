package com.scoredeck.scrabble

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.scrabble.ScrabblePlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone Scrabble Score Tracker app.
 *
 * Mounts only [ScrabblePlugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(ScrabblePlugin)

    override val appTitle: String
        get() = getString(R.string.app_name)

    override val appSubtitle: String
        get() = getString(R.string.app_tagline)

    override val versionLabel: String
        get() = getString(R.string.scrabble_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
}
