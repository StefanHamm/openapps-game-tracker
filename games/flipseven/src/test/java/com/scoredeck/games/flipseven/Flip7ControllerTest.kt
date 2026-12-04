package com.scoredeck.games.flipseven

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Flip7ControllerTest {

    private val sampleGroup = PlayerGroup(
        id = "g1",
        name = "Friday Crew",
        accentColorHex = 0xFF4F46E5,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Maya", colorHex = 0xFF059669)
        )
    )

    @Test
    fun `card selection applies official Flip 7 classic scoring order`() {
        val controller = Flip7Controller()
        controller.startMatch(sampleGroup, targetScore = 200)

        // Number cards: 3 + 7 + 10 = 20
        controller.toggleNumberCard("p1", 3)
        controller.toggleNumberCard("p1", 7)
        controller.toggleNumberCard("p1", 10)
        assertEquals(20, controller.match.value?.roundScore("p1"))

        // Classic mode rejects Vengeance-only card 13, Lucky 13, and negative modifiers
        controller.toggleNumberCard("p1", 13)
        controller.toggleLucky13("p1")
        controller.toggleModifierCard("p1", Flip7ModifierCard.MINUS_4)
        assertEquals(listOf(3, 7, 10), controller.match.value?.handOf("p1")?.numberCards)
        assertFalse(controller.match.value?.handOf("p1")?.hasLucky13 == true)
        assertTrue(controller.match.value?.handOf("p1")?.modifiers?.isEmpty() == true)

        // x2 doubles number cards only: 20 * 2 = 40
        controller.toggleModifierCard("p1", Flip7ModifierCard.DOUBLE)
        assertEquals(40, controller.match.value?.roundScore("p1"))

        // Flat modifier (+4) added AFTER x2: 40 + 4 = 44
        controller.toggleModifierCard("p1", Flip7ModifierCard.PLUS_4)
        assertEquals(44, controller.match.value?.roundScore("p1"))

        // Collecting 7 unique number cards triggers automatic +15 Flip 7 bonus (not doubled)
        controller.toggleNumberCard("p1", 0)
        controller.toggleNumberCard("p1", 1)
        controller.toggleNumberCard("p1", 2)
        controller.toggleNumberCard("p1", 5)
        // Number sum = 0+1+2+3+5+7+10 = 28 -> *2 = 56 -> +4 = 60 -> +15 = 75
        assertTrue(controller.match.value?.handOf("p1")?.hasFlip7Bonus(Flip7DeckMode.CLASSIC) == true)
        assertEquals(75, controller.match.value?.roundScore("p1"))

        // Cannot add an 8th unique number card
        controller.toggleNumberCard("p1", 12)
        assertEquals(7, controller.match.value?.handOf("p1")?.numberCards?.size)
        assertEquals(75, controller.match.value?.roundScore("p1"))

        // Deselecting a card removes Flip 7 bonus
        controller.toggleNumberCard("p1", 0)
        assertFalse(controller.match.value?.handOf("p1")?.hasFlip7Bonus(Flip7DeckMode.CLASSIC) == true)
        assertEquals(60, controller.match.value?.roundScore("p1"))
    }

    @Test
    fun `bust clear next round and previous round work cleanly`() {
        val controller = Flip7Controller()
        controller.startMatch(sampleGroup, targetScore = 200)

        controller.toggleNumberCard("p2", 8)
        controller.toggleNumberCard("p2", 12)
        assertEquals(20, controller.match.value?.totalScore("p2"))

        // Bust zeroes round score
        controller.toggleBust("p2")
        assertTrue(controller.match.value?.handOf("p2")?.busted == true)
        assertEquals(0, controller.match.value?.roundScore("p2"))
        assertEquals(0, controller.match.value?.totalScore("p2"))

        // Un-bust restores hand score
        controller.toggleBust("p2")
        assertFalse(controller.match.value?.handOf("p2")?.busted == true)
        assertEquals(20, controller.match.value?.totalScore("p2"))

        // Next round commits score and resets hands
        controller.nextRound()
        val match = controller.match.value!!
        assertEquals(2, match.round)
        assertEquals(1, match.history.size)
        assertEquals(20, match.history.first().deltas["p2"])
        assertEquals(20, match.previousScores["p2"])
        assertEquals(0, match.roundScore("p2"))
        assertEquals(20, match.totalScore("p2"))
        assertTrue(match.handOf("p2").isEmpty)

        // Previous round restores round 1 state and hand
        controller.previousRound()
        val restored = controller.match.value!!
        assertEquals(1, restored.round)
        assertTrue(restored.history.isEmpty())
        assertEquals(0, restored.previousScores["p2"])
        assertEquals(listOf(8, 12), restored.handOf("p2").numberCards)
        assertEquals(20, restored.totalScore("p2"))
    }

    @Test
    fun `vengeance standard rules apply lucky 13 zero penalty divide by 2 floor and unlucky 7`() {
        val controller = Flip7Controller()
        controller.startMatch(
            group = sampleGroup,
            targetScore = 200,
            deckMode = Flip7DeckMode.VENGEANCE,
            brutalMode = false
        )

        // Regular 13 + Lucky 13 + 9 = 35 -> ÷2 rounds down to 17 -> -6 = 11
        controller.toggleNumberCard("p1", 13)
        controller.toggleLucky13("p1")
        controller.toggleNumberCard("p1", 9)
        controller.toggleModifierCard("p1", Flip7ModifierCard.HALF)
        controller.toggleModifierCard("p1", Flip7ModifierCard.MINUS_6)
        assertEquals(3, controller.match.value?.handOf("p1")?.numberCardCount(Flip7DeckMode.VENGEANCE))
        assertEquals(11, controller.match.value?.roundScore("p1"))

        // Classic positive modifiers are ignored in Vengeance-only mode
        controller.toggleModifierCard("p1", Flip7ModifierCard.PLUS_10)
        assertEquals(11, controller.match.value?.roundScore("p1"))

        // Standard mode floors negative totals at 0
        controller.toggleModifierCard("p1", Flip7ModifierCard.MINUS_10)
        controller.toggleModifierCard("p1", Flip7ModifierCard.MINUS_8)
        assertEquals(0, controller.match.value?.roundScore("p1"))

        // Unlucky 7 wipes all other cards and modifiers, keeping only 7
        controller.applyUnlucky7("p1")
        val afterUnlucky = controller.match.value?.handOf("p1")!!
        assertEquals(listOf(7), afterUnlucky.numberCards)
        assertFalse(afterUnlucky.hasLucky13)
        assertTrue(afterUnlucky.modifiers.isEmpty())
        assertEquals(7, controller.match.value?.roundScore("p1"))

        // Zero card zeroes round score unless Flip 7 is achieved
        controller.toggleNumberCard("p2", 0)
        controller.toggleNumberCard("p2", 10)
        controller.toggleNumberCard("p2", 12)
        assertTrue(controller.match.value?.handOf("p2")?.hasZeroPenalty(Flip7DeckMode.VENGEANCE) == true)
        assertEquals(0, controller.match.value?.roundScore("p2"))

        // Completing Flip 7 (with Lucky 13 as the 7th card) lifts the Zero penalty
        controller.toggleNumberCard("p2", 1)
        controller.toggleNumberCard("p2", 2)
        controller.toggleNumberCard("p2", 13)
        controller.toggleLucky13("p2")
        // 0 + 1 + 2 + 10 + 12 + 13 + 13 = 51 + 15 Flip 7 bonus = 66
        assertTrue(controller.match.value?.handOf("p2")?.hasFlip7Bonus(Flip7DeckMode.VENGEANCE) == true)
        assertFalse(controller.match.value?.handOf("p2")?.hasZeroPenalty(Flip7DeckMode.VENGEANCE) == true)
        assertEquals(66, controller.match.value?.roundScore("p2"))
    }

    @Test
    fun `vengeance brutal mode allows negative scores bust modifiers and flip 7 attack`() {
        val controller = Flip7Controller()
        controller.startMatch(
            group = sampleGroup,
            targetScore = 200,
            deckMode = Flip7DeckMode.VENGEANCE,
            brutalMode = true
        )

        // Busted player can still receive negative modifiers in Brutal Mode
        controller.toggleNumberCard("p2", 5)
        controller.toggleBust("p2")
        controller.toggleModifierCard("p2", Flip7ModifierCard.MINUS_6)
        assertTrue(controller.match.value?.handOf("p2")?.busted == true)
        assertEquals(-6, controller.match.value?.roundScore("p2"))

        // Alex completes Flip 7 (1+2+3+4+5+6+7 = 28) and attacks Maya with -15 instead of taking +15
        (1..7).forEach { controller.toggleNumberCard("p1", it) }
        assertEquals(43, controller.match.value?.roundScore("p1"))

        controller.setFlip7AttackTarget("p1", "p2")
        assertEquals(28, controller.match.value?.roundScore("p1"))
        assertEquals(15, controller.match.value?.incomingFlip7Penalty("p2"))
        assertEquals(-21, controller.match.value?.roundScore("p2"))

        // Committing round records negative delta and previousRound restores it cleanly
        controller.nextRound()
        assertEquals(28, controller.match.value?.totalScore("p1"))
        assertEquals(-21, controller.match.value?.totalScore("p2"))

        controller.previousRound()
        assertEquals(28, controller.match.value?.roundScore("p1"))
        assertEquals(-21, controller.match.value?.roundScore("p2"))

        // Dropping below 7 cards clears the Flip 7 attack target
        controller.toggleNumberCard("p1", 7)
        assertNull(controller.match.value?.handOf("p1")?.flip7AttackTargetId)
        assertEquals(-6, controller.match.value?.roundScore("p2"))
    }

    @Test
    fun `combined mode supports both positive and negative modifiers cleanly`() {
        val controller = Flip7Controller()
        controller.startMatch(
            group = sampleGroup,
            targetScore = 200,
            deckMode = Flip7DeckMode.COMBINED,
            brutalMode = false
        )

        controller.toggleNumberCard("p1", 10)
        controller.toggleNumberCard("p1", 13) // sum = 23
        controller.toggleModifierCard("p1", Flip7ModifierCard.DOUBLE)
        controller.toggleModifierCard("p1", Flip7ModifierCard.HALF) // ×2 and ÷2 cancel -> 23
        controller.toggleModifierCard("p1", Flip7ModifierCard.PLUS_8)
        controller.toggleModifierCard("p1", Flip7ModifierCard.MINUS_4) // +4 net
        assertEquals(27, controller.match.value?.roundScore("p1"))
    }

    @Test
    fun `winner is detected once target score is reached`() {
        val controller = Flip7Controller()
        controller.startMatch(sampleGroup, targetScore = 50)
        assertNull(controller.match.value?.winner())

        controller.toggleNumberCard("p2", 10)
        controller.toggleNumberCard("p2", 11)
        controller.toggleNumberCard("p2", 12) // sum = 33
        controller.toggleModifierCard("p2", Flip7ModifierCard.DOUBLE) // 66 >= 50
        assertEquals("p2", controller.match.value?.winner()?.id)
    }

    @Test
    fun `sync snapshot and remote guest expansion actions round-trip across controllers`() {
        val host = Flip7Controller()
        val guest = Flip7Controller()

        host.startMatch(
            group = sampleGroup,
            targetScore = 200,
            deckMode = Flip7DeckMode.VENGEANCE,
            brutalMode = true
        )
        host.toggleNumberCard("p1", 13)
        host.toggleLucky13("p1") // 26

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals(Flip7DeckMode.VENGEANCE, guest.match.value?.deckMode)
        assertTrue(guest.match.value?.isBrutalActive == true)
        assertEquals(26, guest.match.value?.totalScore("p1"))
        assertTrue(guest.match.value?.handOf("p1")?.hasLucky13 == true)

        // Guest selects -6 modifier collaboratively
        val modActionJson = Flip7SyncCodec.encodeAction(
            Flip7RemoteAction(
                type = Flip7ActionType.TOGGLE_MODIFIER_CARD,
                playerId = "p1",
                modifier = Flip7ModifierCard.MINUS_6
            )
        )
        assertTrue(host.applyRemoteActionJson(modActionJson))
        assertEquals(20, host.match.value?.totalScore("p1"))

        // Guest triggers Unlucky 7 collaboratively
        val unluckyActionJson = Flip7SyncCodec.encodeAction(
            Flip7RemoteAction(
                type = Flip7ActionType.APPLY_UNLUCKY_7,
                playerId = "p1"
            )
        )
        assertTrue(host.applyRemoteActionJson(unluckyActionJson))
        assertEquals(7, host.match.value?.totalScore("p1"))

        // Host broadcasts updated snapshot back to Guest
        assertTrue(guest.applySyncSnapshotJson(host.exportSyncSnapshotJson()!!))
        assertEquals(7, guest.match.value?.totalScore("p1"))
    }

    @Test
    fun `plugin descriptor exposes tracked BuildConfig version`() {
        val semVer = Regex("""^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$""")
        assertEquals(BuildConfig.TRACKER_VERSION, Flip7Plugin.descriptor.version)
        assertTrue(semVer.matches(Flip7Plugin.descriptor.version))
    }

    @Test
    fun `match record exports rounds winners and flip7 specific highlights`() {
        val controller = Flip7Controller()
        controller.startMatch(sampleGroup, targetScore = 200)

        // Fresh match has no completed record yet, but live snapshot is available
        assertNull(controller.buildCompletedMatchRecord(completedAtEpochMs = 1000L))
        assertNotNull(controller.buildLiveMatchSnapshot())

        // Round 1: Alex hits 7 cards (+15 Flip 7!) + x2, Maya busts
        listOf(0, 1, 2, 3, 4, 5, 6).forEach { controller.toggleNumberCard("p1", it) }
        controller.toggleModifierCard("p1", Flip7ModifierCard.DOUBLE)
        controller.toggleBust("p2")
        controller.nextRound()

        // Round 2: Alex uses x2 + +10, Maya busts again
        controller.toggleNumberCard("p1", 10)
        controller.toggleModifierCard("p1", Flip7ModifierCard.DOUBLE)
        controller.toggleModifierCard("p1", Flip7ModifierCard.PLUS_10)
        controller.toggleBust("p2")
        controller.nextRound()

        // Round 3: Alex scores 8, Maya scores 12
        controller.toggleNumberCard("p1", 8)
        controller.toggleNumberCard("p2", 12)

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 5000L)
        assertNotNull(record)
        record!!
        assertEquals("flip7", record.gameId)
        assertEquals(3, record.rounds.size)
        assertEquals(listOf("p1"), record.winnerIds)
        assertEquals(95, record.finalScores["p1"])
        assertEquals(12, record.finalScores["p2"])

        val highlightIds = record.extraHighlights.map { it.id }.toSet()
        assertTrue("flip7_seven_cards" in highlightIds)
        assertTrue("flip7_most_busts" in highlightIds)
        assertTrue("flip7_cool_head" in highlightIds)
        assertTrue("flip7_double_trouble" in highlightIds)
        assertTrue("flip7_modifier_magnet" in highlightIds)
    }

    @Test
    fun `a blank hand is missing and a bust counts as entered`() {
        val controller = Flip7Controller()
        controller.startMatch(sampleGroup, targetScore = 200)
        val open = controller.match.value!!
        assertEquals(listOf("Alex", "Maya"), open.playersMissingRoundEntry().map { it.name })
        assertFalse(open.hasInProgressEntries)

        controller.toggleBust("p1")
        val afterBust = controller.match.value!!
        assertEquals(listOf("Maya"), afterBust.playersMissingRoundEntry().map { it.name })
        assertTrue(afterBust.hasInProgressEntries)
    }
}
