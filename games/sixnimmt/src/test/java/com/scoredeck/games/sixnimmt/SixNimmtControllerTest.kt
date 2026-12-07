package com.scoredeck.games.sixnimmt

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SixNimmtControllerTest {

    private fun sampleGroup(): PlayerGroup = PlayerGroup(
        id = "g1",
        name = "Friday Table",
        accentColorHex = 0xFFEA580CL,
        players = listOf(
            Player(id = "p1", name = "Alice", colorHex = 0xFFEA580CL),
            Player(id = "p2", name = "Bob", colorHex = 0xFF0284C7L),
            Player(id = "p3", name = "Cara", colorHex = 0xFF059669L)
        )
    )

    @Test
    fun startMatch_initializesDefaultsAndTacticsVariant() {
        val controller = SixNimmtController()
        controller.startMatch(sampleGroup(), targetScore = 66, variant = SixNimmtVariant.TACTICS)

        val match = controller.match.value
        assertNotNull(match)
        assertTrue(controller.hasActiveMatch.value)
        assertEquals(1, controller.currentRound.value)
        assertEquals("Friday Table", controller.activeGroupName.value)
        assertEquals(66, match!!.targetScore)
        assertEquals(SixNimmtVariant.TACTICS, match.variant)
        assertEquals(34, match.deckMaxCard)
    }

    @Test
    fun quickScoreAndBullheadCardTally_andRollbackViaPreviousRound() {
        val controller = SixNimmtController()
        controller.startMatch(sampleGroup())

        // Round 1: Alice clean 0, Bob card tally (7 + 5 + 3 = 15), Cara quick delta (+5, +2, -1 = 6)
        controller.markCleanZero("p1")
        controller.addBullheadCard("p2", 7)
        controller.addBullheadCard("p2", 5)
        controller.addBullheadCard("p2", 3)
        controller.addBullheadCard("p2", 4) // invalid tier ignored
        controller.adjustManualDelta("p3", 5)
        controller.adjustManualDelta("p3", 2)
        controller.adjustManualDelta("p3", -1)

        var match = controller.match.value!!
        assertEquals(0, match.roundBullheads("p1"))
        assertEquals(15, match.roundBullheads("p2"))
        assertTrue(match.entryOf("p2").caughtCard55)
        assertEquals(6, match.roundBullheads("p3"))
        assertEquals(21, match.roundBullheadSum())

        // Remove card tier & undo last card
        controller.removeCardTier("p2", 5)
        assertEquals(10, controller.match.value!!.roundBullheads("p2"))
        controller.removeLastCard("p2")
        assertEquals(7, controller.match.value!!.roundBullheads("p2"))
        controller.addBullheadCard("p2", 5)
        controller.addBullheadCard("p2", 3)

        // Advance to round 2
        controller.nextRound()
        match = controller.match.value!!
        assertEquals(2, match.round)
        assertEquals(0, match.previousScores["p1"])
        assertEquals(15, match.previousScores["p2"])
        assertEquals(6, match.previousScores["p3"])
        assertEquals(1, match.history.size)

        // Roll back to round 1 -> exact card tally & entries restored
        controller.previousRound()
        match = controller.match.value!!
        assertEquals(1, match.round)
        assertEquals(0, match.previousScores["p2"])
        assertEquals(15, match.roundBullheads("p2"))
        assertEquals(listOf(7, 5, 3), match.entryOf("p2").bullheadCards)
        assertTrue(match.entryOf("p1").isCleanZero)
        assertTrue(match.history.isEmpty())
    }

    @Test
    fun rematchAndEndMatch_preserveSettingsAndClearCleanly() {
        val controller = SixNimmtController()
        controller.startMatch(sampleGroup(), targetScore = 33, variant = SixNimmtVariant.TACTICS)
        controller.setManualScore("p1", 12)
        controller.setManualScore("p2", 35)
        controller.markCleanZero("p3")
        controller.nextRound()

        assertEquals(1, controller.match.value!!.targetReachedRound())
        assertEquals(listOf("p3"), controller.match.value!!.winners().map { it.id })

        controller.rematch()
        val reset = controller.match.value!!
        assertEquals(1, reset.round)
        assertEquals(33, reset.targetScore)
        assertEquals(SixNimmtVariant.TACTICS, reset.variant)
        assertEquals(0, reset.totalScore("p2"))
        assertTrue(reset.history.isEmpty())

        controller.endMatch()
        assertNull(controller.match.value)
        assertFalse(controller.hasActiveMatch.value)
        assertNull(controller.castScoreboard.value)
    }

    @Test
    fun completedMatchRecord_populatesTagsAndHighlights() {
        val controller = SixNimmtController()
        controller.startMatch(sampleGroup(), targetScore = 66)

        // Round 1
        controller.markCleanZero("p1")
        controller.addBullheadCard("p2", 7)
        controller.addBullheadCard("p2", 5)
        controller.addBullheadCard("p2", 5) // 17 bullheads + card 55
        controller.setManualScore("p3", 8)
        controller.nextRound()

        // Round 2
        controller.markCleanZero("p1")
        controller.setManualScore("p2", 12)
        controller.setManualScore("p3", 6)

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 1_700_000_000_000L)
        assertNotNull(record)
        assertEquals(SixNimmtController.GAME_ID, record!!.gameId)
        assertTrue(record.lowestScoreWins)
        assertEquals(listOf("p1"), record.winnerIds)
        assertEquals(0, record.finalScores["p1"])
        assertEquals(29, record.finalScores["p2"])
        assertEquals(14, record.finalScores["p3"])

        val r1Tags = record.rounds.first().tags
        assertTrue(r1Tags["p1"].orEmpty().contains("clean"))
        assertTrue(r1Tags["p2"].orEmpty().contains("heavy"))
        assertTrue(r1Tags["p2"].orEmpty().contains("card55"))

        val highlightIds = record.extraHighlights.map { it.id }.toSet()
        assertTrue("sixnimmt_clean_rounds" in highlightIds)
        assertTrue("sixnimmt_heavy_round" in highlightIds)
        assertTrue("sixnimmt_caught_55" in highlightIds)
        assertTrue("sixnimmt_cool_head" in highlightIds)
    }

    @Test
    fun syncSnapshotAndRemoteActions_roundTripAndRejectMalformedJson() {
        val host = SixNimmtController()
        host.startMatch(sampleGroup(), targetScore = 66)
        host.addBullheadCard("p1", 7)

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)

        val guest = SixNimmtController()
        assertFalse(guest.applySyncSnapshotJson("{not valid json"))
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals(7, guest.match.value!!.roundBullheads("p1"))

        assertFalse(host.applyRemoteActionJson("{bad action"))
        assertTrue(
            host.applyRemoteActionJson(
                SixNimmtSyncCodec.encodeAction(
                    SixNimmtRemoteAction(SixNimmtActionType.SET_MANUAL_SCORE, playerId = "p2", value = 11)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SixNimmtSyncCodec.encodeAction(
                    SixNimmtRemoteAction(SixNimmtActionType.ADJUST_MANUAL_DELTA, playerId = "p2", value = 3)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SixNimmtSyncCodec.encodeAction(
                    SixNimmtRemoteAction(SixNimmtActionType.MARK_CLEAN_ZERO, playerId = "p3")
                )
            )
        )
        assertEquals(14, host.match.value!!.roundBullheads("p2"))
        assertTrue(host.match.value!!.entryOf("p3").isCleanZero)

        assertTrue(
            host.applyRemoteActionJson(
                SixNimmtSyncCodec.encodeAction(SixNimmtRemoteAction(SixNimmtActionType.NEXT_ROUND))
            )
        )
        assertEquals(2, host.match.value!!.round)

        assertTrue(
            host.applyRemoteActionJson(
                SixNimmtSyncCodec.encodeAction(SixNimmtRemoteAction(SixNimmtActionType.PREVIOUS_ROUND))
            )
        )
        assertEquals(1, host.match.value!!.round)

        assertTrue(
            host.applyRemoteActionJson(
                SixNimmtSyncCodec.encodeAction(SixNimmtRemoteAction(SixNimmtActionType.CLEAR_ENTRY, playerId = "p1"))
            )
        )
        assertTrue(host.match.value!!.entryOf("p1").isEmpty)
    }
}
