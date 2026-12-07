package com.scoredeck.games.skyjo

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyjoRulesScoringTest {

    private fun testGroup(vararg names: String): PlayerGroup = PlayerGroup(
        id = "g1",
        name = "Card Night",
        accentColorHex = 0xFF0284C7,
        players = names.mapIndexed { idx, name ->
            Player(id = "p${idx + 1}", name = name, colorHex = 0xFF0284C7)
        }
    )

    @Test
    fun finisherWithStrictlyLowestPositiveScore_isNotDoubled() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob", "Cara"))

        controller.setManualScore("p1", 6)
        controller.setManualScore("p2", 14)
        controller.setManualScore("p3", 9)
        controller.toggleFinisher("p1")

        val match = controller.match.value!!
        assertFalse(match.isDoubledInCurrentRound("p1"))
        assertEquals(6, match.roundScore("p1"))
        assertEquals(14, match.roundScore("p2"))
        assertEquals(9, match.roundScore("p3"))
    }

    @Test
    fun finisherBeatenByOpponent_doublesPositivePoints() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob", "Cara"))

        controller.setManualScore("p1", 12)
        controller.setManualScore("p2", 5)
        controller.setManualScore("p3", 18)
        controller.toggleFinisher("p1")

        val match = controller.match.value!!
        assertTrue(match.isDoubledInCurrentRound("p1"))
        assertEquals(12, match.rawRoundScore("p1"))
        assertEquals(24, match.roundScore("p1"))
        assertEquals(5, match.roundScore("p2"))
        assertFalse(match.isDoubledInCurrentRound("p2"))
    }

    @Test
    fun officialTieRule_doublesFinisherOnTieForLowest() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob"), doubleOnTie = true)

        controller.setManualScore("p1", 8)
        controller.setManualScore("p2", 8)
        controller.toggleFinisher("p1")

        val match = controller.match.value!!
        assertTrue(match.isDoubledInCurrentRound("p1"))
        assertEquals(16, match.roundScore("p1"))
        assertEquals(8, match.roundScore("p2"))
    }

    @Test
    fun tieSafeHouseRule_doesNotDoubleFinisherOnTie_butStillDoublesIfStrictlyBeaten() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob"), doubleOnTie = false)

        controller.setManualScore("p1", 8)
        controller.setManualScore("p2", 8)
        controller.toggleFinisher("p1")

        assertFalse(controller.match.value!!.isDoubledInCurrentRound("p1"))
        assertEquals(8, controller.match.value!!.roundScore("p1"))

        controller.setManualScore("p2", 7)
        assertTrue(controller.match.value!!.isDoubledInCurrentRound("p1"))
        assertEquals(16, controller.match.value!!.roundScore("p1"))
    }

    @Test
    fun zeroAndNegativeFinisherScores_areNeverDoubled() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob"), doubleOnTie = true)

        // Finisher has 0, opponent has -4 -> 0 is NOT doubled
        controller.setManualScore("p1", 0)
        controller.setManualScore("p2", -4)
        controller.toggleFinisher("p1")

        var match = controller.match.value!!
        assertFalse(match.isDoubledInCurrentRound("p1"))
        assertTrue(match.isProtectedFromDoubling("p1"))
        assertEquals(0, match.roundScore("p1"))

        // Finisher has -2, opponent has -5 -> negative score is NOT doubled
        controller.setManualScore("p1", -2)
        controller.setManualScore("p2", -5)
        match = controller.match.value!!
        assertFalse(match.isDoubledInCurrentRound("p1"))
        assertTrue(match.isProtectedFromDoubling("p1"))
        assertEquals(-2, match.roundScore("p1"))
    }

    @Test
    fun unenteredOpponents_doNotTriggerFalseDoublingPreview_untilRoundCommitted() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob"))

        controller.setManualScore("p1", 10)
        controller.toggleFinisher("p1")

        // Bob is still blank: live preview must NOT falsely compare Alice (10) against Bob (blank)
        val liveMatch = controller.match.value!!
        assertFalse(liveMatch.isDoubledInCurrentRound("p1"))
        assertEquals(10, liveMatch.roundScore("p1"))

        // Committing the round treats Bob's blank entry as 0 -> Alice (10 > 0) doubles to 20
        controller.nextRound()
        val afterCommit = controller.match.value!!
        assertEquals(20, afterCommit.previousScores["p1"])
        assertEquals(0, afterCommit.previousScores["p2"])
        assertEquals("p1", afterCommit.history.first().doubledPlayerId)
    }

    @Test
    fun cardTallyAndActionStarLines_computeExactRawAndDoubledScores() {
        val controller = SkyjoController()
        controller.startMatch(
            group = testGroup("Alice", "Bob"),
            variant = SkyjoVariant.ACTION
        )

        // Alice cards: -2, -1, 0, 5, 12 = 14
        listOf(-2, -1, 0, 5, 12).forEach { controller.addCard("p1", it) }
        assertEquals(14, controller.match.value!!.rawRoundScore("p1"))

        // Apply one 3-star line (-10) -> 4
        controller.adjustStarLine3("p1", 1)
        assertEquals(4, controller.match.value!!.rawRoundScore("p1"))

        // Apply one 4-star line (-15) -> -11
        controller.adjustStarLine4("p1", 1)
        assertEquals(-11, controller.match.value!!.rawRoundScore("p1"))

        // Remove last card (12) -> -23
        controller.removeLastCard("p1")
        assertEquals(-23, controller.match.value!!.rawRoundScore("p1"))

        // Remove specific card (-2) -> -21
        controller.removeCardValue("p1", -2)
        assertEquals(-21, controller.match.value!!.rawRoundScore("p1"))
    }

    @Test
    fun classicMode_ignoresActionStarLines_andCapsGridAtTwelveCards() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob"), variant = SkyjoVariant.CLASSIC)

        controller.adjustStarLine3("p1", 1)
        controller.adjustStarLine4("p1", 1)
        assertTrue(controller.match.value!!.entryOf("p1").isEmpty)

        repeat(15) { controller.addCard("p1", 5) }
        val entry = controller.match.value!!.entryOf("p1")
        assertEquals(SkyjoController.MAX_GRID_CARDS, entry.cardCount())
        assertEquals(60, controller.match.value!!.rawRoundScore("p1"))
    }

    @Test
    fun lowestTotalWins_whenTargetReached_andTiesShareVictory() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob", "Cara"), targetScore = 100)

        // Round 1: Alice 60, Bob 15, Cara 15
        controller.setManualScore("p1", 60)
        controller.setManualScore("p2", 15)
        controller.setManualScore("p3", 15)
        assertNull(controller.match.value!!.targetReachedRound())
        controller.nextRound()

        // Round 2: Alice enters 45 (total 105 >= 100), but Bob & Cara not yet entered -> no premature winner
        controller.setManualScore("p1", 45)
        assertNull(controller.match.value!!.targetReachedRound())

        // Bob enters 10 (total 25), Cara enters 10 (total 25) -> Game ends in Round 2, Bob & Cara tie!
        controller.setManualScore("p2", 10)
        controller.setManualScore("p3", 10)
        val liveEnd = controller.match.value!!
        assertEquals(2, liveEnd.targetReachedRound())
        assertEquals(listOf("p2", "p3"), liveEnd.winners().map { it.id })
        assertEquals(1, liveEnd.rankOf("p2"))
        assertEquals(1, liveEnd.rankOf("p3"))
        assertEquals(3, liveEnd.rankOf("p1"))

        // Committing Round 2 keeps Round 2 as targetReachedRound even though round counter is now 3
        controller.nextRound()
        val postCommit = controller.match.value!!
        assertEquals(3, postCommit.round)
        assertEquals(2, postCommit.targetReachedRound())
        assertEquals(listOf("p2", "p3"), postCommit.winners().map { it.id })
    }

    @Test
    fun completedMatchRecord_setsLowestScoreWins_tags_andHighlights() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob"), targetScore = 50)

        // Round 1: Alice finishes with 20, Bob has -4 -> Alice doubles to 40
        controller.setManualScore("p1", 20)
        controller.setManualScore("p2", -4)
        controller.toggleFinisher("p1")
        controller.nextRound()

        // Round 2: Bob finishes with 0, Alice has 15 -> Bob safe, Alice reaches 55 >= 50
        controller.setManualScore("p1", 15)
        controller.markClearedZero("p2")
        controller.toggleFinisher("p2")
        controller.nextRound()

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 1_000L)!!
        assertTrue(record.lowestScoreWins)
        assertEquals(50, record.targetScore)
        assertEquals(listOf("p2"), record.winnerIds)
        assertEquals(55, record.finalScores["p1"])
        assertEquals(-4, record.finalScores["p2"])
        assertEquals(2, record.rounds.size)

        val r1Tags = record.rounds[0].tags
        assertTrue("finisher" in r1Tags["p1"].orEmpty())
        assertTrue("doubled" in r1Tags["p1"].orEmpty())
        assertTrue("negative" in r1Tags["p2"].orEmpty())

        val r2Tags = record.rounds[1].tags
        assertTrue("finisher" in r2Tags["p2"].orEmpty())
        assertTrue("zero" in r2Tags["p2"].orEmpty())

        val highlightIds = record.extraHighlights.map { it.id }.toSet()
        assertTrue("skyjo_sub_zero" in highlightIds)
        assertTrue("skyjo_doubled" in highlightIds)
    }

    @Test
    fun roundOneLeaderIds_ignoreUnenteredPlayers() {
        val controller = SkyjoController()
        controller.startMatch(testGroup("Alice", "Bob", "Cara"))

        assertTrue(controller.match.value!!.leaderIds().isEmpty())

        // Only Alice has entered so far -> Alice leads, blank Bob & Cara do not steal #1
        controller.setManualScore("p1", 12)
        assertEquals(setOf("p1"), controller.match.value!!.leaderIds())

        // Bob enters 4 -> Bob takes the lead
        controller.setManualScore("p2", 4)
        assertEquals(setOf("p2"), controller.match.value!!.leaderIds())
    }
}
