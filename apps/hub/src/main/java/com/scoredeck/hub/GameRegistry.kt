package com.scoredeck.hub

import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.games.flipseven.Flip7Plugin

/**
 * Central catalog of all reusable `:games:*` plugins bundled in the All-in-One ScoreDeck Hub app.
 *
 * To add a new game to the Hub:
 * 1. Add `implementation(project(":games:<name>"))` in `apps/hub/build.gradle.kts`.
 * 2. Append its [GameTrackerPlugin] to [allPlugins] below.
 */
object GameRegistry {
    val allPlugins: List<GameTrackerPlugin> = listOf(
        Flip7Plugin
    )
}
