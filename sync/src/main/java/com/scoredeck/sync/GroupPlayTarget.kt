package com.scoredeck.sync

/**
 * Which game the Groups Play button should start.
 *
 * An open game wins, then the last game the player actually opened.
 * A single-game app uses that game. Several games and no history stays unresolved
 * so Play does not silently open whichever plugin is registered first.
 */
object GroupPlayTarget {
    fun resolve(
        selectedGameId: String?,
        lastPlayedGameId: String?,
        pluginIds: List<String>
    ): String? {
        val known = pluginIds.toSet()
        selectedGameId?.takeIf { it in known }?.let { return it }
        lastPlayedGameId?.takeIf { it in known }?.let { return it }
        return pluginIds.singleOrNull()
    }
}
