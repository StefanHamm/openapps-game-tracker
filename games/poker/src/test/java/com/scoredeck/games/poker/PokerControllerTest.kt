package com.scoredeck.games.poker

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PokerControllerTest {

    private fun sampleGroup(count: Int = 4): PlayerGroup {
        val names = listOf("Alice", "Bob", "Carol", "Dave", "Eve", "Frank")
        return PlayerGroup(
            id = "g1",
            name = "Friday Poker",
            accentColorHex = 0xFF0F766E,
            players = (0 until count).map { i ->
                Player(id = "p${i + 1}", name = names[i], colorHex = 0xFF0F766E)
            }
        )
    }

    @Test
    fun startMatchInitializesStacksBlindsAndSeatRoles() {
        val controller = PokerController()
        controller.startMatch(
            group = sampleGroup(4),
            startingStack = 1000,
            smallBlind = 10,
            bigBlind = 20,
            chipUnit = 5
        )

        val match = controller.match.value
        assertNotNull(match)
        assertTrue(controller.hasActiveMatch.value)
        assertEquals(4000, match!!.totalChipsOnTable)
        assertEquals(4000, match.totalBuyIns)
        assertEquals(0, match.chipDiscrepancy)

        val roles = match.seatRoles()
        assertEquals(PokerSeatRole.DEALER, roles["p1"])
        assertEquals(PokerSeatRole.SMALL_BLIND, roles["p2"])
        assertEquals(PokerSeatRole.BIG_BLIND, roles["p3"])
        assertNull(roles["p4"])
    }

    @Test
    fun headsUpAssignsDealerAsSmallBlind() {
        val controller = PokerController()
        controller.startMatch(sampleGroup(2))
        val roles = controller.match.value!!.seatRoles()

        assertEquals(PokerSeatRole.DEALER_SMALL_BLIND, roles["p1"])
        assertEquals(PokerSeatRole.BIG_BLIND, roles["p2"])
    }

    @Test
    fun rebuyIncreasesChipsAndBuyInWithoutChangingNetProfit() {
        val controller = PokerController()
        controller.startMatch(sampleGroup(3), startingStack = 1000)

        assertTrue(controller.setExactChips("p1", 0))
        assertEquals(-1000, controller.match.value!!.seat("p1")!!.netProfit)

        assertTrue(controller.rebuy("p1", 1000))
        val seat = controller.match.value!!.seat("p1")!!
        assertEquals(1000, seat.chips)
        assertEquals(2000, seat.totalBuyIn)
        assertEquals(2, seat.buyInCount)
        assertEquals(-1000, seat.netProfit)
    }

    @Test
    fun applySidePotUpdatesStacksWinsHistoryDealerAndSupportsUndo() {
        val controller = PokerController()
        controller.startMatch(sampleGroup(3), startingStack = 1000)

        val applied = controller.applySidePot(
            contributions = listOf(
                PotContributionInput("p1", 200),
                PotContributionInput("p2", 500),
                PotContributionInput("p3", 500)
            ),
            winnersByPot = mapOf(
                0 to listOf("p1"), // p1 wins Main Pot (600)
                1 to listOf("p2")  // p2 wins Side Pot (600)
            ),
            rotateDealer = true
        )

        assertTrue(applied)
        val after = controller.match.value!!
        assertEquals(1400, after.seat("p1")!!.chips) // 1000 - 200 + 600
        assertEquals(1100, after.seat("p2")!!.chips) // 1000 - 500 + 600
        assertEquals(500, after.seat("p3")!!.chips)  // 1000 - 500
        assertEquals(3000, after.totalChipsOnTable)
        assertEquals(1, after.seat("p1")!!.handsWon)
        assertEquals(1, after.seat("p2")!!.handsWon)
        assertEquals(0, after.seat("p3")!!.handsWon)
        assertEquals(1, after.dealerIndex)
        assertEquals(1, after.potHistory.size)
        assertEquals(1, controller.currentRound.value)

        // Undo restores stacks, wins, dealer, and history
        assertTrue(controller.canUndo.value)
        assertTrue(controller.undo())
        val undone = controller.match.value!!
        assertEquals(1000, undone.seat("p1")!!.chips)
        assertEquals(0, undone.seat("p1")!!.handsWon)
        assertEquals(0, undone.dealerIndex)
        assertTrue(undone.potHistory.isEmpty())
    }

    @Test
    fun syncSnapshotAndRemoteActionRoundTrip() {
        val host = PokerController()
        host.startMatch(sampleGroup(3), startingStack = 1000)
        host.adjustChips("p1", 200)
        host.adjustHandsWon("p1", 1)

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)

        val guest = PokerController()
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals(1200, guest.match.value!!.seat("p1")!!.chips)
        assertEquals(1, guest.match.value!!.seat("p1")!!.handsWon)

        val remoteQuickSplit = PokerSyncCodec.encodeAction(
            PokerRemoteAction(
                type = PokerActionType.APPLY_QUICK_SPLIT,
                value = 300,
                winnerIds = listOf("p2", "p3"),
                rotateDealer = true
            )
        )
        assertTrue(host.applyRemoteActionJson(remoteQuickSplit))
        assertEquals(1150, host.match.value!!.seat("p2")!!.chips)
        assertEquals(1150, host.match.value!!.seat("p3")!!.chips)
        assertEquals(1, host.match.value!!.seat("p2")!!.handsWon)
        assertEquals(1, host.match.value!!.seat("p3")!!.handsWon)
    }

    @Test
    fun completedMatchRecordRanksByNetProfitEvenWithRebuys() {
        val controller = PokerController()
        controller.startMatch(sampleGroup(2), startingStack = 1000)

        // p1 ends with 1500 on 1 buy-in (+500 net)
        controller.setExactChips("p1", 1500)
        // p2 rebuys twice (3000 total buy-in) and ends with 2500 (-500 net)
        controller.rebuy("p2", 2000)
        controller.setExactChips("p2", 2500)

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 123456L)
        assertNotNull(record)
        assertEquals(PokerController.GAME_ID, record!!.gameId)
        assertEquals(500, record.finalScores["p1"])
        assertEquals(-500, record.finalScores["p2"])
        assertEquals(listOf("p1"), record.winnerIds)
        assertEquals(1, record.placementRanks["p1"])
        assertEquals(2, record.placementRanks["p2"])
        assertFalse(record.tracksLife)
    }
}
