package com.scoredeck.games.skyjo

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyjoControllerTest {

    private fun testGroup(): PlayerGroup = PlayerGroup(
        id = "g1",
        name = "Friday Skyjo",
        accentColorHex = 0xFF0284C7,
        players = listOf(
            Player(id = "p1", name = "Alice", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Bob", colorHex = 0xFF059669),
            Player(id = "p3", name = "Cara", colorHex = 0xFFD97706)
        )
    )

    @Test
    fun lifecycle_startNextPreviousRematchAndEndMatch() {
        val controller = SkyjoController()
        assertFalse(controller.hasActiveMatch.value)
        assertNull(controller.currentRound.value)

        controller.startMatch(testGroup(), targetScore = 100, variant = SkyjoVariant.CLASSIC, doubleOnTie = true)
        assertTrue(controller.hasActiveMatch.value)
        assertEquals(1, controller.currentRound.value)
        assertEquals("Friday Skyjo", controller.activeGroupName.value)
        assertNotNull(controller.castScoreboard.value)

        // Score Round 1 with cards + finisher
        controller.addCard("p1", -2)
        controller.addCard("p1", 4)
        controller.setManualScore("p2", 15)
        controller.markClearedZero("p3")
        controller.toggleFinisher("p1")
        // Alice (2) ended round, Cara has 0 -> Alice doubles to 4
        assertEquals(4, controller.match.value!!.roundScore("p1"))

        controller.nextRound()
        assertEquals(2, controller.currentRound.value)
        assertEquals(4, controller.match.value!!.previousScores["p1"])
        assertEquals(15, controller.match.value!!.previousScores["p2"])
        assertEquals(0, controller.match.value!!.previousScores["p3"])
        assertNull(controller.match.value!!.currentFinisherId)
        assertTrue(controller.match.value!!.canGoToPreviousRound)

        // Go back to Round 1 and verify exact restoration
        controller.previousRound()
        val restored = controller.match.value!!
        assertEquals(1, restored.round)
        assertEquals("p1", restored.currentFinisherId)
        assertEquals(listOf(-2, 4), restored.entryOf("p1").cards)
        assertEquals(15, restored.entryOf("p2").manualScore)
        assertTrue(restored.entryOf("p3").isClearedZero)
        assertEquals(0, restored.previousScores["p1"])

        // Advance and rematch
        controller.nextRound()
        controller.rematch()
        val rematched = controller.match.value!!
        assertEquals(1, rematched.round)
        assertTrue(rematched.history.isEmpty())
        assertEquals(0, rematched.previousScores["p1"])
        assertNull(rematched.currentFinisherId)
        assertEquals(100, rematched.targetScore)

        controller.endMatch()
        assertFalse(controller.hasActiveMatch.value)
        assertNull(controller.match.value)
        assertNull(controller.castScoreboard.value)
    }

    @Test
    fun syncSnapshotAndRemoteActions_roundTripCorrectly() {
        val host = SkyjoController()
        val guest = SkyjoController()

        host.startMatch(testGroup(), targetScore = 150, variant = SkyjoVariant.ACTION, doubleOnTie = false)
        host.setManualScore("p1", -5)
        host.addCard("p2", 10)
        host.adjustStarLine3("p2", 1)
        host.toggleFinisher("p1")

        val snapshot = host.exportSyncSnapshotJson()!!
        assertTrue(guest.applySyncSnapshotJson(snapshot))
        assertEquals(host.match.value, guest.match.value)

        // Apply remote actions from guest to host
        val actions = listOf(
            SkyjoRemoteAction(SkyjoActionType.SET_MANUAL_SCORE, playerId = "p3", value = 12),
            SkyjoRemoteAction(SkyjoActionType.ADD_CARD, playerId = "p2", value = 7),
            SkyjoRemoteAction(SkyjoActionType.ADJUST_STAR_LINE_4, playerId = "p2", value = 1),
            SkyjoRemoteAction(SkyjoActionType.TOGGLE_FINISHER, playerId = "p3"),
            SkyjoRemoteAction(SkyjoActionType.NEXT_ROUND)
        )
        actions.forEach { action ->
            assertTrue(host.applyRemoteActionJson(SkyjoSyncCodec.encodeAction(action)))
        }

        val afterHost = host.match.value!!
        assertEquals(2, afterHost.round)
        // p1: -5, p2: 10 + 7 - 10 (3★) - 15 (4★) = -8, p3 finished with 12 -> doubled to 24!
        assertEquals(-5, afterHost.previousScores["p1"])
        assertEquals(-8, afterHost.previousScores["p2"])
        assertEquals(24, afterHost.previousScores["p3"])
        assertEquals("p3", afterHost.history.first().doubledPlayerId)

        // Malformed payloads return false safely
        assertFalse(host.applyRemoteActionJson("not json"))
        assertFalse(host.applySyncSnapshotJson("{}"))
    }

    @Test
    fun switchingBetweenManualAndCards_replacesCleanly_andClampsManualScore() {
        val controller = SkyjoController()
        controller.startMatch(testGroup())

        controller.setManualScore("p1", 5000)
        assertEquals(SkyjoController.MAX_MANUAL_SCORE, controller.match.value!!.rawRoundScore("p1"))

        controller.setManualScore("p1", -5000)
        assertEquals(SkyjoController.MIN_MANUAL_SCORE, controller.match.value!!.rawRoundScore("p1"))

        // Adding a card switches out of manual mode cleanly
        controller.addCard("p1", 7)
        assertNull(controller.match.value!!.entryOf("p1").manualScore)
        assertEquals(listOf(7), controller.match.value!!.entryOf("p1").cards)

        // Setting manual score switches out of card mode cleanly
        controller.setManualScore("p1", -2)
        assertTrue(controller.match.value!!.entryOf("p1").cards.isEmpty())
        assertEquals(-2, controller.match.value!!.rawRoundScore("p1"))

        // Clear resets entry completely
        controller.clearEntry("p1")
        assertTrue(controller.match.value!!.entryOf("p1").isEmpty)
    }

    @Test
    fun tvRound_castScoreboard_andPluginDescriptorInvariants() {
        assertEquals("skyjo", SkyjoPlugin.descriptor.id)
        assertEquals(2, SkyjoPlugin.descriptor.minPlayers)
        assertEquals(8, SkyjoPlugin.descriptor.maxPlayers)
        assertEquals(100, SkyjoPlugin.descriptor.defaultTargetScore)
        assertTrue(SkyjoPlugin.descriptor.lowestScoreWins)
        assertNotNull(SkyjoPlugin.descriptor.iconDrawableRes)

        val controller = SkyjoController()
        controller.startMatch(testGroup(), variant = SkyjoVariant.ACTION)

        // Fresh match: live snapshot exists, completed record is null
        assertNotNull(controller.buildLiveMatchSnapshot())
        assertNull(controller.buildCompletedMatchRecord())

        // Round 1: Alice -2, Bob 10 (finisher -> doubled to 20), Cara -2 (tied leader)
        controller.addCard("p1", -2)
        controller.setManualScore("p2", 10)
        controller.addCard("p3", -2)
        controller.toggleFinisher("p2")

        val liveTv = controller.match.value!!.tvRound()
        assertEquals(1, liveTv.roundNumber)
        assertEquals("p2", liveTv.finisherId)
        assertEquals("p2", liveTv.doubledPlayerId)
        assertEquals(20, liveTv.roundPoints["p2"])

        val scoreboard = controller.castScoreboard.value!!
        assertEquals(listOf("p1", "p3", "p2"), scoreboard.rankedScores.map { it.player.id })
        assertTrue(scoreboard.rankedScores[0].isLeader)
        assertTrue(scoreboard.rankedScores[1].isLeader)
        assertFalse(scoreboard.rankedScores[2].isLeader)

        // Commit Round 1 -> Round 2 is blank, so TV falls back to Round 1
        controller.nextRound()
        val postCommitTv = controller.match.value!!.tvRound()
        assertEquals(1, postCommitTv.roundNumber)
        assertEquals("p2", postCommitTv.doubledPlayerId)
        assertEquals(20, postCommitTv.totals["p2"])

        // Breakdown text check
        val entry = SkyjoRoundEntry(cards = listOf(-2, 7, 12), starLines3 = 1)
        assertEquals("(-2) + 7 + 12 -10 (3★) = 7", entry.breakdownText(SkyjoVariant.ACTION, doubled = false))
        assertEquals("((-2) + 7 + 12 -10 (3★)) × 2 = 14", entry.breakdownText(SkyjoVariant.ACTION, doubled = true))
        val manual = SkyjoRoundEntry(manualScore = 11)
        assertNull(manual.breakdownText(SkyjoVariant.CLASSIC, doubled = false))
        assertEquals("11 × 2 = 22", manual.breakdownText(SkyjoVariant.CLASSIC, doubled = true))
    }
}
