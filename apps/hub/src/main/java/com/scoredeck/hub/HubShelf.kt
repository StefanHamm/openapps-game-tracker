package com.scoredeck.hub

/**
 * Ordered list of game ids the Hub overview shows.
 * The overview starts empty; players add counters from search and rearrange or remove them later.
 */
object HubShelf {

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
    }

    fun encode(ids: List<String>): String = ids.distinct().joinToString(separator = "\n")

    fun add(current: List<String>, id: String, catalogIds: Set<String>): List<String> {
        val trimmed = id.trim()
        if (trimmed.isEmpty() || trimmed !in catalogIds || trimmed in current) return current
        return current + trimmed
    }

    fun remove(current: List<String>, id: String): List<String> {
        if (id !in current) return current
        return current.filterNot { it == id }
    }

    fun move(current: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (fromIndex == toIndex) return current
        if (fromIndex !in current.indices || toIndex !in current.indices) return current
        val reordered = current.toMutableList()
        val item = reordered.removeAt(fromIndex)
        reordered.add(toIndex, item)
        return reordered
    }

    /** Reorders [current] to match [orderedIds], dropping unknown entries and appending any missing ones. */
    fun reorder(current: List<String>, orderedIds: List<String>): List<String> {
        if (current.size <= 1) return current
        val allowed = current.toSet()
        val kept = orderedIds.filter { it in allowed }.distinct()
        val missing = current.filter { it !in kept }
        val next = kept + missing
        return if (next == current) current else next
    }

    /** Keeps a saved game id only when that counter is still bundled. */
    fun acceptLastPlayed(id: String?, catalogIds: Set<String>): String? {
        val trimmed = id?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed !in catalogIds) return null
        return trimmed
    }

    /** Keeps saved order and drops ids that are no longer in the bundled catalog. */
    fun reconcile(saved: List<String>, catalogIds: Collection<String>): List<String> {
        val known = catalogIds.toSet()
        return saved.filter { it in known }.distinct()
    }

    fun matchesQuery(title: String, tagline: String, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return title.contains(needle, ignoreCase = true) ||
            tagline.contains(needle, ignoreCase = true)
    }
}
