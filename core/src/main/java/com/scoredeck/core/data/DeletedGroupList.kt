package com.scoredeck.core.data

import com.scoredeck.core.model.PlayerGroup

data class GroupLists(
    val groups: List<PlayerGroup>,
    val deletedGroups: List<PlayerGroup>
)

/**
 * Recently deleted groups stay restorable until the user puts one back,
 * removes it for good, or newer deletions push it past [MAX_KEPT].
 */
object DeletedGroupList {
    const val MAX_KEPT = 8

    fun delete(
        groups: List<PlayerGroup>,
        deletedGroups: List<PlayerGroup>,
        groupId: String
    ): GroupLists {
        val removed = groups.firstOrNull { it.id == groupId }
            ?: return GroupLists(groups, sanitize(groups, deletedGroups))
        val remaining = groups.filterNot { it.id == groupId }
        return GroupLists(
            groups = remaining,
            deletedGroups = sanitize(remaining, listOf(removed) + deletedGroups)
        )
    }

    fun restore(
        groups: List<PlayerGroup>,
        deletedGroups: List<PlayerGroup>,
        groupId: String
    ): GroupLists {
        val restored = deletedGroups.firstOrNull { it.id == groupId }
            ?: return GroupLists(groups, sanitize(groups, deletedGroups))
        val nextDeleted = deletedGroups.filterNot { it.id == groupId }
        if (groups.any { it.id == restored.id }) {
            return GroupLists(groups, sanitize(groups, nextDeleted))
        }
        return GroupLists(
            groups = listOf(restored) + groups,
            deletedGroups = sanitize(listOf(restored) + groups, nextDeleted)
        )
    }

    fun forget(
        groups: List<PlayerGroup>,
        deletedGroups: List<PlayerGroup>,
        groupId: String
    ): GroupLists = GroupLists(groups, deletedGroups.filterNot { it.id == groupId })

    fun upsert(
        groups: List<PlayerGroup>,
        deletedGroups: List<PlayerGroup>,
        group: PlayerGroup
    ): GroupLists {
        val updated = if (groups.any { it.id == group.id }) {
            groups.map { if (it.id == group.id) group else it }
        } else {
            listOf(group) + groups
        }
        return GroupLists(updated, sanitize(updated, deletedGroups))
    }

    fun sanitize(groups: List<PlayerGroup>, deletedGroups: List<PlayerGroup>): List<PlayerGroup> {
        val activeIds = groups.mapTo(HashSet()) { it.id }
        return deletedGroups
            .filter { it.id !in activeIds }
            .distinctBy { it.id }
            .take(MAX_KEPT)
    }
}
