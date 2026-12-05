package com.scoredeck.core.model

import kotlin.random.Random

/**
 * Pure list-ordering operations for rearranging a [PlayerGroup]'s players before a match.
 */
object PlayerOrder {

    /**
     * Reorders [players] to match [orderedIds].
     * Unknown or duplicate IDs are ignored; any player missing from [orderedIds] is appended
     * in its original relative order.
     */
    fun reorder(players: List<Player>, orderedIds: List<String>): List<Player> {
        if (players.size <= 1 || orderedIds.isEmpty()) return players
        val byId = players.associateBy { it.id }
        val seen = HashSet<String>(players.size)
        return buildList(players.size) {
            orderedIds.forEach { id ->
                val player = byId[id]
                if (player != null && seen.add(id)) {
                    add(player)
                }
            }
            players.forEach { player ->
                if (seen.add(player.id)) {
                    add(player)
                }
            }
        }
    }

    /** Moves the player at [fromIndex] to [toIndex]. Out-of-bounds or no-op calls return [players]. */
    fun move(players: List<Player>, fromIndex: Int, toIndex: Int): List<Player> {
        if (fromIndex == toIndex) return players
        if (fromIndex !in players.indices || toIndex !in players.indices) return players
        val mutable = players.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    /** Swaps the players at [indexA] and [indexB]. Out-of-bounds or no-op calls return [players]. */
    fun swap(players: List<Player>, indexA: Int, indexB: Int): List<Player> {
        if (indexA == indexB) return players
        if (indexA !in players.indices || indexB !in players.indices) return players
        val mutable = players.toMutableList()
        val temp = mutable[indexA]
        mutable[indexA] = mutable[indexB]
        mutable[indexB] = temp
        return mutable
    }

    /**
     * Returns a shuffled copy of [players]. When there are 2+ players, retries a few times
     * (or swaps if needed) so tapping Shuffle always produces a visibly different order.
     */
    fun shuffled(players: List<Player>, random: Random = Random.Default): List<Player> {
        if (players.size < 2) return players
        val originalIds = players.map { it.id }
        repeat(8) {
            val candidate = players.shuffled(random)
            if (candidate.map { it.id } != originalIds) {
                return candidate
            }
        }
        return swap(players, 0, 1)
    }

    /** Returns a copy of [group] with its players reordered according to [orderedIds]. */
    fun applyToGroup(group: PlayerGroup, orderedIds: List<String>): PlayerGroup {
        val reordered = reorder(group.players, orderedIds)
        return if (reordered == group.players) group else group.copy(players = reordered)
    }
}
