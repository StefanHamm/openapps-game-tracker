package com.scoredeck.spynet

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.spynet.SpyNetPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(SpyNetPlugin)

    override val appTitle: String
        get() = getString(R.string.app_name)

    override val appSubtitle: String
        get() = getString(R.string.app_tagline)

    override val versionLabel: String
        get() = getString(R.string.spynet_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
}
