package com.scoredeck.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.random.Random

class PlayerOrderTest {

    private val alice = Player(id = "p1", name = "Alice", colorHex = 0xFFEF4444)
    private val bob = Player(id = "p2", name = "Bob", colorHex = 0xFF3B82F6)
    private val carol = Player(id = "p3", name = "Carol", colorHex = 0xFF10B981)
    private val dave = Player(id = "p4", name = "Dave", colorHex = 0xFFF59E0B)
    private val fourPlayers = listOf(alice, bob, carol, dave)

    @Test
    fun reorderFollowsProvidedIds() {
        val result = PlayerOrder.reorder(fourPlayers, listOf("p3", "p1", "p4", "p2"))
        assertEquals(listOf(carol, alice, dave, bob), result)
    }

    @Test
    fun reorderIgnoresUnknownAndDuplicateIdsAndAppendsMissing() {
        val result = PlayerOrder.reorder(fourPlayers, listOf("unknown", "p4", "p4", "p2"))
        assertEquals(listOf(dave, bob, alice, carol), result)
    }

    @Test
    fun moveRelocatesPlayer() {
        assertEquals(listOf(bob, carol, alice, dave), PlayerOrder.move(fourPlayers, 0, 2))
        assertEquals(listOf(dave, alice, bob, carol), PlayerOrder.move(fourPlayers, 3, 0))
    }

    @Test
    fun moveOutOfBoundsOrSameIndexIsNoOp() {
        assertSame(fourPlayers, PlayerOrder.move(fourPlayers, 1, 1))
        assertSame(fourPlayers, PlayerOrder.move(fourPlayers, -1, 2))
        assertSame(fourPlayers, PlayerOrder.move(fourPlayers, 0, 99))
    }

    @Test
    fun swapExchangesTwoPositions() {
        assertEquals(listOf(alice, dave, carol, bob), PlayerOrder.swap(fourPlayers, 1, 3))
        assertSame(fourPlayers, PlayerOrder.swap(fourPlayers, 2, 2))
        assertSame(fourPlayers, PlayerOrder.swap(fourPlayers, -1, 1))
    }

    @Test
    fun shuffledProducesDifferentOrderWhenTwoOrMorePlayers() {
        val twoPlayers = listOf(alice, bob)
        val shuffledTwo = PlayerOrder.shuffled(twoPlayers, Random(42))
        assertEquals(listOf(bob, alice), shuffledTwo)

        val shuffledFour = PlayerOrder.shuffled(fourPlayers, Random(123))
        assertEquals(fourPlayers.toSet(), shuffledFour.toSet())
        assertNotEquals(fourPlayers, shuffledFour)
    }

    @Test
    fun applyToGroupOverwritesPlayerOrderAndAvoidsNoOpCopy() {
        val group = PlayerGroup(
            id = "g1",
            name = "Friday Crew",
            accentColorHex = 0xFF7C3AED,
            players = fourPlayers
        )

        val unchanged = PlayerOrder.applyToGroup(group, listOf("p1", "p2", "p3", "p4"))
        assertSame(group, unchanged)

        val updated = PlayerOrder.applyToGroup(group, listOf("p2", "p4", "p1", "p3"))
        assertEquals(group.id, updated.id)
        assertEquals(group.name, updated.name)
        assertEquals(listOf(bob, dave, alice, carol), updated.players)
    }
}
