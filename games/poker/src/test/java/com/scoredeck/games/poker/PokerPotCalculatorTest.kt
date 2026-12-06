package com.scoredeck.games.poker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PokerPotCalculatorTest {

    @Test
    fun threeWayAllInWithFoldedDeadMoneyAndUncalledBet() {
        val inputs = listOf(
            PotContributionInput("alice", 100, folded = false),
            PotContributionInput("bob", 300, folded = false),
            PotContributionInput("carol", 500, folded = false),
            PotContributionInput("dave", 150, folded = true)
        )

        val slices = PokerPotCalculator.buildPotSlices(inputs)
        assertEquals(3, slices.size)

        // Main Pot: 4 * 100 = 400, eligible: alice, bob, carol
        assertEquals(400, slices[0].amount)
        assertEquals(listOf("alice", "bob", "carol"), slices[0].eligiblePlayerIds)
        assertFalse(slices[0].isUncalledReturn)

        // Side Pot 1: bob(200) + carol(200) + dave(50) = 450, eligible: bob, carol
        assertEquals(450, slices[1].amount)
        assertEquals(listOf("bob", "carol"), slices[1].eligiblePlayerIds)
        assertFalse(slices[1].isUncalledReturn)

        // Uncalled bet returned directly to carol: 200
        assertEquals(200, slices[2].amount)
        assertTrue(slices[2].isUncalledReturn)
        assertEquals("carol", slices[2].autoWinnerId)

        // Alice wins Main Pot, Bob wins Side Pot 1
        val breakdown = PokerPotCalculator.calculateBreakdown(
            inputs = inputs,
            winnersByPot = mapOf(
                0 to listOf("alice"),
                1 to listOf("bob")
            ),
            clockwiseFromDealerOrder = listOf("alice", "bob", "carol", "dave"),
            chipUnit = 5
        )

        assertTrue(breakdown.isComplete)
        assertEquals(1050, breakdown.totalPot)
        assertEquals(850, breakdown.contestedPot)
        assertEquals(400, breakdown.payoutsByPlayer["alice"])
        assertEquals(450, breakdown.payoutsByPlayer["bob"])
        assertEquals(200, breakdown.payoutsByPlayer["carol"])
        assertNull(breakdown.payoutsByPlayer["dave"])

        // Chip conservation: sum of all net deltas must equal 0
        assertEquals(300, breakdown.netByPlayer["alice"])
        assertEquals(150, breakdown.netByPlayer["bob"])
        assertEquals(-300, breakdown.netByPlayer["carol"])
        assertEquals(-150, breakdown.netByPlayer["dave"])
        assertEquals(0, breakdown.netByPlayer.values.sum())
    }

    @Test
    fun splitMainPotAndSeparateSidePotWinner() {
        val inputs = listOf(
            PotContributionInput("alice", 100),
            PotContributionInput("bob", 300),
            PotContributionInput("carol", 300)
        )

        val breakdown = PokerPotCalculator.calculateBreakdown(
            inputs = inputs,
            winnersByPot = mapOf(
                0 to listOf("alice", "bob"), // split main pot 300 -> 150 each
                1 to listOf("bob")           // bob wins side pot 400
            ),
            clockwiseFromDealerOrder = listOf("alice", "bob", "carol"),
            chipUnit = 5
        )

        assertTrue(breakdown.isComplete)
        assertEquals(150, breakdown.payoutsByPlayer["alice"])
        assertEquals(550, breakdown.payoutsByPlayer["bob"])
        assertNull(breakdown.payoutsByPlayer["carol"])
        assertEquals(50, breakdown.netByPlayer["alice"])
        assertEquals(250, breakdown.netByPlayer["bob"])
        assertEquals(-300, breakdown.netByPlayer["carol"])
        assertEquals(0, breakdown.netByPlayer.values.sum())
    }

    @Test
    fun oddChipDistributionAwardsClockwiseLeftOfDealerUsingChipUnit() {
        // Pot = 105, chipUnit = 5 -> 21 chips split 2 ways = 50 each + 5 odd chip to first clockwise from dealer
        val (payouts, oddChips) = PokerPotCalculator.splitAmount(
            amount = 105,
            winnerIds = listOf("carol", "bob"),
            clockwiseFromDealerOrder = listOf("bob", "carol", "alice"),
            chipUnit = 5
        )

        assertEquals(55, payouts["bob"])
        assertEquals(50, payouts["carol"])
        assertEquals(mapOf("bob" to 5), oddChips)
    }

    @Test
    fun oddChipDistributionThreeWaySplitFallsBackToUnitOneWhenIndivisible() {
        // 100 is not divisible by 25? Wait: 100 IS divisible by 25 -> 4 units / 3 = 1 unit (25) each + 1 odd unit (25)
        val (payouts25, odd25) = PokerPotCalculator.splitAmount(
            amount = 100,
            winnerIds = listOf("a", "b", "c"),
            clockwiseFromDealerOrder = listOf("b", "c", "a"),
            chipUnit = 25
        )
        assertEquals(50, payouts25["b"])
        assertEquals(25, payouts25["c"])
        assertEquals(25, payouts25["a"])
        assertEquals(mapOf("b" to 25), odd25)

        // 101 is not divisible by 5 -> falls back to unit 1 -> 34, 34, 33
        val (payoutsFallback, oddFallback) = PokerPotCalculator.splitAmount(
            amount = 101,
            winnerIds = listOf("a", "b", "c"),
            clockwiseFromDealerOrder = listOf("b", "c", "a"),
            chipUnit = 5
        )
        assertEquals(34, payoutsFallback["b"])
        assertEquals(34, payoutsFallback["c"])
        assertEquals(33, payoutsFallback["a"])
        assertEquals(mapOf("b" to 1, "c" to 1), oddFallback)
        assertEquals(101, payoutsFallback.values.sum())
    }

    @Test
    fun foldedPlayerAboveShortAllInCreatesAutoWonSidePotPlusUncalledReturn() {
        val inputs = listOf(
            PotContributionInput("alice", 100, folded = false),
            PotContributionInput("bob", 500, folded = false),
            PotContributionInput("dave", 400, folded = true)
        )

        val slices = PokerPotCalculator.buildPotSlices(inputs)
        assertEquals(3, slices.size)
        assertEquals(300, slices[0].amount) // Main pot: 3 * 100, eligible: alice, bob
        assertEquals(600, slices[1].amount) // Side pot 1: bob(300) + dave(300), auto-won by bob
        assertEquals("bob", slices[1].autoWinnerId)
        assertFalse(slices[1].isUncalledReturn)
        assertEquals(100, slices[2].amount) // Uncalled bet returned to bob
        assertTrue(slices[2].isUncalledReturn)
        assertEquals("bob", slices[2].autoWinnerId)
    }

    @Test
    fun deadChipsAddedToMainPotAndQuickSplitConservesChips() {
        val slices = PokerPotCalculator.buildPotSlices(
            inputs = listOf(
                PotContributionInput("a", 50),
                PotContributionInput("b", 50)
            ),
            deadChips = 25
        )
        assertEquals(1, slices.size)
        assertEquals(125, slices[0].amount)

        val quick = PokerPotCalculator.calculateQuickSplit(
            totalPot = 375,
            winnerIds = listOf("a", "b"),
            clockwiseFromDealerOrder = listOf("b", "a"),
            chipUnit = 5
        )
        assertTrue(quick.isComplete)
        assertEquals(190, quick.payoutsByPlayer["b"])
        assertEquals(185, quick.payoutsByPlayer["a"])
        assertEquals(375, quick.payoutsByPlayer.values.sum())
    }

    @Test
    fun settlementEngineComputesMinimalBalancedTransfers() {
        val seats = listOf(
            PokerSeat("a", "Alice", 0xFF000000, chips = 1800, totalBuyIn = 1000), // +800
            PokerSeat("b", "Bob", 0xFF000000, chips = 1200, totalBuyIn = 1000),   // +200
            PokerSeat("c", "Carol", 0xFF000000, chips = 400, totalBuyIn = 1000),  // -600
            PokerSeat("d", "Dave", 0xFF000000, chips = 600, totalBuyIn = 1000)    // -400
        )

        val summary = PokerSettlementEngine.calculate(seats)
        assertTrue(summary.isBalanced)
        assertEquals(0, summary.discrepancy)
        assertEquals(4000, summary.totalChips)
        assertEquals(4000, summary.totalBuyIn)

        // Carol (-600) -> Alice (600); Dave (-400) -> Alice (200) + Bob (200)
        assertEquals(3, summary.transfers.size)
        assertEquals(1000, summary.transfers.sumOf { it.amount })

        val receivedByAlice = summary.transfers.filter { it.toPlayerId == "a" }.sumOf { it.amount }
        val receivedByBob = summary.transfers.filter { it.toPlayerId == "b" }.sumOf { it.amount }
        val paidByCarol = summary.transfers.filter { it.fromPlayerId == "c" }.sumOf { it.amount }
        val paidByDave = summary.transfers.filter { it.fromPlayerId == "d" }.sumOf { it.amount }

        assertEquals(800, receivedByAlice)
        assertEquals(200, receivedByBob)
        assertEquals(600, paidByCarol)
        assertEquals(400, paidByDave)
    }

    @Test
    fun settlementEngineDetectsChipDiscrepancy() {
        val seats = listOf(
            PokerSeat("a", "Alice", 0xFF000000, chips = 1550, totalBuyIn = 1000),
            PokerSeat("b", "Bob", 0xFF000000, chips = 500, totalBuyIn = 1000)
        )
        val summary = PokerSettlementEngine.calculate(seats)
        assertFalse(summary.isBalanced)
        assertEquals(50, summary.discrepancy)
    }
}
