package com.scoredeck.games.flipseven

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies Flip 7 counting logic against the official rules for:
 * - Flip 7 Classic (0..12 number cards, x2, +2..+10, +15 Flip 7 bonus, Bust = 0, 200-pt target)
 * - Flip 7: With a Vengeance (0..13, Lucky 13, Zero penalty, Unlucky 7, ÷2 rounded down, -2..-10)
 * - Combined Deck (positive + negative modifiers, x2 and ÷2 cancellation)
 * - Brutal Mode (sub-zero scores, negative modifiers on busts/zeroes, -15 Flip 7 attack redirection)
 */
class Flip7RulesScoringTest {

    private val threePlayerGroup = PlayerGroup(
        id = "g3",
        name = "Table",
        accentColorHex = 0xFF4F46E5,
        players = listOf(
            Player(id = "p1", name = "Alice", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Bob", colorHex = 0xFF059669),
            Player(id = "p3", name = "Cara", colorHex = 0xFFD97706)
        )
    )

    @Test
    fun `classic scoring follows exact order number sum then x2 then flat modifiers then flip 7 bonus`() {
        // Max possible Classic hand: 6+7+8+9+10+11+12 = 63, x2 = 126, +2+4+6+8+10 = +30 => 156, +15 Flip 7 = 171
        val maxClassicHand = Flip7PlayerHand(
            numberCards = listOf(6, 7, 8, 9, 10, 11, 12),
            modifiers = Flip7ModifierCard.positiveCards
        )
        assertTrue(maxClassicHand.hasFlip7Bonus(Flip7DeckMode.CLASSIC))
        assertEquals(171, maxClassicHand.calculateRoundScore(Flip7DeckMode.CLASSIC))

        // Only modifiers (e.g., player drew no number cards before ending): x2 on 0 is 0, flat modifiers still score
        val modifiersOnly = Flip7PlayerHand(
            modifiers = listOf(Flip7ModifierCard.DOUBLE, Flip7ModifierCard.PLUS_2, Flip7ModifierCard.PLUS_8)
        )
        assertEquals(10, modifiersOnly.calculateRoundScore(Flip7DeckMode.CLASSIC))

        // Classic Zero card is worth 0 points, does NOT wipe other cards, and counts toward the 7-card Flip 7 bonus
        val classicWithZero = Flip7PlayerHand(numberCards = listOf(0, 5, 11))
        assertFalse(classicWithZero.hasZeroPenalty(Flip7DeckMode.CLASSIC))
        assertEquals(16, classicWithZero.calculateRoundScore(Flip7DeckMode.CLASSIC))

        val classicFlip7WithZero = Flip7PlayerHand(numberCards = listOf(0, 1, 2, 3, 4, 5, 6))
        assertTrue(classicFlip7WithZero.hasFlip7Bonus(Flip7DeckMode.CLASSIC))
        assertEquals(21 + 15, classicFlip7WithZero.calculateRoundScore(Flip7DeckMode.CLASSIC))
    }

    @Test
    fun `classic bust zeroes all number cards modifiers and flip 7 bonus`() {
        val bustedFullHand = Flip7PlayerHand(
            numberCards = listOf(6, 7, 8, 9, 10, 11, 12),
            modifiers = listOf(Flip7ModifierCard.DOUBLE, Flip7ModifierCard.PLUS_10),
            busted = true
        )
        assertFalse(bustedFullHand.hasFlip7Bonus(Flip7DeckMode.CLASSIC))
        assertEquals(0, bustedFullHand.calculateRoundScore(Flip7DeckMode.CLASSIC))
    }

    @Test
    fun `vengeance divide by 2 rounds down before subtracting flat negative modifiers and floors at zero`() {
        // Odd number sum: 7 + 8 = 15 -> ÷2 rounds down to 7 -> -4 = 3
        val oddHalved = Flip7PlayerHand(
            numberCards = listOf(7, 8),
            modifiers = listOf(Flip7ModifierCard.HALF, Flip7ModifierCard.MINUS_4)
        )
        assertEquals(3, oddHalved.calculateRoundScore(Flip7DeckMode.VENGEANCE, brutalMode = false))

        // Single odd card 1 -> ÷2 rounds down to 0
        val singleOne = Flip7PlayerHand(
            numberCards = listOf(1),
            modifiers = listOf(Flip7ModifierCard.HALF)
        )
        assertEquals(0, singleOne.calculateRoundScore(Flip7DeckMode.VENGEANCE, brutalMode = false))

        // Standard Vengeance cannot drop below 0 even with heavy negative modifiers
        val heavyPenalty = Flip7PlayerHand(
            numberCards = listOf(3, 4),
            modifiers = Flip7ModifierCard.negativeCards
        )
        assertEquals(0, heavyPenalty.calculateRoundScore(Flip7DeckMode.VENGEANCE, brutalMode = false))

        // Flip 7 bonus (+15) is added AFTER flooring the pre-bonus score at 0 in standard Vengeance
        // 1+2+3+4+5+6+7 = 28 -> ÷2 = 14 -> -30 = -16 -> floor 0 -> +15 = 15
        val flip7AfterHeavyPenalty = Flip7PlayerHand(
            numberCards = listOf(1, 2, 3, 4, 5, 6, 7),
            modifiers = Flip7ModifierCard.negativeCards
        )
        assertEquals(15, flip7AfterHeavyPenalty.calculateRoundScore(Flip7DeckMode.VENGEANCE, brutalMode = false))
    }

    @Test
    fun `vengeance lucky 13 counts as a second 13 toward both sum and seven card cap`() {
        val controller = Flip7Controller()
        controller.startMatch(threePlayerGroup, deckMode = Flip7DeckMode.VENGEANCE, brutalMode = false)

        // 8 + 9 + 10 + 11 + 12 + 13 + Lucky 13 = 76 points across 7 cards -> +15 Flip 7 = 91
        listOf(8, 9, 10, 11, 12, 13).forEach { controller.toggleNumberCard("p1", it) }
        assertFalse(controller.match.value!!.handOf("p1").hasFlip7Bonus(Flip7DeckMode.VENGEANCE))
        assertEquals(63, controller.match.value!!.roundScore("p1"))

        controller.toggleLucky13("p1")
        assertTrue(controller.match.value!!.handOf("p1").hasFlip7Bonus(Flip7DeckMode.VENGEANCE))
        assertEquals(7, controller.match.value!!.handOf("p1").numberCardCount(Flip7DeckMode.VENGEANCE))
        assertEquals(91, controller.match.value!!.roundScore("p1"))

        // Cannot add another number card once 6 regular cards + Lucky 13 = 7 cards
        controller.toggleNumberCard("p1", 1)
        assertEquals(7, controller.match.value!!.handOf("p1").numberCardCount(Flip7DeckMode.VENGEANCE))
        assertEquals(91, controller.match.value!!.roundScore("p1"))

        // Conversely, with 7 regular cards already held, Lucky 13 cannot be added as an 8th card
        (1..7).forEach { controller.toggleNumberCard("p2", it) }
        controller.toggleLucky13("p2")
        assertFalse(controller.match.value!!.handOf("p2").hasLucky13)
        assertEquals(43, controller.match.value!!.roundScore("p2"))
    }

    @Test
    fun `vengeance zero penalty wipes score unless player completes flip 7`() {
        // Zero with 6 cards and modifiers -> entire hand wiped to 0 in standard mode
        val sixCardsWithZero = Flip7PlayerHand(
            numberCards = listOf(0, 8, 9, 10, 11, 12),
            modifiers = listOf(Flip7ModifierCard.MINUS_2)
        )
        assertTrue(sixCardsWithZero.hasZeroPenalty(Flip7DeckMode.VENGEANCE))
        assertEquals(0, sixCardsWithZero.calculateRoundScore(Flip7DeckMode.VENGEANCE, brutalMode = false))

        // Adding a 7th card (Lucky 13) completes Flip 7 and lifts the Zero penalty
        // 0+8+9+10+11+12+13 = 63, -2 = 61, +15 = 76
        val sevenCardsWithZero = sixCardsWithZero.copy(hasLucky13 = true)
        assertFalse(sevenCardsWithZero.hasZeroPenalty(Flip7DeckMode.VENGEANCE))
        assertTrue(sevenCardsWithZero.hasFlip7Bonus(Flip7DeckMode.VENGEANCE))
        assertEquals(76, sevenCardsWithZero.calculateRoundScore(Flip7DeckMode.VENGEANCE, brutalMode = false))
    }

    @Test
    fun `combined mode cancels x2 and divide by 2 cleanly and combines positive and negative flat modifiers`() {
        // Odd number sum (13) with both x2 and ÷2 cancels out to exact 13 (no rounding loss)
        val combinedHand = Flip7PlayerHand(
            numberCards = listOf(13),
            modifiers = listOf(
                Flip7ModifierCard.DOUBLE,
                Flip7ModifierCard.HALF,
                Flip7ModifierCard.PLUS_10,
                Flip7ModifierCard.MINUS_6
            )
        )
        assertEquals(17, combinedHand.calculateRoundScore(Flip7DeckMode.COMBINED, brutalMode = false))

        // Combined Zero penalty in standard mode wipes positive modifiers too
        val combinedZeroStandard = Flip7PlayerHand(
            numberCards = listOf(0, 10),
            modifiers = listOf(Flip7ModifierCard.DOUBLE, Flip7ModifierCard.PLUS_10)
        )
        assertEquals(0, combinedZeroStandard.calculateRoundScore(Flip7DeckMode.COMBINED, brutalMode = false))

        // Combined Zero penalty in Brutal mode wipes positive points but still applies negative flat modifiers
        val combinedZeroBrutal = Flip7PlayerHand(
            numberCards = listOf(0, 10),
            modifiers = listOf(Flip7ModifierCard.PLUS_10, Flip7ModifierCard.MINUS_4, Flip7ModifierCard.MINUS_6)
        )
        assertEquals(-10, combinedZeroBrutal.calculateRoundScore(Flip7DeckMode.COMBINED, brutalMode = true))
    }

    @Test
    fun `brutal mode allows sub zero totals negative bust penalties and stacked flip 7 attacks`() {
        val controller = Flip7Controller()
        controller.startMatch(
            group = threePlayerGroup,
            targetScore = 200,
            deckMode = Flip7DeckMode.VENGEANCE,
            brutalMode = true
        )

        // p3 busts and is hit with all negative flat modifiers (-2-4-6-8-10 = -30)
        controller.toggleNumberCard("p3", 12)
        controller.toggleBust("p3")
        listOf(
            Flip7ModifierCard.MINUS_2,
            Flip7ModifierCard.MINUS_4,
            Flip7ModifierCard.MINUS_6,
            Flip7ModifierCard.MINUS_8,
            Flip7ModifierCard.MINUS_10
        ).forEach { controller.toggleModifierCard("p3", it) }
        assertTrue(controller.match.value!!.handOf("p3").busted)
        assertEquals(-30, controller.match.value!!.roundScore("p3"))

        // Both p1 and p2 complete Flip 7 and redirect their +15 bonus as -15 attacks on p3
        (1..7).forEach {
            controller.toggleNumberCard("p1", it)
            controller.toggleNumberCard("p2", it)
        }
        controller.setFlip7AttackTarget("p1", "p3")
        controller.setFlip7AttackTarget("p2", "p3")

        // p1 and p2 each score 28 (no +15), p3 takes -30 - 15 - 15 = -60
        assertEquals(28, controller.match.value!!.roundScore("p1"))
        assertEquals(28, controller.match.value!!.roundScore("p2"))
        assertEquals(-60, controller.match.value!!.roundScore("p3"))

        // Commit round 1 and verify multi-round cumulative negative total
        controller.nextRound()
        controller.toggleNumberCard("p3", 5)
        controller.toggleModifierCard("p3", Flip7ModifierCard.MINUS_10) // 5 - 10 = -5
        assertEquals(-65, controller.match.value!!.totalScore("p3"))

        // Brutal mode cannot be enabled in Classic mode
        val classic = Flip7Controller()
        classic.startMatch(threePlayerGroup, deckMode = Flip7DeckMode.CLASSIC, brutalMode = true)
        assertFalse(classic.match.value!!.isBrutalActive)
    }

    @Test
    fun `target score winner chooses highest scorer when multiple players cross 200 in the same round`() {
        val controller = Flip7Controller()
        controller.startMatch(threePlayerGroup, targetScore = 50, deckMode = Flip7DeckMode.CLASSIC)

        // Round 1: p1 = 30, p2 = 25, p3 = 10 -> no winner yet
        controller.toggleNumberCard("p1", 10); controller.toggleNumberCard("p1", 11); controller.toggleNumberCard("p1", 9)
        controller.toggleNumberCard("p2", 12); controller.toggleNumberCard("p2", 8); controller.toggleNumberCard("p2", 5)
        controller.toggleNumberCard("p3", 10)
        assertNull(controller.match.value!!.winner())
        controller.nextRound()

        // Round 2: p1 adds 22 (total 52 >= 50), p2 adds 30 (total 55 >= 50) -> p2 wins with highest total
        controller.toggleNumberCard("p1", 10); controller.toggleNumberCard("p1", 12)
        controller.toggleNumberCard("p2", 10); controller.toggleNumberCard("p2", 11); controller.toggleNumberCard("p2", 9)
        assertEquals(52, controller.match.value!!.totalScore("p1"))
        assertEquals(55, controller.match.value!!.totalScore("p2"))
        assertEquals("p2", controller.match.value!!.winner()?.id)
        assertEquals(1, controller.match.value!!.rankOf("p2"))
        assertEquals(2, controller.match.value!!.rankOf("p1"))
        assertEquals(3, controller.match.value!!.rankOf("p3"))

        // Tied top scorers above target both appear as winners in completed match record
        controller.toggleNumberCard("p1", 3) // p1 total = 55, tied with p2 = 55
        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 1000L)!!
        assertEquals(setOf("p1", "p2"), record.winnerIds.toSet())
    }
}
