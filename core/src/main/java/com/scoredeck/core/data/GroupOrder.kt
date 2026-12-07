package com.scoredeck.core.data

import com.scoredeck.core.model.PlayerGroup

/**
 * Saved groups keep the order they are stored in. Holding a group on the Groups
 * screen rearranges that order.
 */
object GroupOrder {
    fun reorder(groups: List<PlayerGroup>, orderedIds: List<String>): List<PlayerGroup> {
        if (groups.size <= 1 || orderedIds.isEmpty()) return groups
        val byId = groups.associateBy { it.id }
        val seen = HashSet<String>(groups.size)
        val next = buildList(groups.size) {
            orderedIds.forEach { id ->
                val group = byId[id]
                if (group != null && seen.add(id)) add(group)
            }
            groups.forEach { group ->
                if (seen.add(group.id)) add(group)
            }
        }
        return if (next == groups) groups else next
    }

    fun move(ids: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (fromIndex == toIndex) return ids
        if (fromIndex !in ids.indices || toIndex !in ids.indices) return ids
        val reordered = ids.toMutableList()
        val item = reordered.removeAt(fromIndex)
        reordered.add(toIndex, item)
        return reordered
    }
}
