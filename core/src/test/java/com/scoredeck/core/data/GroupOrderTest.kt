package com.scoredeck.core.data

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GroupOrderTest {

    @Test
    fun reorder_appliesTheRequestedOrder() {
        val friday = group("friday")
        val family = group("family")
        val weekend = group("weekend")

        val next = GroupOrder.reorder(listOf(friday, family, weekend), listOf("weekend", "friday", "family"))

        assertEquals(listOf("weekend", "friday", "family"), next.map { it.id })
    }

    @Test
    fun reorder_appendsGroupsMissingFromTheRequestedOrder() {
        val friday = group("friday")
        val family = group("family")

        val next = GroupOrder.reorder(listOf(friday, family), listOf("family"))

        assertEquals(listOf("family", "friday"), next.map { it.id })
    }

    @Test
    fun reorder_ignoresUnknownAndDuplicateIds() {
        val friday = group("friday")
        val family = group("family")

        val next = GroupOrder.reorder(
            listOf(friday, family),
            listOf("missing", "family", "family", "friday")
        )

        assertEquals(listOf("family", "friday"), next.map { it.id })
    }

    @Test
    fun reorder_singleGroup_returnsTheSameList() {
        val friday = group("friday")
        val groups = listOf(friday)

        assertSame(groups, GroupOrder.reorder(groups, listOf("friday")))
    }

    @Test
    fun move_shiftsTheIdAndLeavesOtherPositionsInOrder() {
        assertEquals(
            listOf("b", "c", "a"),
            GroupOrder.move(listOf("a", "b", "c"), fromIndex = 0, toIndex = 2)
        )
    }

    @Test
    fun move_outOfBounds_returnsTheSameList() {
        val ids = listOf("a", "b")
        assertSame(ids, GroupOrder.move(ids, fromIndex = 0, toIndex = 4))
    }

    private fun group(id: String) = PlayerGroup(
        id = id,
        name = id,
        accentColorHex = 0xFF4F46E5,
        players = listOf(
            Player(id = "$id-a", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "$id-b", name = "Maya", colorHex = 0xFF059669)
        )
    )
}
