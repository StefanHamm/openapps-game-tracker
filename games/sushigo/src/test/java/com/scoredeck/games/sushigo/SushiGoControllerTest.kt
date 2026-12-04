package com.scoredeck.games.sushigo

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SushiGoControllerTest {

    private val fourPlayerGroup = PlayerGroup(
        id = "g4",
        name = "Sushi Crew",
        accentColorHex = 0xFFE11D48,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Maya", colorHex = 0xFF059669),
            Player(id = "p3", name = "Liam", colorHex = 0xFFD97706),
            Player(id = "p4", name = "Nora", colorHex = 0xFFE11D48)
        )
    )

    private val twoPlayerGroup = PlayerGroup(
        id = "g2",
        name = "Duo",
        accentColorHex = 0xFFE11D48,
        players = fourPlayerGroup.players.take(2)
    )

    @Test
    fun `cards per round match official Sushi Go rules`() {
        assertEquals(10, SushiGoScoring.cardsPerRound(2))
        assertEquals(9, SushiGoScoring.cardsPerRound(3))
        assertEquals(8, SushiGoScoring.cardsPerRound(4))
        assertEquals(7, SushiGoScoring.cardsPerRound(5))
        assertNull(SushiGoScoring.cardsPerRound(6))
    }

    @Test
    fun `individual card sets score accurately`() {
        // Tempura: +5 per pair
        assertEquals(0, SushiGoRoundEntry(tempura = 0).tempuraPoints)
        assertEquals(0, SushiGoRoundEntry(tempura = 1).tempuraPoints)
        assertEquals(5, SushiGoRoundEntry(tempura = 2).tempuraPoints)
        assertEquals(5, SushiGoRoundEntry(tempura = 3).tempuraPoints)
        assertEquals(10, SushiGoRoundEntry(tempura = 4).tempuraPoints)

        // Sashimi: +10 per trio
        assertEquals(0, SushiGoRoundEntry(sashimi = 2).sashimiPoints)
        assertEquals(10, SushiGoRoundEntry(sashimi = 3).sashimiPoints)
        assertEquals(10, SushiGoRoundEntry(sashimi = 5).sashimiPoints)
        assertEquals(20, SushiGoRoundEntry(sashimi = 6).sashimiPoints)

        // Dumplings: 0, 1, 3, 6, 10, 15 (capped at 15)
        assertEquals(0, SushiGoScoring.dumplingPoints(0))
        assertEquals(1, SushiGoScoring.dumplingPoints(1))
        assertEquals(3, SushiGoScoring.dumplingPoints(2))
        assertEquals(6, SushiGoScoring.dumplingPoints(3))
        assertEquals(10, SushiGoScoring.dumplingPoints(4))
        assertEquals(15, SushiGoScoring.dumplingPoints(5))
        assertEquals(15, SushiGoScoring.dumplingPoints(7))

        // Nigiri + Wasabi x3
        val nigiri = SushiGoRoundEntry(
            eggNigiri = 2,      // 2
            salmonNigiri = 1,   // 2
            squidNigiri = 1,    // 3
            wasabiEgg = 1,      // 3
            wasabiSalmon = 1,   // 6
            wasabiSquid = 2     // 18
        )
        assertEquals(34, nigiri.nigiriPoints)
        assertEquals(27, nigiri.wasabiPoints)
    }

    @Test
    fun `maki scoring handles clear winners ties for first ties for second and zeroes`() {
        // Clear 1st and 2nd
        assertEquals(
            mapOf("p1" to 6, "p2" to 3, "p3" to 0, "p4" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 5, "p2" to 3, "p3" to 2, "p4" to 0))
        )

        // Tie for 1st splits 6 and awards NO 2nd place
        assertEquals(
            mapOf("p1" to 3, "p2" to 3, "p3" to 0, "p4" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 4, "p2" to 4, "p3" to 3, "p4" to 1))
        )

        // 3-way tie for 1st splits 6 -> 2 each
        assertEquals(
            mapOf("p1" to 2, "p2" to 2, "p3" to 2, "p4" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 3, "p2" to 3, "p3" to 3, "p4" to 2))
        )

        // Tie for 2nd splits 3 rounded down -> 1 each
        assertEquals(
            mapOf("p1" to 6, "p2" to 1, "p3" to 1, "p4" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 5, "p2" to 2, "p3" to 2, "p4" to 0))
        )

        // Only one player has Maki -> gets 6, zero-maki players get 0
        assertEquals(
            mapOf("p1" to 6, "p2" to 0, "p3" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 2, "p2" to 0, "p3" to 0))
        )

        // Nobody has Maki
        assertEquals(
            mapOf("p1" to 0, "p2" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 0, "p2" to 0))
        )
    }

    @Test
    fun `pudding scoring handles 3 plus players ties and 2 player no penalty rule`() {
        // 4 players: clear most (+6) and fewest (-6)
        assertEquals(
            mapOf("p1" to 6, "p2" to 0, "p3" to 0, "p4" to -6),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 4, "p2" to 2, "p3" to 1, "p4" to 0))
        )

        // 4 players: tied most (+3 each) and tied fewest (-3 each)
        assertEquals(
            mapOf("p1" to 3, "p2" to 3, "p3" to -3, "p4" to -3),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 3, "p2" to 3, "p3" to 1, "p4" to 1))
        )

        // All players tied -> nobody gains or loses points
        assertEquals(
            mapOf("p1" to 0, "p2" to 0, "p3" to 0),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 2, "p2" to 2, "p3" to 2))
        )

        // 2-player rule: most gets +6, fewest loses 0 (no penalty!)
        assertEquals(
            mapOf("p1" to 6, "p2" to 0),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 3, "p2" to 1), playerCount = 2)
        )

        // 2-player all tied -> 0 each
        assertEquals(
            mapOf("p1" to 0, "p2" to 0),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 2, "p2" to 2), playerCount = 2)
        )
    }

    @Test
    fun `full three round match computes cumulative scores puddings tiebreakers undo and stats record`() {
        val controller = SushiGoController()
        controller.startMatch(fourPlayerGroup)

        // Round 1
        controller.setCardCount("p1", SushiGoCardType.MAKI, 4)        // Maki 1st: +6
        controller.setCardCount("p1", SushiGoCardType.TEMPURA, 2)     // +5
        controller.setCardCount("p1", SushiGoCardType.PUDDING, 2)     // 2 puddings
        controller.setCardCount("p2", SushiGoCardType.MAKI, 2)        // Maki 2nd: +3
        controller.setCardCount("p2", SushiGoCardType.SASHIMI, 3)     // +10
        controller.setCardCount("p2", SushiGoCardType.PUDDING, 1)     // 1 pudding
        controller.setCardCount("p3", SushiGoCardType.WASABI_SQUID, 1)// +9
        controller.setCardCount("p4", SushiGoCardType.DUMPLING, 4)    // +10

        val r1 = controller.match.value!!
        assertEquals(1, r1.round)
        assertEquals(11, r1.totalScore("p1"))
        assertEquals(13, r1.totalScore("p2"))
        assertEquals(9, r1.totalScore("p3"))
        assertEquals(10, r1.totalScore("p4"))
        // Puddings are NOT scored during Round 1
        assertEquals(0, r1.appliedPuddingBonus("p1"))

        controller.nextRound()

        // Round 2
        val r2 = controller.match.value!!
        assertEquals(2, r2.round)
        assertEquals(1, r2.history.size)
        controller.adjustCard("p1", SushiGoCardType.EGG_NIGIRI, 2)    // +2
        controller.adjustCard("p2", SushiGoCardType.SALMON_NIGIRI, 2) // +4
        controller.adjustCard("p3", SushiGoCardType.PUDDING, 1)       // 1 pudding
        controller.nextRound()

        // Round 3 (final round — Pudding bonuses apply live!)
        val r3 = controller.match.value!!
        assertEquals(3, r3.round)
        assertTrue(r3.isFinalRound)
        // Current puddings: p1=2 (+6), p2=1 (0), p3=1 (0), p4=0 (-6)
        assertEquals(6, r3.appliedPuddingBonus("p1"))
        assertEquals(0, r3.appliedPuddingBonus("p2"))
        assertEquals(0, r3.appliedPuddingBonus("p3"))
        assertEquals(-6, r3.appliedPuddingBonus("p4"))

        // Give p2 +2 in round 3 so p1 (11+2+6=19) and p2 (13+4+2+0=19) tie on total score!
        controller.setCardCount("p2", SushiGoCardType.SALMON_NIGIRI, 1) // +2
        controller.nextRound()

        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertEquals(3, finished.history.size)
        assertEquals(19, finished.totalScore("p1"))
        assertEquals(19, finished.totalScore("p2"))
        assertEquals(9, finished.totalScore("p3"))
        assertEquals(4, finished.totalScore("p4"))

        // Official tiebreaker: p1 has 2 puddings vs p2's 1 pudding -> p1 wins!
        assertTrue(finished.wonByPuddingTiebreaker())
        assertEquals(listOf("p1"), finished.winners().map { it.id })

        // Verify CompletedMatchRecord sums match finalScores exactly
        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 1_700_000_000_000L)
        assertNotNull(record)
        assertEquals(3, record!!.roundCount)
        assertEquals(listOf("p1"), record.winnerIds)
        fourPlayerGroup.players.forEach { p ->
            val sumOfRoundDeltas = record.rounds.sumOf { it.deltas[p.id] ?: 0 }
            assertEquals(record.finalScores[p.id], sumOfRoundDeltas)
        }

        // Undo from finished restores Round 3 editable state
        controller.previousRound()
        val reopened = controller.match.value!!
        assertFalse(reopened.isFinished)
        assertEquals(3, reopened.round)
        assertEquals(1, reopened.entryOf("p2").salmonNigiri)

        // Clear player round & rematch
        controller.clearPlayerRound("p2")
        assertTrue(controller.match.value!!.entryOf("p2").isEmpty)
        controller.rematch()
        val reset = controller.match.value!!
        assertEquals(1, reset.round)
        assertTrue(reset.history.isEmpty())
        assertEquals(0, reset.totalScore("p1"))
    }

    @Test
    fun `sync snapshot and remote action round trip works cleanly`() {
        val host = SushiGoController()
        val guest = SushiGoController()
        host.startMatch(twoPlayerGroup)

        // Guest sends remote actions to host
        val incMaki = SushiGoSyncCodec.encodeAction(
            SushiGoRemoteAction(
                type = SushiGoActionType.ADJUST_CARD,
                playerId = "p1",
                cardType = SushiGoCardType.MAKI,
                value = 3
            )
        )
        assertTrue(host.applyRemoteActionJson(incMaki))

        val setSquid = SushiGoSyncCodec.encodeAction(
            SushiGoRemoteAction(
                type = SushiGoActionType.SET_CARD_COUNT,
                playerId = "p1",
                cardType = SushiGoCardType.WASABI_SQUID,
                value = 1
            )
        )
        assertTrue(host.applyRemoteActionJson(setSquid))

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))

        val guestMatch = guest.match.value!!
        assertEquals(3, guestMatch.entryOf("p1").makiIcons)
        assertEquals(1, guestMatch.entryOf("p1").wasabiSquid)
        assertEquals(15, guestMatch.totalScore("p1")) // 9 (wasabi squid) + 6 (maki 1st)

        // Advance round via remote action
        assertTrue(
            host.applyRemoteActionJson(
                SushiGoSyncCodec.encodeAction(SushiGoRemoteAction(type = SushiGoActionType.NEXT_ROUND))
            )
        )
        assertEquals(2, host.match.value?.round)
    }

    @Test
    fun `an empty round entry is missing until a card is entered`() {
        val controller = SushiGoController()
        controller.startMatch(twoPlayerGroup)
        val open = controller.match.value!!
        assertEquals(listOf("Alex", "Maya"), open.playersMissingRoundEntry().map { it.name })
        assertFalse(open.hasInProgressEntries)

        controller.adjustCard("p1", SushiGoCardType.TEMPURA, 1)
        val scored = controller.match.value!!
        assertEquals(listOf("Maya"), scored.playersMissingRoundEntry().map { it.name })
        assertTrue(scored.hasInProgressEntries)
    }
}
