package com.scoredeck.sync

/**
 * Decides which game a live host session should follow when the host opens a different counter.
 *
 * Browsing back to the library keeps the session on the game friends already joined.
 * Opening another installed game moves the session with them.
 */
object HostedGameFollow {
    fun gameToFollow(
        isHost: Boolean,
        previousGameId: String?,
        nextGameId: String?,
        knownGameIds: Set<String>
    ): String? {
        if (!isHost) return null
        if (nextGameId == null || nextGameId == previousGameId) return null
        if (nextGameId !in knownGameIds) return null
        return nextGameId
    }

    /**
     * Guest messages can arrive out of order when the host changes games.
     * A newer revision wins; an older one must not pull the phone back onto the previous game.
     */
    fun acceptGuestRevision(lastApplied: Long, incoming: Long): Boolean = incoming >= lastApplied
}
