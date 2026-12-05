package com.scoredeck.games.wizard

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies Wizard counting logic against the official rules across all three game modes:
 * - Wizard Standard (60-card deck, +20 + 10/trick exact, -10/|diff| miss, Hook Rule, trick conservation)
 * - Wizard Extended (66-card Anniversary Edition: Bomb destroyed tricks & Cloud bid adjustments)
 * - Wizard Extreme (AMIGO: colored=2, black=3, white=4 penalty seals, Black Magician max(0, 4 - others' black), lowest wins)
 */
class WizardRulesScoringTest {

    private val threePlayerGroup = PlayerGroup(
        id = "g3",
        name = "Wizards",
        accentColorHex = 0xFF7C3AED,
        players = listOf(
            Player(id = "p1", name = "Alice", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Bob", colorHex = 0xFF059669),
            Player(id = "p3", name = "Cara", colorHex = 0xFFD97706)
        )
    )

    @Test
    fun `standard wizard scoring formula holds across exact hits over tricks and under tricks`() {
        // Exact bids 0..20 => +20 + 10 * tricks
        for (tricks in 0..20) {
            val entry = WizardPlayerEntry(bid = tricks, tricks = tricks)
            assertTrue(entry.isExactHit)
            assertEquals(20 + 10 * tricks, entry.calculateScore())
        }

        // Missed bids are symmetric for over-tricking and under-tricking: -10 * |tricks - bid|
        for (diff in 1..10) {
            val overTricked = WizardPlayerEntry(bid = 2, tricks = 2 + diff)
            val underTricked = WizardPlayerEntry(bid = 10, tricks = 10 - diff)
            assertFalse(overTricked.isExactHit)
            assertFalse(underTricked.isExactHit)
            assertEquals(-10 * diff, overTricked.calculateScore())
            assertEquals(-10 * diff, underTricked.calculateScore())
        }
    }

    @Test
    fun `hook rule computes exact forbidden dealer bid and allows any bid when others already exceed round`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 5, bidRule = WizardBidRule.FORBID_EVEN)

        // Advance to Round 3 (dealer = p3, 3 tricks total)
        repeat(2) { roundIdx ->
            val r = roundIdx + 1
            controller.setBid("p1", 0); controller.setBid("p2", 0); controller.setBid("p3", 0)
            controller.setPhase(WizardRoundPhase.TRICKS)
            controller.setTricks("p1", r); controller.setTricks("p2", 0); controller.setTricks("p3", 0)
            controller.nextRound()
        }

        val r3 = controller.match.value!!
        assertEquals(3, r3.round)
        assertEquals("p3", r3.dealerId)
        assertEquals("p1", r3.firstBidderId)

        // p1 bids 1, p2 bids 1 => sum is 2, so dealer p3 is forbidden from bidding 1 (3 - 2 = 1)
        controller.setBid("p1", 1)
        controller.setBid("p2", 1)
        assertEquals(1, controller.match.value!!.forbiddenDealerBid())
        controller.setBid("p3", 1)
        assertNull(controller.match.value!!.bidOf("p3"))

        // If non-dealers already bid MORE than round count (2 + 2 = 4 > 3), no bid in 0..3 makes total == 3
        controller.setBid("p1", 2)
        controller.setBid("p2", 2)
        assertNull(controller.match.value!!.forbiddenDealerBid())
        controller.setBid("p3", 0) // total bids = 4 != 3 -> allowed!
        assertEquals(0, controller.match.value!!.bidOf("p3"))
        assertTrue(controller.match.value!!.canProceedToTricks)
    }

    @Test
    fun `round commit enforces exact trick conservation and rejects out of range bids or tricks`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 4, bidRule = WizardBidRule.STANDARD)

        // Round 1: negative bids or bids > 1 rejected
        controller.setBid("p1", -1)
        controller.setBid("p1", 2)
        assertNull(controller.match.value!!.bidOf("p1"))

        controller.setBid("p1", 1); controller.setBid("p2", 0); controller.setBid("p3", 0)
        controller.setPhase(WizardRoundPhase.TRICKS)

        // Under-allocated tricks (sum = 0 != 1) cannot commit
        controller.setTricks("p1", 0); controller.setTricks("p2", 0); controller.setTricks("p3", 0)
        assertFalse(controller.match.value!!.canCommitRound)
        controller.nextRound()
        assertEquals(1, controller.match.value!!.round)

        // Over-allocated tricks (sum = 2 != 1) cannot commit
        controller.setTricks("p1", 1); controller.setTricks("p2", 1); controller.setTricks("p3", 0)
        assertFalse(controller.match.value!!.canCommitRound)

        // Exact sum = 1 commits and updates scores
        controller.setTricks("p2", 0)
        assertTrue(controller.match.value!!.canCommitRound)
        controller.nextRound()
        assertEquals(2, controller.match.value!!.round)
        assertEquals(30, controller.match.value!!.totalScore("p1"))
        assertEquals(20, controller.match.value!!.totalScore("p2"))
        assertEquals(20, controller.match.value!!.totalScore("p3"))
    }

    @Test
    fun `extended mode bomb clamps tricks and cloud shifts effective bid without altering base bid rules`() {
        val controller = WizardController()
        controller.startMatch(
            threePlayerGroup,
            totalRounds = 5,
            bidRule = WizardBidRule.FORBID_EVEN,
            mode = WizardGameMode.EXTENDED
        )

        // Advance cleanly to Round 3 (3 tricks)
        repeat(2) { rIdx ->
            controller.setBid("p1", 0); controller.setBid("p2", 0); controller.setBid("p3", 0)
            controller.setPhase(WizardRoundPhase.TRICKS)
            controller.setBombedTricks(rIdx + 1) // bomb all tricks to advance quickly
            controller.setTricks("p1", 0); controller.setTricks("p2", 0); controller.setTricks("p3", 0)
            controller.nextRound()
        }

        // Round 3: bids p1=2, p2=0, p3=0 (sum = 2 != 3)
        assertEquals(3, controller.match.value!!.round)
        controller.setBid("p1", 2); controller.setBid("p2", 0); controller.setBid("p3", 0)
        controller.setPhase(WizardRoundPhase.TRICKS)

        // Enter p1 = 3 tricks, then bomb 1 trick -> effectiveRoundTricks becomes 2, p1's tricks clamped to 2!
        controller.setTricks("p1", 3)
        assertEquals(3, controller.match.value!!.tricksOf("p1"))
        controller.setBombedTricks(1)
        assertEquals(2, controller.match.value!!.effectiveRoundTricks)
        assertEquals(2, controller.match.value!!.tricksOf("p1"))

        // Cloud adjusts p1's bid by -1 (from 2 to 1); p1 won 2 tricks => miss by 1 (-10)
        controller.adjustCloudBid("p1", -1)
        assertEquals(1, controller.match.value!!.effectiveBidOf("p1"))
        assertEquals(-10, controller.match.value!!.roundScore("p1"))

        // Cloud adjusts p1's bid back by +1 to 2 => exact hit (+40)
        controller.adjustCloudBid("p1", +1)
        assertEquals(2, controller.match.value!!.effectiveBidOf("p1"))
        assertEquals(40, controller.match.value!!.roundScore("p1"))

        // Cloud respects MAX_CLOUD_ADJUSTMENT (2) and 0..round bounds
        controller.setCloudAdjustment("p2", +2) // 0 + 2 = 2 (allowed in round 3)
        assertEquals(2, controller.match.value!!.effectiveBidOf("p2"))
        controller.setCloudAdjustment("p2", +3) // clamped to +2 -> unchanged
        assertEquals(2, controller.match.value!!.cloudAdjustmentOf("p2"))
        controller.setCloudAdjustment("p2", -1) // 0 - 1 = -1 < 0 -> rejected!
        assertEquals(2, controller.match.value!!.cloudAdjustmentOf("p2"))

        // Changing base bid resets cloudAdjustment to 0
        controller.setBid("p2", 1)
        assertEquals(0, controller.match.value!!.cloudAdjustmentOf("p2"))
        assertEquals(1, controller.match.value!!.effectiveBidOf("p2"))
    }

    @Test
    fun `standard mode ignores extended bomb cloud and extreme actions`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 5, mode = WizardGameMode.STANDARD)

        controller.setBid("p1", 1)
        controller.setBombedTricks(1)
        controller.setCloudAdjustment("p1", -1)
        controller.setExtremeSeals("p1", coloredSeals = 2, blackSeals = 1, whiteSeals = 1)
        controller.toggleBlackMagician("p1")

        val match = controller.match.value!!
        assertEquals(0, match.bombedTricks)
        assertEquals(0, match.cloudAdjustmentOf("p1"))
        assertEquals(0, match.entryOf("p1").totalExtremeSeals)
        assertFalse(match.entryOf("p1").isBlackMagician)
    }

    @Test
    fun `extreme mode calculates apprentice seal penalties and black magician formula across all black seal counts`() {
        // Apprentice formula: colored*2 + black*3 + white*4
        assertEquals(0, WizardPlayerEntry(coloredSeals = 0, blackSeals = 0, whiteSeals = 0).calculateExtremePenalty(0))
        assertEquals(2, WizardPlayerEntry(coloredSeals = 1).calculateExtremePenalty(0))
        assertEquals(3, WizardPlayerEntry(blackSeals = 1).calculateExtremePenalty(0))
        assertEquals(4, WizardPlayerEntry(whiteSeals = 1).calculateExtremePenalty(0))
        assertEquals(2 * 3 + 3 * 2 + 4 * 1, WizardPlayerEntry(coloredSeals = 3, blackSeals = 2, whiteSeals = 1).calculateExtremePenalty(5))

        // Black Magician formula: max(0, 4 - otherPlayersBlackSeals)
        val bm = WizardPlayerEntry(isBlackMagician = true)
        assertEquals(4, bm.calculateExtremePenalty(otherPlayersBlackSeals = 0))
        assertEquals(3, bm.calculateExtremePenalty(otherPlayersBlackSeals = 1))
        assertEquals(2, bm.calculateExtremePenalty(otherPlayersBlackSeals = 2))
        assertEquals(1, bm.calculateExtremePenalty(otherPlayersBlackSeals = 3))
        assertEquals(0, bm.calculateExtremePenalty(otherPlayersBlackSeals = 4))
        assertEquals(0, bm.calculateExtremePenalty(otherPlayersBlackSeals = 7))
    }

    @Test
    fun `extreme mode enforces black magician exclusivity and lowest cumulative penalty wins`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 2, mode = WizardGameMode.EXTREME)

        // Setting seals on Black Magician removes the Black Magician role
        controller.toggleBlackMagician("p1")
        assertTrue(controller.match.value!!.entryOf("p1").isBlackMagician)
        controller.setExtremeSeals("p1", coloredSeals = 1, blackSeals = 0, whiteSeals = 0)
        assertFalse(controller.match.value!!.entryOf("p1").isBlackMagician)
        assertEquals(2, controller.match.value!!.roundScore("p1"))

        // Round 1: p1 = 1 colored (2), p2 = Black Magician (other black = 1 -> 4 - 1 = 3), p3 = 1 black (3)
        controller.toggleBlackMagician("p2")
        controller.setExtremeSeals("p3", coloredSeals = 0, blackSeals = 1, whiteSeals = 0)
        assertEquals(2, controller.match.value!!.roundScore("p1"))
        assertEquals(3, controller.match.value!!.roundScore("p2"))
        assertEquals(3, controller.match.value!!.roundScore("p3"))
        controller.nextRound()

        // Round 2 (final): p1 = 1 white (4 -> total 6), p2 = 1 black (3 -> total 6), p3 = 2 colored (4 -> total 7)
        controller.setExtremeSeals("p1", coloredSeals = 0, blackSeals = 0, whiteSeals = 1)
        controller.setExtremeSeals("p2", coloredSeals = 0, blackSeals = 1, whiteSeals = 0)
        controller.setExtremeSeals("p3", coloredSeals = 2, blackSeals = 0, whiteSeals = 0)
        controller.nextRound()

        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertTrue(finished.lowestScoreWins)
        assertEquals(6, finished.totalScore("p1"))
        assertEquals(6, finished.totalScore("p2"))
        assertEquals(7, finished.totalScore("p3"))
        // Lowest score (6) wins -> p1 & p2 share victory, p3 is rank 3
        assertEquals(setOf("p1", "p2"), finished.winners().map { it.id }.toSet())
        assertEquals(1, finished.rankOf("p1"))
        assertEquals(1, finished.rankOf("p2"))
        assertEquals(3, finished.rankOf("p3"))
    }
}
