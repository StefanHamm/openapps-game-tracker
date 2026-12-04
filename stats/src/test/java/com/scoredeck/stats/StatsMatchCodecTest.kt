package com.scoredeck.stats

import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import com.scoredeck.stats.data.StatsMatchCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsMatchCodecTest {

    @Test
    fun encodeAndDecode_roundTripsCompletedMatchesFaithfully() {
        val original = listOf(
            CompletedMatchRecord(
                id = "match-42",
                gameId = "flip7",
                gameTitle = "Flip 7",
                groupName = "Friday Card Crew",
                completedAtEpochMs = 1_765_000_000_000L,
                targetScore = 200,
                lowestScoreWins = false,
                players = listOf(
                    Player("p1", "Alex", 0xFF4F46E5),
                    Player("p2", "Maya", 0xFF059669)
                ),
                rounds = listOf(
                    MatchRoundSnapshot(
                        roundNumber = 1,
                        deltas = mapOf("p1" to 42, "p2" to 0),
                        tags = mapOf("p1" to listOf("x2"), "p2" to listOf("bust"))
                    ),
                    MatchRoundSnapshot(
                        roundNumber = 2,
                        deltas = mapOf("p1" to 25, "p2" to 64),
                        tags = mapOf("p2" to listOf("flip7"))
                    )
                ),
                finalScores = mapOf("p1" to 67, "p2" to 64),
                winnerIds = listOf("p1"),
                extraHighlights = listOf(
                    GameStatHighlight(
                        id = "flip7_seven_cards",
                        title = "Flip 7!",
                        playerName = "Maya",
                        detail = "1 round with 7 cards (+15)",
                        tone = HighlightTone.SECONDARY
                    )
                )
            )
        )

        val encoded = StatsMatchCodec.encodeMatches(original)
        val decoded = StatsMatchCodec.decodeMatches(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun decodeMatches_returnsEmptyListOnMalformedJson() {
        val decoded = StatsMatchCodec.decodeMatches("{not valid json")
        assertTrue(decoded.isEmpty())
    }
}
