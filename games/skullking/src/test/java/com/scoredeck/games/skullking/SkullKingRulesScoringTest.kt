package com.scoredeck.games.skullking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkullKingRulesScoringTest {

    @Test
    fun classicScoring_exactNonZeroBid_awards20PerTrickPlusBonus() {
        val entry = SkullKingPlayerEntry(
            bid = 3,
            tricks = 3,
            colorFourteens = 1, // +10
            blackFourteens = 1, // +20
            pirateCaptures = 2  // +60
        )
        assertTrue(entry.isExactHit)
        assertEquals(90, entry.totalBonus)
        assertEquals(90, entry.awardedBonus(SkullKingScoringMode.CLASSIC))
        // 3 * 20 + 90 = 150
        assertEquals(150, entry.calculateScore(cardsDealt = 5, scoringMode = SkullKingScoringMode.CLASSIC))
    }

    @Test
    fun classicScoring_missedNonZeroBid_penalizes10PerOffTrickAndDropsBonus() {
        val over = SkullKingPlayerEntry(
            bid = 2,
            tricks = 4,
            skullKingCaptures = 1 // +40 must NOT count on miss
        )
        assertFalse(over.isExactHit)
        assertEquals(0, over.awardedBonus(SkullKingScoringMode.CLASSIC))
        assertEquals(-20, over.calculateScore(cardsDealt = 6, scoringMode = SkullKingScoringMode.CLASSIC))

        val under = SkullKingPlayerEntry(bid = 4, tricks = 1, lootAlliances = 1)
        assertEquals(-30, under.calculateScore(cardsDealt = 6, scoringMode = SkullKingScoringMode.CLASSIC))
    }

    @Test
    fun classicScoring_zeroBid_awardsOrPenalizes10TimesCardsDealt() {
        val zeroHit = SkullKingPlayerEntry(
            bid = 0,
            tricks = 0,
            lootAlliances = 1 // +20 allowed on exact zero bid
        )
        // Round 7: +(10 * 7) + 20 = +90
        assertEquals(90, zeroHit.calculateScore(cardsDealt = 7, scoringMode = SkullKingScoringMode.CLASSIC))

        val zeroMiss = SkullKingPlayerEntry(
            bid = 0,
            tricks = 2,
            blackFourteens = 1 // ignored on miss
        )
        // Round 7: -(10 * 7) = -70 regardless of winning 1 or 2 tricks
        assertEquals(-70, zeroMiss.calculateScore(cardsDealt = 7, scoringMode = SkullKingScoringMode.CLASSIC))
    }

    @Test
    fun classicScoring_rascalWager_addsOnHitSubtractsOnMiss() {
        val hit = SkullKingPlayerEntry(bid = 2, tricks = 2, wager = 20)
        // 40 + 20 = 60
        assertEquals(60, hit.calculateScore(cardsDealt = 4, scoringMode = SkullKingScoringMode.CLASSIC))

        val miss = SkullKingPlayerEntry(bid = 2, tricks = 1, wager = 20)
        // -10 - 20 = -30
        assertEquals(-30, miss.calculateScore(cardsDealt = 4, scoringMode = SkullKingScoringMode.CLASSIC))

        val zeroMiss = SkullKingPlayerEntry(bid = 0, tricks = 1, wager = 10)
        // -40 - 10 = -50
        assertEquals(-50, zeroMiss.calculateScore(cardsDealt = 4, scoringMode = SkullKingScoringMode.CLASSIC))
    }

    @Test
    fun rascalScoring_grapeshot_directGlancingAndCompleteMiss() {
        val directHit = SkullKingPlayerEntry(
            bid = 0,
            tricks = 0,
            rascalBet = SkullKingRascalBet.GRAPESHOT,
            mermaidCaptures = 1, // +20
            wager = 10
        )
        // Round 6: 10*6 + 20 + 10 = 90
        assertEquals(90, directHit.calculateScore(cardsDealt = 6, scoringMode = SkullKingScoringMode.RASCAL))

        val glancing = SkullKingPlayerEntry(
            bid = 3,
            tricks = 2,
            rascalBet = SkullKingRascalBet.GRAPESHOT,
            skullKingCaptures = 1, // +40 -> halved to +20
            wager = 20             // halved to +10
        )
        assertTrue(glancing.isGlancingBlow(SkullKingScoringMode.RASCAL))
        assertEquals(20, glancing.awardedBonus(SkullKingScoringMode.RASCAL))
        assertEquals(10, glancing.awardedWager(SkullKingScoringMode.RASCAL))
        // Round 6: 5*6 + 20 + 10 = 60
        assertEquals(60, glancing.calculateScore(cardsDealt = 6, scoringMode = SkullKingScoringMode.RASCAL))

        val completeMiss = SkullKingPlayerEntry(
            bid = 1,
            tricks = 3,
            rascalBet = SkullKingRascalBet.GRAPESHOT,
            blackFourteens = 1, // 0
            wager = 10          // -10
        )
        assertFalse(completeMiss.isGlancingBlow(SkullKingScoringMode.RASCAL))
        assertEquals(-10, completeMiss.calculateScore(cardsDealt = 6, scoringMode = SkullKingScoringMode.RASCAL))
    }

    @Test
    fun rascalScoring_cannonball_15xOnDirectZeroOnAnyMiss() {
        val directHit = SkullKingPlayerEntry(
            bid = 4,
            tricks = 4,
            rascalBet = SkullKingRascalBet.CANNONBALL,
            colorFourteens = 2 // +20
        )
        // Round 8: 15*8 + 20 = 140
        assertEquals(140, directHit.calculateScore(cardsDealt = 8, scoringMode = SkullKingScoringMode.RASCAL))

        val offByOne = SkullKingPlayerEntry(
            bid = 4,
            tricks = 3,
            rascalBet = SkullKingRascalBet.CANNONBALL,
            colorFourteens = 2
        )
        assertFalse(offByOne.isGlancingBlow(SkullKingScoringMode.RASCAL))
        assertEquals(0, offByOne.awardedBonus(SkullKingScoringMode.RASCAL))
        assertEquals(0, offByOne.calculateScore(cardsDealt = 8, scoringMode = SkullKingScoringMode.RASCAL))
    }

    @Test
    fun incompleteEntry_returnsNullScore() {
        assertNull(SkullKingPlayerEntry(bid = 2, tricks = null).calculateScore(5, SkullKingScoringMode.CLASSIC))
        assertNull(SkullKingPlayerEntry(bid = null, tricks = 2).calculateScore(5, SkullKingScoringMode.RASCAL))
    }

    @Test
    fun allOfficialBonusValuesSumCorrectly() {
        val entry = SkullKingPlayerEntry(
            bid = 5,
            tricks = 5,
            colorFourteens = 3,    // 3 * 10 = 30
            blackFourteens = 1,    // 1 * 20 = 20
            mermaidCaptures = 2,   // 2 * 20 = 40
            pirateCaptures = 2,    // 2 * 30 = 60
            skullKingCaptures = 1, // 1 * 40 = 40
            lootAlliances = 1,     // 1 * 20 = 20
            customBonus = 10       // +10 (e.g. classic +50 Mermaid->SK upgrade)
        )
        assertEquals(210, entry.itemizedBonus)
        assertEquals(220, entry.totalBonus)
        // 5 * 20 + 220 = 320
        assertEquals(320, entry.calculateScore(cardsDealt = 10, scoringMode = SkullKingScoringMode.CLASSIC))
    }

    @Test
    fun schedulesProduceExpectedCardCounts() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), SkullKingController.cardsForSchedule(SkullKingRoundSchedule.STANDARD))
        assertEquals(listOf(1, 2, 3, 4, 5), SkullKingController.cardsForSchedule(SkullKingRoundSchedule.STANDARD, 5))
        assertEquals(listOf(2, 4, 6, 8, 10), SkullKingController.cardsForSchedule(SkullKingRoundSchedule.EVEN_KEEL))
        assertEquals(listOf(6, 7, 8, 9, 10), SkullKingController.cardsForSchedule(SkullKingRoundSchedule.HIGH_SEAS))
        assertEquals(listOf(10, 10, 10, 10, 10), SkullKingController.cardsForSchedule(SkullKingRoundSchedule.BARRAGE))
    }
}
