package com.scoredeck.hub

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.commander.CommanderPlugin
import com.scoredeck.games.flipseven.Flip7Plugin
import com.scoredeck.games.kniffel.KniffelPlugin
import com.scoredeck.games.scrabble.ScrabblePlugin
import com.scoredeck.games.skullking.SkullKingPlugin
import com.scoredeck.games.skyjo.SkyjoPlugin
import com.scoredeck.games.sushigo.SushiGoPlugin
import com.scoredeck.games.wizard.WizardPlugin
import com.scoredeck.games.sixnimmt.SixNimmtPlugin

/**
 * Central catalog of all reusable `:games:*` plugins bundled in the All-in-One ScoreDeck Hub app.
 *
 * To add a new game to the Hub:
 * 1. Add `implementation(project(":games:<name>"))` in `apps/hub/build.gradle.kts`.
 * 2. Append its [GameTrackerPlugin] to [allPlugins] below.
 */
object GameRegistry {
    val allPlugins: List<GameTrackerPlugin> = listOf(
        Flip7Plugin,
        WizardPlugin,
        ScrabblePlugin,
        SushiGoPlugin,
        CommanderPlugin,
        KniffelPlugin,
        SkullKingPlugin,
        SkyjoPlugin,
        SixNimmtPlugin
    )
}
