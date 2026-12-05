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

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
