package com.scoredeck.template

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateGameViewModelTest {

    private val sampleGroup = PlayerGroup(
        id = "g1",
        name = "Card Crew",
        accentColorHex = 0xFF4F46E5,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Maya", colorHex = 0xFF059669)
        )
    )

    @Test
    fun `next round books whole round and previous round restores it cleanly`() {
        val viewModel = TemplateGameViewModel()
        viewModel.startMatch(sampleGroup, targetScore = 100)
        assertFalse(viewModel.match.value!!.canGoToPreviousRound)

        // Round 1
        viewModel.addPoints("p1", 10)
        viewModel.addPoints("p2", 5)
        viewModel.nextRound()

        val round2 = viewModel.match.value!!
        assertEquals(2, round2.round)
        assertTrue(round2.canGoToPreviousRound)
        assertEquals(10, round2.scores["p1"])
        assertEquals(5, round2.scores["p2"])
        assertEquals(0, round2.roundDeltas["p1"])
        assertEquals(0, round2.roundDeltas["p2"])

        // Enter draft points in Round 2, then step back to Round 1
        viewModel.addPoints("p1", 7)
        viewModel.previousRound()

        val restoredRound1 = viewModel.match.value!!
        assertEquals(1, restoredRound1.round)
        assertFalse(restoredRound1.canGoToPreviousRound)
        assertEquals(10, restoredRound1.scores["p1"])
        assertEquals(5, restoredRound1.scores["p2"])
        assertEquals(10, restoredRound1.roundDeltas["p1"])
        assertEquals(5, restoredRound1.roundDeltas["p2"])

        // Adjust Round 1 and re-book
        viewModel.addPoints("p1", -5)
        assertEquals(5, viewModel.match.value?.scores?.get("p1"))
        assertEquals(5, viewModel.match.value?.roundDeltas?.get("p1"))
        viewModel.nextRound()
        assertEquals(2, viewModel.match.value?.round)
        assertEquals(5, viewModel.match.value?.scores?.get("p1"))
        assertEquals(5, viewModel.match.value?.history?.first()?.deltas?.get("p1"))
    }
}
