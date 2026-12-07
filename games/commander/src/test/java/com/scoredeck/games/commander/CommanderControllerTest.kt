package com.scoredeck.games.commander

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.MatchScoreKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommanderControllerTest {

    private fun sampleGroup(count: Int = 4): PlayerGroup {
        val names = listOf("Alice", "Bob", "Cara", "Dan", "Eli", "Fay", "Gus")
        val players = (0 until count).map { idx ->
            Player(
                id = "p${idx + 1}",
                name = names[idx],
                colorHex = 0xFF4F46E5 + idx * 0x111111L
            )
        }
        return PlayerGroup(
            id = "g1",
            name = "Friday EDH Pod",
            accentColorHex = 0xFFD97706,
            players = players
        )
    }

    @Test
    fun startMatch_enforcesPlayerCountBoundsAndSeatOrder() {
        val controller = CommanderController()

        controller.startMatch(sampleGroup(1))
        assertNull(controller.match.value)
        assertFalse(controller.hasActiveMatch.value)

        controller.startMatch(sampleGroup(7))
        assertNull(controller.match.value)

        val pod = sampleGroup(4)
        controller.startMatch(
            group = pod,
            startingLife = 40,
            seatOrderIds = listOf("p3", "p1", "p4", "p2"),
            tableLayout = CommanderTableLayout.FACE_TO_FACE,
            linkCommanderDamageToLife = true
        )

        val match = controller.match.value
        assertNotNull(match)
        assertTrue(controller.hasActiveMatch.value)
        assertEquals(listOf("p3", "p1", "p4", "p2"), match!!.players.map { it.id })
        assertEquals(40, match.startingLife)
        assertEquals(CommanderTableLayout.FACE_TO_FACE, match.tableLayout)
        assertEquals(1, controller.currentRound.value)
    }

    @Test
    fun lifeAndCommanderDamage_linksLifeAndTriggersLethalAt21() {
        val controller = CommanderController()
        controller.startMatch(sampleGroup(4))

        // Deal 15 commander damage from p2 to p1 (linked to life)
        assertTrue(controller.adjustCommanderDamage("p1", "p2", 15))
        var p1 = controller.match.value!!.seat("p1")!!
        assertEquals(15, p1.commanderDamageFrom("p2"))
        assertEquals(25, p1.life)
        assertFalse(p1.isEliminated)

        // Self commander damage is rejected
        assertFalse(controller.adjustCommanderDamage("p1", "p1", 5))

        // Deal 6 more commander damage -> 21 lethal!
        assertTrue(controller.adjustCommanderDamage("p1", "p2", 6))
        p1 = controller.match.value!!.seat("p1")!!
        assertEquals(21, p1.commanderDamageFrom("p2"))
        assertEquals(19, p1.life)
        assertTrue(p1.isEliminated)
        assertEquals(CommanderEliminationReason.COMMANDER_DAMAGE, p1.eliminationReason)

        // Unlink commander damage from life and verify reducing commander damage does not change life
        assertTrue(controller.setLinkCommanderDamageToLife(false))
        assertTrue(controller.adjustCommanderDamage("p1", "p2", -5))
        p1 = controller.match.value!!.seat("p1")!!
        assertEquals(16, p1.commanderDamageFrom("p2"))
        assertEquals(19, p1.life)
        assertFalse(p1.isEliminated)
    }

    @Test
    fun poisonTaxMonarchInitiativeAndConcede_behaveAccordingToRules() {
        val controller = CommanderController()
        controller.startMatch(sampleGroup(3))

        // Poison lethal at 10
        assertTrue(controller.adjustPoison("p1", 10))
        assertEquals(CommanderEliminationReason.POISON, controller.match.value!!.seat("p1")!!.eliminationReason)

        // Commander tax increments in steps of +2 mana per cast and clamps at 0
        assertTrue(controller.adjustCommanderCasts("p2", 3))
        assertEquals(6, controller.match.value!!.seat("p2")!!.commanderTaxMana)
        assertTrue(controller.adjustCommanderCasts("p2", -10))
        assertEquals(0, controller.match.value!!.seat("p2")!!.commanderTaxMana)
        assertFalse(controller.adjustCommanderCasts("p2", -1))

        // Monarch transfers cleanly between players and toggles off on second tap
        assertTrue(controller.toggleMonarch("p2"))
        assertEquals("p2", controller.match.value!!.monarchPlayerId)
        assertTrue(controller.toggleMonarch("p3"))
        assertEquals("p3", controller.match.value!!.monarchPlayerId)
        assertTrue(controller.toggleMonarch("p3"))
        assertNull(controller.match.value!!.monarchPlayerId)

        // Initiative transfers cleanly
        assertTrue(controller.toggleInitiative("p2"))
        assertEquals("p2", controller.match.value!!.initiativePlayerId)
        assertTrue(controller.toggleInitiative("p3"))
        assertEquals("p3", controller.match.value!!.initiativePlayerId)

        // Conceding p2 leaves p3 as sole winner
        assertTrue(controller.toggleConceded("p2"))
        assertEquals("p3", controller.match.value!!.soleWinner()?.id)
        assertTrue(controller.match.value!!.isFinished())
    }

    @Test
    fun undoSwapSeatsAndRematch_workCleanly() {
        val controller = CommanderController()
        controller.startMatch(sampleGroup(4))
        assertFalse(controller.canUndo.value)

        controller.adjustLife("p1", -7)
        assertTrue(controller.canUndo.value)
        assertEquals(33, controller.match.value!!.seat("p1")!!.life)

        controller.swapSeats("p1", "p4")
        assertEquals(listOf("p4", "p2", "p3", "p1"), controller.match.value!!.players.map { it.id })

        // Undo seat swap
        assertTrue(controller.undo())
        assertEquals(listOf("p1", "p2", "p3", "p4"), controller.match.value!!.players.map { it.id })

        // Undo life change
        assertTrue(controller.undo())
        assertEquals(40, controller.match.value!!.seat("p1")!!.life)
        assertFalse(controller.canUndo.value)

        // Dirty state then rematch resets counters but keeps seat order
        controller.adjustLife("p2", -12)
        controller.toggleMonarch("p3")
        controller.nextTurn()
        assertEquals(2, controller.match.value!!.turn)

        assertTrue(controller.rematch())
        val reset = controller.match.value!!
        assertEquals(1, reset.turn)
        assertNull(reset.monarchPlayerId)
        assertTrue(reset.players.all { it.life == 40 && it.poison == 0 && it.commanderCasts == 0 })
        assertFalse(reset.hasRecordedChanges)
    }

    @Test
    fun syncSnapshotAndRemoteActions_roundTripCorrectly() {
        val host = CommanderController()
        val guest = CommanderController()

        host.startMatch(sampleGroup(4))

        val actions = listOf(
            CommanderRemoteAction(CommanderActionType.ADJUST_LIFE, playerId = "p1", delta = -5),
            CommanderRemoteAction(CommanderActionType.ADJUST_COMMANDER_DAMAGE, playerId = "p2", sourcePlayerId = "p1", delta = 8),
            CommanderRemoteAction(CommanderActionType.ADJUST_POISON, playerId = "p3", delta = 4),
            CommanderRemoteAction(CommanderActionType.ADJUST_COMMANDER_CASTS, playerId = "p4", delta = 2),
            CommanderRemoteAction(CommanderActionType.TOGGLE_MONARCH, playerId = "p1"),
            CommanderRemoteAction(CommanderActionType.TOGGLE_INITIATIVE, playerId = "p2"),
            CommanderRemoteAction(CommanderActionType.SET_FIRST_PLAYER, playerId = "p3"),
            CommanderRemoteAction(CommanderActionType.SET_TABLE_LAYOUT, tableLayout = CommanderTableLayout.FACE_TO_FACE),
            CommanderRemoteAction(CommanderActionType.NEXT_TURN)
        )

        actions.forEach { action ->
            val encoded = CommanderSyncCodec.encodeAction(action)
            assertTrue(host.applyRemoteActionJson(encoded))
        }

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))

        val synced = guest.match.value!!
        assertEquals(35, synced.seat("p1")!!.life)
        assertEquals(32, synced.seat("p2")!!.life)
        assertEquals(8, synced.seat("p2")!!.commanderDamageFrom("p1"))
        assertEquals(4, synced.seat("p3")!!.poison)
        assertEquals(4, synced.seat("p4")!!.commanderTaxMana)
        assertEquals("p1", synced.monarchPlayerId)
        assertEquals("p2", synced.initiativePlayerId)
        assertEquals("p3", synced.firstPlayerId)
        assertEquals(CommanderTableLayout.FACE_TO_FACE, synced.tableLayout)
        assertEquals(2, synced.turn)
    }

    @Test
    fun statsRecordAndCastScoreboard_preserveLifeProgressionAndHighlights() {
        val controller = CommanderController()
        controller.startMatch(sampleGroup(3))

        // No recorded changes yet -> completed record is null, live snapshot is non-null
        assertNull(controller.buildCompletedMatchRecord())
        assertNotNull(controller.buildLiveMatchSnapshot())

        controller.adjustLife("p1", -6) // 34
        controller.nextTurn() // Turn 2
        controller.adjustCommanderDamage("p2", "p1", 12) // p2 -> 28, p1 dealt 12 cmdr dmg
        controller.adjustPoison("p3", 6)
        controller.adjustCommanderCasts("p1", 3)
        controller.toggleMonarch("p1")
        controller.nextTurn() // Turn 3
        controller.adjustLife("p2", -28) // p2 -> 0 (KO)
        controller.adjustPoison("p3", 4) // p3 -> 10 (KO)

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 123456L)
        assertNotNull(record)
        assertEquals(CommanderController.GAME_ID, record!!.gameId)
        assertEquals(MatchScoreKind.RUNNING_TOTAL, record.scoreKind)
        assertEquals(listOf("p1"), record.winnerIds)
        assertEquals(34, record.finalScores["p1"])
        assertEquals(0, record.finalScores["p2"])
        assertEquals(40, record.finalScores["p3"])

        // Life starts at 40. Turn deltas are changes, so opening + deltas == final life.
        // A poison knockout still at 40 life must not outrank the winner.
        record.players.forEach { player ->
            val opening = record.openingScores[player.id]
            assertEquals(40, opening)
            val life = opening!! + record.rounds.sumOf { it.deltas[player.id] ?: 0 }
            assertEquals(record.finalScores[player.id], life)
        }
        assertTrue(record.rounds.none { round -> round.deltas.values.any { it >= 30 } })
        assertEquals(-6, record.rounds.first().deltas["p1"])
        assertEquals(1, record.placementRanks["p1"])
        assertEquals(2, record.placementRanks["p3"])
        assertEquals(3, record.placementRanks["p2"])

        val highlightIds = record.extraHighlights.map { it.id }.toSet()
        assertTrue("commander_slayer" in highlightIds)
        assertTrue("commander_heavy_caster" in highlightIds)
        assertTrue("commander_toxic" in highlightIds)
        assertTrue("commander_monarch" in highlightIds)

        val cast = controller.castScoreboard.value
        assertNotNull(cast)
        assertEquals("p1", cast!!.rankedScores.first().player.id)
        assertTrue(cast.rankedScores.first().isLeader)
    }

    @Test
    fun seatGrid_ordersPerimeterSeatsClockwiseForAllPlayerCounts() {
        // 4 players (both layouts): TL=0, TR=1, BL=3, BR=2 -> clockwise perimeter 0 -> 1 -> 2 -> 3
        listOf(CommanderTableLayout.SIDE_BY_SIDE, CommanderTableLayout.FACE_TO_FACE).forEach { layout ->
            val rows = buildCommanderSeatGrid(4, layout)
            assertEquals(2, rows.size)
            assertEquals(listOf(0, 1), rows[0].cells.map { it.seatIndex })
            assertEquals(listOf(3, 2), rows[1].cells.map { it.seatIndex })
        }

        // 5 players: TL=0, TR=1, MR=2, Bottom=3, ML=4
        val fiveRows = buildCommanderSeatGrid(5, CommanderTableLayout.SIDE_BY_SIDE)
        assertEquals(listOf(0, 1), fiveRows[0].cells.map { it.seatIndex })
        assertEquals(listOf(4, 2), fiveRows[1].cells.map { it.seatIndex })
        assertEquals(listOf(3), fiveRows[2].cells.map { it.seatIndex })

        // 6 players: TL=0, TR=1, MR=2, BR=3, BL=4, ML=5
        val sixRows = buildCommanderSeatGrid(6, CommanderTableLayout.SIDE_BY_SIDE)
        assertEquals(listOf(0, 1), sixRows[0].cells.map { it.seatIndex })
        assertEquals(listOf(5, 2), sixRows[1].cells.map { it.seatIndex })
        assertEquals(listOf(4, 3), sixRows[2].cells.map { it.seatIndex })
    }

    @Test
    fun anchorSeatMapping_placesPlayerOneAtAnchorAndFollowsClockwise() {
        val sequence = listOf("Alice", "Bob", "Cara", "Dan")

        // Anchor at seat 0 (Top-Left)
        assertEquals(
            listOf("Alice", "Bob", "Cara", "Dan"),
            mapPlayersClockwiseFromAnchor(sequence, anchorSeatIndex = 0)
        )

        // Anchor at seat 2 (Bottom-Right): BR=Alice, BL=Bob, TL=Cara, TR=Dan
        val anchoredAt2 = mapPlayersClockwiseFromAnchor(sequence, anchorSeatIndex = 2)
        assertEquals(listOf("Cara", "Dan", "Alice", "Bob"), anchoredAt2)
        assertEquals(0, clockwiseOrderIndexForSeat(seatIndex = 2, anchorSeatIndex = 2, playerCount = 4))
        assertEquals(1, clockwiseOrderIndexForSeat(seatIndex = 3, anchorSeatIndex = 2, playerCount = 4))
        assertEquals(2, clockwiseOrderIndexForSeat(seatIndex = 0, anchorSeatIndex = 2, playerCount = 4))
        assertEquals(3, clockwiseOrderIndexForSeat(seatIndex = 1, anchorSeatIndex = 2, playerCount = 4))

        // Anchor at seat 3 (Bottom-Left): BL=Alice, TL=Bob, TR=Cara, BR=Dan
        assertEquals(
            listOf("Bob", "Cara", "Dan", "Alice"),
            mapPlayersClockwiseFromAnchor(sequence, anchorSeatIndex = 3)
        )
    }
}
