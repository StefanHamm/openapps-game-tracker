package com.scoredeck.template

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Verifies the generic round-based counter rules in TemplateGameViewModel:
 * - Cumulative score and per-round delta tracking (positive and negative points)
 * - Multi-round booking and multi-step rollback via previousRound
 * - Ranking, leader detection, tie handling in CompletedMatchRecord, and rematch reset
 */
class TemplateScoringRulesTest {

    private val threePlayerGroup = PlayerGroup(
        id = "g_tpl",
        name = "Game Night",
        accentColorHex = 0xFF4F46E5,
        players = listOf(
            Player(id = "p1", name = "Alice", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Bob", colorHex = 0xFF059669),
            Player(id = "p3", name = "Cara", colorHex = 0xFFD97706)
        )
    )

    @Test
    fun `cumulative scoring tracks positive and negative deltas across rounds and rolls back cleanly`() {
        val vm = TemplateGameViewModel()
        vm.startMatch(threePlayerGroup, targetScore = 50)
        assertNull(vm.match.value!!.leaderId())

        // Zero delta is a no-op
        vm.addPoints("p1", 0)
        assertEquals(0, vm.match.value!!.scores["p1"])
        assertEquals(0, vm.match.value!!.roundDeltas["p1"])

        // Round 1: p1 = +15, p2 = -5, p3 = +10
        vm.addPoints("p1", 10)
        vm.addPoints("p1", 5)
        vm.addPoints("p2", -5)
        vm.addPoints("p3", 10)
        assertEquals("p1", vm.match.value!!.leaderId())
        vm.nextRound()

        // Round 2: p1 = +5 (total 20), p2 = +25 (total 20), p3 = -15 (total -5)
        vm.addPoints("p1", 5)
        vm.addPoints("p2", 25)
        vm.addPoints("p3", -15)
        assertEquals(20, vm.match.value!!.scores["p1"])
        assertEquals(20, vm.match.value!!.scores["p2"])
        assertEquals(-5, vm.match.value!!.scores["p3"])
        vm.nextRound()

        // Round 3 draft points discarded on previousRound(), restoring Round 2
        vm.addPoints("p3", 100)
        vm.previousRound()
        val backAtRound2 = vm.match.value!!
        assertEquals(2, backAtRound2.round)
        assertEquals(20, backAtRound2.scores["p1"])
        assertEquals(20, backAtRound2.scores["p2"])
        assertEquals(-5, backAtRound2.scores["p3"])
        assertEquals(5, backAtRound2.roundDeltas["p1"])
        assertEquals(25, backAtRound2.roundDeltas["p2"])
        assertEquals(-15, backAtRound2.roundDeltas["p3"])

        // Second previousRound() restores Round 1 accurately
        vm.previousRound()
        val backAtRound1 = vm.match.value!!
        assertEquals(1, backAtRound1.round)
        assertEquals(15, backAtRound1.scores["p1"])
        assertEquals(-5, backAtRound1.scores["p2"])
        assertEquals(10, backAtRound1.scores["p3"])
    }

    @Test
    fun `match record exports tied winners and sum of round deltas equals final scores`() {
        val vm = TemplateGameViewModel()
        vm.startMatch(threePlayerGroup, targetScore = 30)

        // Round 1: p1=10, p2=15, p3=5
        vm.addPoints("p1", 10)
        vm.addPoints("p2", 15)
        vm.addPoints("p3", 5)
        vm.nextRound()

        // Round 2 (in progress): p1=+20 (30), p2=+15 (30), p3=+5 (10)
        vm.addPoints("p1", 20)
        vm.addPoints("p2", 15)
        vm.addPoints("p3", 5)

        val record = vm.match.value!!.toMatchRecord("Counter", completedAtEpochMs = 1000L, isLive = false)!!
        assertEquals(setOf("p1", "p2"), record.winnerIds.toSet())
        assertEquals(30, record.finalScores["p1"])
        assertEquals(30, record.finalScores["p2"])
        assertEquals(10, record.finalScores["p3"])
        threePlayerGroup.players.forEach { player ->
            val roundSum = record.rounds.sumOf { it.deltas[player.id] ?: 0 }
            assertEquals(record.finalScores[player.id], roundSum)
        }

        // Rematch clears all scores and history while preserving players and targetScore
        vm.rematch()
        val reset = vm.match.value!!
        assertEquals(1, reset.round)
        assertEquals(30, reset.targetScore)
        assertEquals(0, reset.scores["p1"])
        assertEquals(0, reset.scores["p2"])
        assertEquals(0, reset.scores["p3"])
        assertNull(reset.leaderId())
    }
}
