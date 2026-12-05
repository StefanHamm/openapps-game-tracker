package com.scoredeck.commander

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.commander.CommanderPlugin
import com.scoredeck.sync.SyncedScoreDeckActivity

class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = listOf(CommanderPlugin)

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE
}
