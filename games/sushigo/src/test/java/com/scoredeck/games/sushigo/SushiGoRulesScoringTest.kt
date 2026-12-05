package com.scoredeck.games.sushigo

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies Sushi Go! counting logic against the official rules:
 * - Tempura pairs (+5), Sashimi triplets (+10), Dumpling ladder (0, 1, 3, 6, 10, 15 cap)
 * - Plain Nigiri (1/2/3) and Wasabi-tripled Nigiri (3/6/9)
 * - Maki Roll per-round scoring (6/3, integer floor splits on ties, 1st-place tie suppresses 2nd place, 0 icons excluded, 2p rules)
 * - End-of-game Pudding scoring (+6 most, -6 fewest for 3-5 players, NO penalty in 2-player games, all-tied = 0, floor splits)
 * - Overall tiebreaker by total Puddings and shared victory when Puddings are also tied
 */
class SushiGoRulesScoringTest {

    private fun group(vararg names: String) = PlayerGroup(
        id = "g_sg",
        name = "Sushi Table",
        accentColorHex = 0xFFE11D48,
        players = names.mapIndexed { index, name ->
            Player(id = "p${index + 1}", name = name, colorHex = 0xFF4F46E5 + index)
        }
    )

    @Test
    fun `tempura sashimi dumpling nigiri and wasabi combos score per official card rules`() {
        // Tempura: +5 per complete pair only
        assertEquals(listOf(0, 0, 5, 5, 10, 10, 15), (0..6).map { SushiGoRoundEntry(tempura = it).tempuraPoints })

        // Sashimi: +10 per complete triplet only
        assertEquals(
            listOf(0, 0, 0, 10, 10, 10, 20, 20, 20, 30),
            (0..9).map { SushiGoRoundEntry(sashimi = it).sashimiPoints }
        )

        // Dumpling: 0, 1, 3, 6, 10, 15, and capped at 15 for 6+
        assertEquals(
            listOf(0, 1, 3, 6, 10, 15, 15, 15),
            (0..7).map { SushiGoRoundEntry(dumplings = it).dumplingPoints }
        )
        assertEquals(0, SushiGoScoring.dumplingPoints(-2))

        // Plain Nigiri (1/2/3) and Wasabi-tripled Nigiri (3/6/9)
        assertEquals(1, SushiGoRoundEntry(eggNigiri = 1).nigiriPoints)
        assertEquals(2, SushiGoRoundEntry(salmonNigiri = 1).nigiriPoints)
        assertEquals(3, SushiGoRoundEntry(squidNigiri = 1).nigiriPoints)
        assertEquals(3, SushiGoRoundEntry(wasabiEgg = 1).nigiriPoints)
        assertEquals(6, SushiGoRoundEntry(wasabiSalmon = 1).nigiriPoints)
        assertEquals(9, SushiGoRoundEntry(wasabiSquid = 1).nigiriPoints)

        // Full mixed hand adds all individual card categories (puddings and maki excluded from individualPoints)
        val mixed = SushiGoRoundEntry(
            makiIcons = 5,
            tempura = 3,      // 5
            sashimi = 4,      // 10
            dumplings = 4,    // 10
            eggNigiri = 1,    // 1
            salmonNigiri = 2, // 4
            squidNigiri = 1,  // 3
            wasabiEgg = 1,    // 3
            wasabiSalmon = 1, // 6
            wasabiSquid = 1,  // 9
            puddings = 2      // 0 during round
        )
        assertEquals(5 + 10 + 10 + 1 + 4 + 3 + 3 + 6 + 9, mixed.individualPoints)
    }

    @Test
    fun `maki scoring handles two player ties four way ties five way ties and zero icon exclusion`() {
        // 2-player distinct non-zero: 1st = 6, 2nd = 3
        assertEquals(
            mapOf("p1" to 6, "p2" to 3),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 4, "p2" to 1))
        )

        // 2-player tied non-zero: both split 6 -> 3 each (no 2nd place)
        assertEquals(
            mapOf("p1" to 3, "p2" to 3),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 3, "p2" to 3))
        )

        // 2-player one has 0: player with 0 cannot receive 2nd place points
        assertEquals(
            mapOf("p1" to 6, "p2" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 2, "p2" to 0))
        )

        // 4-way tie for 1st: 6 / 4 = 1 each (rounded down), 5th player gets 0
        assertEquals(
            mapOf("p1" to 1, "p2" to 1, "p3" to 1, "p4" to 1, "p5" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 3, "p2" to 3, "p3" to 3, "p4" to 3, "p5" to 2))
        )

        // 5-way tie for 1st: 6 / 5 = 1 each
        assertEquals(
            mapOf("p1" to 1, "p2" to 1, "p3" to 1, "p4" to 1, "p5" to 1),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 2, "p2" to 2, "p3" to 2, "p4" to 2, "p5" to 2))
        )

        // 3-way tie for 2nd: 3 / 3 = 1 each
        assertEquals(
            mapOf("p1" to 6, "p2" to 1, "p3" to 1, "p4" to 1),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 5, "p2" to 2, "p3" to 2, "p4" to 2))
        )

        // 4-way tie for 2nd (5 players): 3 / 4 = 0 each (rounded down)
        assertEquals(
            mapOf("p1" to 6, "p2" to 0, "p3" to 0, "p4" to 0, "p5" to 0),
            SushiGoScoring.computeMakiBonuses(mapOf("p1" to 5, "p2" to 1, "p3" to 1, "p4" to 1, "p5" to 1))
        )
    }

    @Test
    fun `pudding scoring splits plus 6 and minus 6 rounded down and waives penalty in two player games`() {
        // 5 players: 1 most (+6), 4 tied fewest (including 0) -> -(6/4) = -1 each
        assertEquals(
            mapOf("p1" to 6, "p2" to -1, "p3" to -1, "p4" to -1, "p5" to -1),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 3, "p2" to 0, "p3" to 0, "p4" to 0, "p5" to 0))
        )

        // 5 players: 4 tied most -> 6/4 = +1 each, 1 fewest -> -6
        assertEquals(
            mapOf("p1" to 1, "p2" to 1, "p3" to 1, "p4" to 1, "p5" to -6),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 2, "p2" to 2, "p3" to 2, "p4" to 2, "p5" to 0))
        )

        // 5 players: 3 tied fewest -> -(6/3) = -2 each
        assertEquals(
            mapOf("p1" to 6, "p2" to 0, "p3" to -2, "p4" to -2, "p5" to -2),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 4, "p2" to 2, "p3" to 1, "p4" to 1, "p5" to 1))
        )

        // All zero puddings -> nobody scores or loses points
        assertEquals(
            mapOf("p1" to 0, "p2" to 0, "p3" to 0),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 0, "p2" to 0, "p3" to 0))
        )

        // 2-player game: fewest pudding player (even with 0) does NOT lose points
        assertEquals(
            mapOf("p1" to 6, "p2" to 0),
            SushiGoScoring.computePuddingBonuses(mapOf("p1" to 2, "p2" to 0), playerCount = 2)
        )
    }

    @Test
    fun `two player full match applies no pudding penalty and breaks final tie by puddings`() {
        val controller = SushiGoController()
        controller.startMatch(group("Alice", "Bob"))

        // Round 1: Alice gets 1 pudding + 6 Maki; Bob gets 3 Maki + 9 Wasabi Squid (total 12)
        controller.setCardCount("p1", SushiGoCardType.PUDDING, 1)
        controller.setCardCount("p1", SushiGoCardType.MAKI, 4) // +6
        controller.setCardCount("p2", SushiGoCardType.MAKI, 2) // +3
        controller.setCardCount("p2", SushiGoCardType.WASABI_SQUID, 1) // +9
        assertEquals(6, controller.match.value!!.totalScore("p1"))
        assertEquals(12, controller.match.value!!.totalScore("p2"))
        controller.nextRound()

        // Round 2: empty for both -> scores stay 6 and 12 (no pudding yet)
        assertEquals(0, controller.match.value!!.appliedPuddingBonus("p1"))
        assertEquals(0, controller.match.value!!.appliedPuddingBonus("p2"))
        controller.nextRound()

        // Round 3: Alice has 1 pudding vs Bob's 0 -> Alice gets +6 (total 12), Bob gets 0 penalty (total 12)!
        assertEquals(6, controller.match.value!!.appliedPuddingBonus("p1"))
        assertEquals(0, controller.match.value!!.appliedPuddingBonus("p2"))
        controller.nextRound()

        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertEquals(12, finished.totalScore("p1"))
        assertEquals(12, finished.totalScore("p2"))
        // Tied at 12-12, Alice has 1 pudding vs Bob's 0 -> Alice wins via official Pudding tiebreaker!
        assertTrue(finished.wonByPuddingTiebreaker())
        assertEquals(listOf("p1"), finished.winners().map { it.id })
        assertEquals(1, finished.rankOf("p1"))
        assertEquals(2, finished.rankOf("p2"))
    }

    @Test
    fun `three player game allows negative final score from pudding penalty and shares win on double tie`() {
        val controller = SushiGoController()
        controller.startMatch(group("Alice", "Bob", "Cara"))

        // Round 1: Alice and Bob each score 10 (Sashimi) and 2 puddings; Cara scores 0 and 0 puddings
        controller.setCardCount("p1", SushiGoCardType.SASHIMI, 3)
        controller.setCardCount("p1", SushiGoCardType.PUDDING, 2)
        controller.setCardCount("p2", SushiGoCardType.SASHIMI, 3)
        controller.setCardCount("p2", SushiGoCardType.PUDDING, 2)
        controller.nextRound()

        // Round 2: Cara scores 2 (Salmon Nigiri)
        controller.setCardCount("p3", SushiGoCardType.SALMON_NIGIRI, 1)
        controller.nextRound()

        // Round 3: finalize with no more cards
        // Puddings: p1=2 (+3), p2=2 (+3), p3=0 (-6)
        controller.nextRound()

        val finished = controller.match.value!!
        assertEquals(13, finished.totalScore("p1")) // 10 + 3
        assertEquals(13, finished.totalScore("p2")) // 10 + 3
        assertEquals(-4, finished.totalScore("p3")) // 2 - 6 = -4 (negative allowed!)

        // p1 and p2 tied on both score (13) and puddings (2) -> shared victory, NOT wonByPuddingTiebreaker
        assertFalse(finished.wonByPuddingTiebreaker())
        assertEquals(setOf("p1", "p2"), finished.winners().map { it.id }.toSet())
        assertEquals(1, finished.rankOf("p1"))
        assertEquals(1, finished.rankOf("p2"))
        assertEquals(3, finished.rankOf("p3"))
    }
}
