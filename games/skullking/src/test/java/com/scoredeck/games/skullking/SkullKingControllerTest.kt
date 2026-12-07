package com.scoredeck.games.skullking

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkullKingControllerTest {

    private fun sampleGroup(count: Int = 3): PlayerGroup {
        val players = (1..count).map { i ->
            Player(
                id = "p$i",
                name = "Pirate $i",
                colorHex = 0xFFB91C1CL
            )
        }
        return PlayerGroup(
            id = "g1",
            name = "Black Pearl",
            accentColorHex = 0xFFB91C1CL,
            players = players
        )
    }

    @Test
    fun startMatch_initializesDefaultsAndRotatesDealer() {
        val controller = SkullKingController()
        controller.startMatch(sampleGroup(3))

        val match = controller.match.value!!
        assertEquals("Black Pearl", match.groupName)
        assertEquals(SkullKingScoringMode.CLASSIC, match.scoringMode)
        assertEquals(10, match.totalRounds)
        assertEquals(1, match.round)
        assertEquals(1, match.cardsDealt)
        assertEquals("p1", match.dealerId)
        assertEquals("p2", match.firstLeadId)
        assertTrue(controller.hasActiveMatch.value)

        // Complete Round 1 (1 card): p1 bids 0 (wins 0 -> +10), p2 bids 1 (wins 1 -> +20), p3 bids 0 (wins 0 -> +10)
        controller.setBid("p1", 0)
        controller.setBid("p2", 1)
        controller.setBid("p3", 0)
        assertTrue(controller.match.value!!.canProceedToTricks)
        controller.setPhase(SkullKingRoundPhase.TRICKS)

        controller.setTricks("p1", 0)
        controller.setTricks("p2", 1)
        val autoFill = controller.match.value!!.soleRemainingTricksPlayer()
        assertNotNull(autoFill)
        assertEquals("p3", autoFill!!.first.id)
        assertEquals(0, autoFill.second)

        controller.setTricks("p3", 0)
        assertTrue(controller.match.value!!.canCommitRound)
        controller.nextRound()

        val round2 = controller.match.value!!
        assertEquals(2, round2.round)
        assertEquals(2, round2.cardsDealt)
        assertEquals(SkullKingRoundPhase.BIDDING, round2.phase)
        assertEquals("p2", round2.dealerId)
        assertEquals("p3", round2.firstLeadId)
        assertEquals(10, round2.totalScore("p1"))
        assertEquals(20, round2.totalScore("p2"))
        assertEquals(10, round2.totalScore("p3"))
        assertEquals(1, round2.history.size)
    }

    @Test
    fun krakenVoidedTricks_reducesEffectiveTricksAndClampsEnteredTricks() {
        val controller = SkullKingController()
        controller.startMatch(
            group = sampleGroup(3),
            schedule = SkullKingRoundSchedule.HIGH_SEAS // Round 1 = 6 cards
        )
        controller.setBid("p1", 2)
        controller.setBid("p2", 2)
        controller.setBid("p3", 2)
        controller.setPhase(SkullKingRoundPhase.TRICKS)

        controller.setTricks("p1", 6)
        controller.setVoidedTricks(1) // Kraken destroys 1 trick -> max 5 tricks

        val updated = controller.match.value!!
        assertEquals(5, updated.effectiveRoundTricks)
        assertEquals(5, updated.tricksOf("p1")) // clamped from 6 down to 5

        controller.setTricks("p1", 2)
        controller.setTricks("p2", 2)
        controller.setTricks("p3", 1)
        assertTrue(controller.match.value!!.canCommitRound)

        controller.nextRound()
        assertEquals(1, controller.match.value!!.history.first().voidedTricks)

        // Previous round restores voidedTricks and entries
        controller.previousRound()
        val restored = controller.match.value!!
        assertEquals(1, restored.round)
        assertEquals(1, restored.voidedTricks)
        assertEquals(2, restored.tricksOf("p1"))
        assertEquals(1, restored.tricksOf("p3"))
        assertEquals(0, restored.previousScores["p1"])
    }

    @Test
    fun bonusAndCustomAdjustments_clampProperlyAndPersistThroughPreviousRound() {
        val controller = SkullKingController()
        controller.startMatch(sampleGroup(2), customStandardRounds = 2)

        controller.setBid("p1", 1)
        controller.setBid("p2", 0)
        controller.setPhase(SkullKingRoundPhase.TRICKS)
        controller.setTricks("p1", 1)
        controller.setTricks("p2", 0)

        controller.setBonusDetails(
            playerId = "p1",
            colorFourteens = 1,
            blackFourteens = 1,
            mermaidCaptures = 0,
            pirateCaptures = 1,
            skullKingCaptures = 0,
            lootAlliances = 0,
            customBonus = 0,
            wager = 10
        )
        // Base 20 + Bonus (10+20+30=60) + Wager 10 = 90
        assertEquals(90, controller.match.value!!.roundScore("p1"))

        controller.adjustCustomBonus("p1", 10)
        assertEquals(100, controller.match.value!!.roundScore("p1"))

        // Cannot drop totalBonus below 0
        controller.adjustCustomBonus("p2", -50)
        assertEquals(0, controller.match.value!!.entryOf("p2").totalBonus)

        controller.nextRound()
        assertEquals(100, controller.match.value!!.totalScore("p1"))
        assertEquals(10, controller.match.value!!.totalScore("p2"))

        // Finish round 2
        controller.setBid("p1", 2)
        controller.setBid("p2", 0)
        controller.setPhase(SkullKingRoundPhase.TRICKS)
        controller.setTricks("p1", 2)
        controller.setTricks("p2", 0)
        controller.nextRound()

        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertEquals(listOf("p1"), finished.winners().map { it.id })
        assertEquals(140, finished.totalScore("p1"))
        assertEquals(30, finished.totalScore("p2"))

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 12345L)
        assertNotNull(record)
        assertEquals(SkullKingController.GAME_ID, record!!.gameId)
        assertEquals(2, record.rounds.size)
        assertEquals(listOf("p1"), record.winnerIds)
        assertTrue(record.extraHighlights.any { it.id == "skullking_bounty_hunter" })
    }

    @Test
    fun syncSnapshotAndRemoteActions_roundTripCorrectly() {
        val host = SkullKingController()
        host.startMatch(sampleGroup(2), scoringMode = SkullKingScoringMode.RASCAL, customStandardRounds = 3)

        assertTrue(
            host.applyRemoteActionJson(
                SkullKingSyncCodec.encodeAction(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_RASCAL_BET,
                        playerId = "p1",
                        rascalBet = SkullKingRascalBet.CANNONBALL
                    )
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SkullKingSyncCodec.encodeAction(
                    SkullKingRemoteAction(type = SkullKingActionType.SET_BID, playerId = "p1", value = 1)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SkullKingSyncCodec.encodeAction(
                    SkullKingRemoteAction(type = SkullKingActionType.SET_BID, playerId = "p2", value = 0)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SkullKingSyncCodec.encodeAction(
                    SkullKingRemoteAction(type = SkullKingActionType.SET_PHASE, phase = SkullKingRoundPhase.TRICKS)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SkullKingSyncCodec.encodeAction(
                    SkullKingRemoteAction(type = SkullKingActionType.SET_TRICKS, playerId = "p1", value = 1)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SkullKingSyncCodec.encodeAction(
                    SkullKingRemoteAction(type = SkullKingActionType.SET_TRICKS, playerId = "p2", value = 0)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SkullKingSyncCodec.encodeAction(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_BONUS,
                        playerId = "p1",
                        skullKingCaptures = 1,
                        wager = 20
                    )
                )
            )
        )

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)

        val guest = SkullKingController()
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        val guestMatch = guest.match.value!!
        assertEquals(SkullKingScoringMode.RASCAL, guestMatch.scoringMode)
        assertEquals(SkullKingRascalBet.CANNONBALL, guestMatch.entryOf("p1").rascalBet)
        // Round 1 (1 card) Cannonball direct hit = 15 + 40 bonus + 20 wager = 75
        assertEquals(75, guestMatch.roundScore("p1"))
        // Round 1 (1 card) Grapeshot direct hit = 10
        assertEquals(10, guestMatch.roundScore("p2"))

        // Invalid JSON fails gracefully
        assertFalse(guest.applySyncSnapshotJson("{invalid"))
        assertFalse(guest.applyRemoteActionJson("{invalid"))
    }

    @Test
    fun rematchAndEndMatch_resetStateProperly() {
        val controller = SkullKingController()
        controller.startMatch(sampleGroup(2), customStandardRounds = 2)
        controller.setBid("p1", 1)
        controller.setBid("p2", 0)
        controller.setPhase(SkullKingRoundPhase.TRICKS)
        controller.setTricks("p1", 1)
        controller.setTricks("p2", 0)
        controller.nextRound()

        controller.rematch()
        val reset = controller.match.value!!
        assertEquals(1, reset.round)
        assertEquals(0, reset.totalScore("p1"))
        assertTrue(reset.history.isEmpty())

        controller.endMatch()
        assertNull(controller.match.value)
        assertFalse(controller.hasActiveMatch.value)
    }

    @Test
    fun stepperHelpers_computeExpectedTargetsAndLabels() {
        assertEquals(3, skullKingStepperNextUp(maxTricks = 5, value = null, targetBid = 2))
        assertEquals(1, skullKingStepperNextDown(maxTricks = 5, value = null, targetBid = 2))
        assertNull(skullKingStepperNextUp(maxTricks = 5, value = 5, targetBid = 2))
        assertNull(skullKingStepperNextDown(maxTricks = 5, value = 0, targetBid = 2))

        assertEquals("0", skullKingStepperPillText(value = null, targetBid = 2))
        assertEquals("+0", skullKingStepperPillText(value = 2, targetBid = 2))
        assertEquals("+2", skullKingStepperPillText(value = 4, targetBid = 2))
        assertEquals("-1", skullKingStepperPillText(value = 1, targetBid = 2))
    }
}
