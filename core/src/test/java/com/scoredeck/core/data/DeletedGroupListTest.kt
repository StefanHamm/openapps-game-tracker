package com.scoredeck.core.data

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletedGroupListTest {

    @Test
    fun delete_movesGroupToFrontOfRecentlyDeleted() {
        val friday = group("friday", "Friday Card Crew")
        val family = group("family", "Family Table")

        val next = DeletedGroupList.delete(listOf(friday, family), emptyList(), "friday")

        assertEquals(listOf(family), next.groups)
        assertEquals(listOf(friday), next.deletedGroups)
        assertEquals(friday.players, next.deletedGroups.single().players)
    }

    @Test
    fun delete_unknownId_leavesListsUntouched() {
        val friday = group("friday", "Friday Card Crew")
        val next = DeletedGroupList.delete(listOf(friday), emptyList(), "missing")
        assertEquals(listOf(friday), next.groups)
        assertTrue(next.deletedGroups.isEmpty())
    }

    @Test
    fun delete_sameGroupTwice_keepsASingleCopy() {
        val friday = group("friday", "Friday Card Crew")
        val once = DeletedGroupList.delete(listOf(friday), emptyList(), "friday")
        val twice = DeletedGroupList.delete(once.groups, once.deletedGroups, "friday")
        assertEquals(listOf(friday), twice.deletedGroups)
    }

    @Test
    fun delete_dropsTheOldestPastTheCap() {
        val existing = List(DeletedGroupList.MAX_KEPT) { index ->
            group("old-$index", "Old $index")
        }
        val newest = group("newest", "Newest")
        val next = DeletedGroupList.delete(listOf(newest), existing, "newest")

        assertEquals(DeletedGroupList.MAX_KEPT, next.deletedGroups.size)
        assertEquals("newest", next.deletedGroups.first().id)
        assertEquals("old-${DeletedGroupList.MAX_KEPT - 2}", next.deletedGroups.last().id)
    }

    @Test
    fun restore_putsTheSameGroupBackAtTheFront() {
        val friday = group("friday", "Friday Card Crew")
        val family = group("family", "Family Table")
        val next = DeletedGroupList.restore(listOf(family), listOf(friday), "friday")

        assertEquals(listOf(friday, family), next.groups)
        assertTrue(next.deletedGroups.isEmpty())
        assertEquals(friday.players.map { it.id }, next.groups.first().players.map { it.id })
    }

    @Test
    fun restore_whenAlreadySaved_onlyRemovesTheDeletedCopy() {
        val friday = group("friday", "Friday Card Crew")
        val next = DeletedGroupList.restore(listOf(friday), listOf(friday), "friday")
        assertEquals(listOf(friday), next.groups)
        assertTrue(next.deletedGroups.isEmpty())
    }

    @Test
    fun forget_removesOnlyThatDeletedGroup() {
        val friday = group("friday", "Friday Card Crew")
        val family = group("family", "Family Table")
        val next = DeletedGroupList.forget(emptyList(), listOf(friday, family), "friday")
        assertEquals(listOf(family), next.deletedGroups)
    }

    @Test
    fun upsert_dropsAMatchingDeletedCopy() {
        val friday = group("friday", "Friday Card Crew")
        val renamed = friday.copy(name = "Friday Night")
        val next = DeletedGroupList.upsert(emptyList(), listOf(friday), renamed)
        assertEquals(listOf(renamed), next.groups)
        assertTrue(next.deletedGroups.isEmpty())
    }

    private fun group(id: String, name: String) = PlayerGroup(
        id = id,
        name = name,
        accentColorHex = 0xFF4F46E5,
        players = listOf(
            Player(id = "$id-a", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "$id-b", name = "Maya", colorHex = 0xFF059669)
        )
    )
}
