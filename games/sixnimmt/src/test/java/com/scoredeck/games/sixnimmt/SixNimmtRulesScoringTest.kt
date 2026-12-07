package com.scoredeck.games.sixnimmt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SixNimmtRulesScoringTest {

    private val alice = SixNimmtPlayer(id = "p1", name = "Alice", colorHex = 0xFFEA580CL)
    private val bob = SixNimmtPlayer(id = "p2", name = "Bob", colorHex = 0xFF0284C7L)
    private val cara = SixNimmtPlayer(id = "p3", name = "Cara", colorHex = 0xFF059669L)

    @Test
    fun bullheadsForCard_matchesOfficialAmigoDeck() {
        assertEquals(7, SixNimmtRules.bullheadsForCard(55))

        val fives = listOf(11, 22, 33, 44, 66, 77, 88, 99)
        fives.forEach { card ->
            assertEquals("Card $card should be 5 bullheads", 5, SixNimmtRules.bullheadsForCard(card))
        }

        val tens = listOf(10, 20, 30, 40, 50, 60, 70, 80, 90, 100)
        tens.forEach { card ->
            assertEquals("Card $card should be 3 bullheads", 3, SixNimmtRules.bullheadsForCard(card))
        }

        val endsInFive = listOf(5, 15, 25, 35, 45, 65, 75, 85, 95)
        endsInFive.forEach { card ->
            assertEquals("Card $card should be 2 bullheads", 2, SixNimmtRules.bullheadsForCard(card))
        }

        assertEquals(1, SixNimmtRules.bullheadsForCard(1))
        assertEquals(1, SixNimmtRules.bullheadsForCard(7))
        assertEquals(1, SixNimmtRules.bullheadsForCard(104))

        assertEquals(0, SixNimmtRules.bullheadsForCard(0))
        assertEquals(0, SixNimmtRules.bullheadsForCard(-5))
        assertEquals(0, SixNimmtRules.bullheadsForCard(105))
    }

    @Test
    fun fullDeckContainsExactly171Bullheads() {
        assertEquals(171, SixNimmtRules.totalBullheadsInDeck())
    }

    @Test
    fun tacticsMaxCard_scalesWithPlayerCountAndCapsAt104() {
        assertEquals(24, SixNimmtRules.tacticsMaxCard(2))
        assertEquals(34, SixNimmtRules.tacticsMaxCard(3))
        assertEquals(44, SixNimmtRules.tacticsMaxCard(4))
        assertEquals(64, SixNimmtRules.tacticsMaxCard(6))
        assertEquals(104, SixNimmtRules.tacticsMaxCard(10))
        assertEquals(104, SixNimmtRules.tacticsMaxCard(12))
    }

    @Test
    fun roundEntry_cardTallyBreakdownAndCard55Detection() {
        val empty = SixNimmtRoundEntry()
        assertFalse(empty.isEntered)
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.bullheads())
        assertNull(empty.breakdownText())

        val clean = SixNimmtRoundEntry(isCleanZero = true)
        assertTrue(clean.isEntered)
        assertTrue(clean.isCardTally)
        assertEquals(0, clean.bullheads())
        assertEquals("0", clean.breakdownText())
        assertFalse(clean.caughtCard55)

        val tally = SixNimmtRoundEntry(bullheadCards = listOf(1, 3, 1, 7, 2))
        assertTrue(tally.isEntered)
        assertTrue(tally.isCardTally)
        assertTrue(tally.caughtCard55)
        assertEquals(14, tally.bullheads())
        assertEquals(5, tally.cardCount())
        assertEquals(2, tally.countOfTier(1))
        assertEquals(1, tally.countOfTier(7))
        assertEquals("2×1 + 1×2 + 1×3 + 1×7 = 14", tally.breakdownText())
    }

    @Test
    fun rankingAndTies_lowestBullheadsWins() {
        val match = SixNimmtMatch(
            groupName = "Crew",
            targetScore = 66,
            players = listOf(alice, bob, cara),
            previousScores = mapOf("p1" to 20, "p2" to 12, "p3" to 12),
            currentEntries = mapOf(
                "p1" to SixNimmtRoundEntry(manualScore = 5),
                "p2" to SixNimmtRoundEntry(isCleanZero = true),
                "p3" to SixNimmtRoundEntry(isCleanZero = true)
            ),
            round = 2,
            history = listOf(
                SixNimmtRoundRecord(1, mapOf("p1" to 20, "p2" to 12, "p3" to 12))
            )
        )

        assertEquals(listOf("p2", "p3", "p1"), match.rankedPlayers().map { it.id })
        assertEquals(1, match.rankOf("p2"))
        assertEquals(1, match.rankOf("p3"))
        assertEquals(3, match.rankOf("p1"))
        assertEquals(setOf("p2", "p3"), match.leaderIds())
    }

    @Test
    fun targetReachedRound_waitsUntilAllPlayersScoredAndHandlesTieWinners() {
        val partial = SixNimmtMatch(
            groupName = "Crew",
            targetScore = 66,
            players = listOf(alice, bob, cara),
            previousScores = mapOf("p1" to 60, "p2" to 20, "p3" to 20),
            currentEntries = mapOf(
                "p1" to SixNimmtRoundEntry(manualScore = 10),
                "p2" to SixNimmtRoundEntry(),
                "p3" to SixNimmtRoundEntry()
            ),
            round = 4,
            history = listOf(SixNimmtRoundRecord(3, mapOf("p1" to 20, "p2" to 5, "p3" to 5)))
        )

        // Not everyone scored round 4 yet -> match not ended
        assertNull(partial.targetReachedRound())
        assertTrue(partial.winners().isEmpty())

        val complete = partial.copy(
            currentEntries = mapOf(
                "p1" to SixNimmtRoundEntry(manualScore = 10),
                "p2" to SixNimmtRoundEntry(manualScore = 4),
                "p3" to SixNimmtRoundEntry(manualScore = 4)
            )
        )
        assertEquals(4, complete.targetReachedRound())
        assertEquals(listOf("p2", "p3"), complete.winners().map { it.id })
    }

    @Test
    fun tvRound_showsLastCompletedRoundWhenNewRoundIsBlank() {
        val lastRecord = SixNimmtRoundRecord(
            roundNumber = 2,
            deltas = mapOf("p1" to 0, "p2" to 12),
            entries = mapOf(
                "p1" to SixNimmtRoundEntry(isCleanZero = true),
                "p2" to SixNimmtRoundEntry(bullheadCards = listOf(7, 5))
            )
        )
        val match = SixNimmtMatch(
            groupName = "Crew",
            players = listOf(alice, bob),
            previousScores = mapOf("p1" to 5, "p2" to 22),
            currentEntries = mapOf("p1" to SixNimmtRoundEntry(), "p2" to SixNimmtRoundEntry()),
            round = 3,
            history = listOf(lastRecord)
        )

        val tv = match.tvRound()
        assertEquals(2, tv.roundNumber)
        assertEquals(0, tv.roundBullheads["p1"])
        assertEquals(12, tv.roundBullheads["p2"])
        assertEquals(setOf("p2"), tv.caught55Ids)
    }
}
