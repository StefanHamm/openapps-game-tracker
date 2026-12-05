package com.scoredeck.sync

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord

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

    /**
     * Starts [group] only when [controller] has no active match.
     * Refuses to overwrite an already-running match.
     */
    fun startIfIdle(
        controller: GameController,
        group: PlayerGroup,
        isSyncedGuest: Boolean = false,
        onDisconnectSync: () -> Unit = {}
    ): Boolean {
        if (controller.hasActiveMatch.value) return false
        val versionBefore = controller.stateVersion.value
        controller.startMatch(group)
        val started = controller.stateVersion.value != versionBefore
        if (started && isSyncedGuest) {
            onDisconnectSync()
        }
        return started
    }

    /**
     * Explicitly replaces [controller]'s current match with [group], optionally archiving
     * the previous match before replacing it and disconnecting guest sync if needed.
     */
    fun replaceMatch(
        controller: GameController,
        group: PlayerGroup,
        savePrevious: Boolean,
        isSyncedGuest: Boolean = false,
        onArchiveMatch: (CompletedMatchRecord) -> Unit = {},
        onDisconnectSync: () -> Unit = {}
    ): Boolean {
        val previousRecord = if (savePrevious && !isSyncedGuest) {
            controller.buildCompletedMatchRecord()
        } else {
            null
        }
        val versionBefore = controller.stateVersion.value
        controller.startMatch(group)
        val replaced = controller.stateVersion.value != versionBefore
        if (replaced) {
            if (isSyncedGuest) {
                onDisconnectSync()
            }
            if (previousRecord != null) {
                onArchiveMatch(previousRecord)
            }
        }
        return replaced
    }
}
