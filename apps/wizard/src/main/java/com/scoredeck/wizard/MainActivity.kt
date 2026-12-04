package com.scoredeck.wizard

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.wizard.WizardPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * Standalone Wizard Score Tracker app.
 *
 * Mounts only [WizardPlugin] while automatically inheriting the shared `:core` Pill UI,
 * Groups, Themes, Multi-Language, Cast, and `:sync` Bluetooth/WLAN local multiplayer
 * (fully cross-compatible with the All-in-One ScoreDeck Hub app).
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(WizardPlugin)

    override val appTitle: String
        get() = getString(R.string.app_name)

    override val appSubtitle: String
        get() = getString(R.string.app_tagline)

    override val versionLabel: String
        get() = getString(R.string.wizard_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
}
