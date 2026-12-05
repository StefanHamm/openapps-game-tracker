package com.scoredeck.spynet

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.spynet.SpyNetPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(SpyNetPlugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
