package com.scoredeck.stats

import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import com.scoredeck.core.stats.MatchScoreKind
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
    fun decodeMatches_splitsLegacyCommanderOpeningLifeOutOfTheFirstRound() {
        val legacy = """
            [{
              "id": "old-cmd",
              "gameId": "commander",
              "gameTitle": "MTG Commander",
              "groupName": "Pod",
              "completedAtEpochMs": 1,
              "players": [
                {"id": "p1", "name": "Alex", "colorHex": 1},
                {"id": "p2", "name": "Maya", "colorHex": 2}
              ],
              "rounds": [
                {"roundNumber": 1, "deltas": {"p1": 34, "p2": 40}},
                {"roundNumber": 2, "deltas": {"p1": -4, "p2": -40}}
              ],
              "finalScores": {"p1": 30, "p2": 0},
              "winnerIds": ["p1"]
            }]
        """.trimIndent()

        val decoded = StatsMatchCodec.decodeMatches(legacy).single()
        assertEquals(MatchScoreKind.RUNNING_TOTAL, decoded.scoreKind)
        assertEquals(mapOf("p1" to 34, "p2" to 40), decoded.openingScores)
        assertEquals(1, decoded.rounds.size)
        assertEquals(-4, decoded.rounds.single().deltas["p1"])
        assertEquals(1, decoded.placementRanks["p1"])
        assertEquals(2, decoded.placementRanks["p2"])
        decoded.players.forEach { player ->
            val life = decoded.openingScores.getValue(player.id) +
                decoded.rounds.sumOf { it.deltas[player.id] ?: 0 }
            assertEquals(decoded.finalScores[player.id], life)
        }
    }

    @Test
    fun decodeMatches_returnsEmptyListOnMalformedJson() {
        val decoded = StatsMatchCodec.decodeMatches("{not valid json")
        assertTrue(decoded.isEmpty())
    }
}
