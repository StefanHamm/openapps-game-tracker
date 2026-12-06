package com.scoredeck.games.poker

import kotlinx.serialization.Serializable

/**
 * Per-player contribution input for the poker side-pot & split-pot calculator.
 */
@Serializable
data class PotContributionInput(
    val playerId: String,
    val contribution: Int,
    val folded: Boolean = false
)

/**
 * One resolved pot tier (Main Pot, Side Pot N, or Uncalled Bet Return).
 */
@Serializable
data class PotSlice(
    val index: Int,
    val amount: Int,
    val eligiblePlayerIds: List<String>,
    val isUncalledReturn: Boolean = false,
    val autoWinnerId: String? = null
) {
    /** True when the pot requires selecting one or more winners at showdown. */
    val requiresWinnerSelection: Boolean
        get() = !isUncalledReturn && autoWinnerId == null && eligiblePlayerIds.size > 1
}

/**
 * Full payout breakdown for a resolved hand (either side-pot calculation or quick split).
 */
@Serializable
data class PotPayoutBreakdown(
    val slices: List<PotSlice>,
    val totalPot: Int,
    val contestedPot: Int,
    val winnersByPot: Map<Int, List<String>>,
    val payoutsByPlayer: Map<String, Int>,
    val contributionsByPlayer: Map<String, Int>,
    val netByPlayer: Map<String, Int>,
    val oddChipsByPlayer: Map<String, Int>,
    val isComplete: Boolean
)

/**
 * A single end-of-session cash-out transfer ("fromPlayerId pays toPlayerId amount").
 */
@Serializable
data class PokerSettlementTransfer(
    val fromPlayerId: String,
    val toPlayerId: String,
    val amount: Int
)

/**
 * Full end-of-session settlement calculation comparing counted chips against total buy-ins.
 */
@Serializable
data class PokerSettlementSummary(
    val totalChips: Int,
    val totalBuyIn: Int,
    val discrepancy: Int,
    val netByPlayer: Map<String, Int>,
    val transfers: List<PokerSettlementTransfer>
) {
    val isBalanced: Boolean
        get() = discrepancy == 0
}

/**
 * Pure, chip-conserving poker pot engine supporting:
 * - Main pot + arbitrary side pots for multi-way all-ins
 * - Folded dead money and optional unclaimed dead chips / antes
 * - Uncalled excess bet returns separated cleanly from contested pots
 * - Split / chopped pots on any pot tier
 * - Official odd-chip distribution clockwise from the Dealer button using the smallest chip unit
 */
object PokerPotCalculator {

    /**
     * Builds the Main Pot, Side Pots, and any Uncalled Bet return from player contributions.
     */
    fun buildPotSlices(
        inputs: List<PotContributionInput>,
        deadChips: Int = 0
    ): List<PotSlice> {
        val safeDead = deadChips.coerceAtLeast(0)
        val sanitized = inputs
            .map { it.copy(contribution = it.contribution.coerceAtLeast(0)) }
            .filter { it.contribution > 0 }

        val totalCommitted = sanitized.sumOf { it.contribution } + safeDead
        if (totalCommitted <= 0) return emptyList()

        val activePlayers = sanitized.filter { !it.folded }
        if (activePlayers.isEmpty()) {
            return listOf(
                PotSlice(
                    index = 0,
                    amount = totalCommitted,
                    eligiblePlayerIds = emptyList(),
                    isUncalledReturn = false,
                    autoWinnerId = null
                )
            )
        }

        // Check if a unique active player put in strictly more than every other player (active or folded).
        val maxActiveContribution = activePlayers.maxOf { it.contribution }
        val topActivePlayers = activePlayers.filter { it.contribution == maxActiveContribution }
        var uncalledPlayerId: String? = null
        var uncalledAmount = 0

        val effectiveContributions = sanitized.associate { it.playerId to it.contribution }.toMutableMap()
        if (topActivePlayers.size == 1) {
            val topPlayer = topActivePlayers.first()
            val maxOtherContribution = sanitized
                .filter { it.playerId != topPlayer.playerId }
                .maxOfOrNull { it.contribution } ?: 0
            if (topPlayer.contribution > maxOtherContribution) {
                uncalledPlayerId = topPlayer.playerId
                uncalledAmount = topPlayer.contribution - maxOtherContribution
                effectiveContributions[topPlayer.playerId] = maxOtherContribution
            }
        }

        val activeEffectiveLevels = activePlayers
            .mapNotNull { effectiveContributions[it.playerId]?.takeIf { amt -> amt > 0 } }
            .distinct()
            .sorted()

        val rawSlices = mutableListOf<Pair<Int, List<String>>>()
        var previousLevel = 0
        activeEffectiveLevels.forEachIndexed { levelIdx, level ->
            val sliceContributions = sanitized.sumOf { input ->
                val eff = effectiveContributions[input.playerId] ?: 0
                (minOf(eff, level) - previousLevel).coerceAtLeast(0)
            }
            val sliceAmount = sliceContributions + if (levelIdx == 0) safeDead else 0
            val eligible = activePlayers
                .filter { (effectiveContributions[it.playerId] ?: 0) >= level }
                .map { it.playerId }

            if (sliceAmount > 0) {
                rawSlices += sliceAmount to eligible
            }
            previousLevel = level
        }

        // Edge case: only dead chips + active players who had 100% uncalled bet (e.g. everyone else put 0)
        if (rawSlices.isEmpty() && safeDead > 0) {
            val allActive = activePlayers.map { it.playerId }
            rawSlices += safeDead to allActive
        }

        // Edge case: folded player contributed more than the highest effective active player
        val maxEffectiveActive = activeEffectiveLevels.lastOrNull() ?: 0
        val extraFoldedChips = sanitized
            .filter { it.folded }
            .sumOf { ((effectiveContributions[it.playerId] ?: 0) - maxEffectiveActive).coerceAtLeast(0) }
        if (extraFoldedChips > 0 && rawSlices.isNotEmpty()) {
            val last = rawSlices.removeAt(rawSlices.lastIndex)
            rawSlices += (last.first + extraFoldedChips) to last.second
        }

        // Merge consecutive slices with identical eligible sets
        val merged = mutableListOf<Pair<Int, List<String>>>()
        for ((amount, eligible) in rawSlices) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.second.toSet() == eligible.toSet()) {
                merged[merged.lastIndex] = (prev.first + amount) to prev.second
            } else {
                merged += amount to eligible
            }
        }

        val result = mutableListOf<PotSlice>()
        merged.forEachIndexed { idx, (amount, eligible) ->
            result += PotSlice(
                index = idx,
                amount = amount,
                eligiblePlayerIds = eligible,
                isUncalledReturn = false,
                autoWinnerId = eligible.singleOrNull()
            )
        }

        if (uncalledPlayerId != null && uncalledAmount > 0) {
            result += PotSlice(
                index = result.size,
                amount = uncalledAmount,
                eligiblePlayerIds = listOf(uncalledPlayerId),
                isUncalledReturn = true,
                autoWinnerId = uncalledPlayerId
            )
        }

        return result
    }

    /**
     * Resolves exact payouts and net deltas across all pot slices given chosen winners per pot.
     *
     * @param clockwiseFromDealerOrder Player IDs ordered starting from the first seat left of the
     * Dealer button, used to award indivisible odd chips according to standard poker rules.
     */
    fun calculateBreakdown(
        inputs: List<PotContributionInput>,
        winnersByPot: Map<Int, List<String>>,
        clockwiseFromDealerOrder: List<String>,
        chipUnit: Int = 1,
        deadChips: Int = 0
    ): PotPayoutBreakdown {
        val slices = buildPotSlices(inputs = inputs, deadChips = deadChips)
        val contributionsByPlayer = inputs
            .associate { it.playerId to it.contribution.coerceAtLeast(0) }
            .filterValues { it > 0 }
        val totalPot = slices.sumOf { it.amount }
        val contestedPot = slices.filterNot { it.isUncalledReturn }.sumOf { it.amount }

        val payouts = mutableMapOf<String, Int>()
        val oddChips = mutableMapOf<String, Int>()
        val resolvedWinners = mutableMapOf<Int, List<String>>()
        var allResolved = slices.isNotEmpty()

        for (slice in slices) {
            val winners = when {
                slice.autoWinnerId != null -> listOf(slice.autoWinnerId)
                else -> (winnersByPot[slice.index] ?: emptyList())
                    .distinct()
                    .filter { it in slice.eligiblePlayerIds }
            }

            if (winners.isEmpty()) {
                allResolved = false
                continue
            }

            resolvedWinners[slice.index] = winners
            val (slicePayouts, sliceOdd) = splitAmount(
                amount = slice.amount,
                winnerIds = winners,
                clockwiseFromDealerOrder = clockwiseFromDealerOrder,
                chipUnit = chipUnit
            )
            slicePayouts.forEach { (id, amt) ->
                payouts[id] = (payouts[id] ?: 0) + amt
            }
            sliceOdd.forEach { (id, amt) ->
                oddChips[id] = (oddChips[id] ?: 0) + amt
            }
        }

        val allPlayerIds = (inputs.map { it.playerId } + payouts.keys).distinct()
        val netByPlayer = allPlayerIds.associateWith { id ->
            (payouts[id] ?: 0) - (contributionsByPlayer[id] ?: 0)
        }

        return PotPayoutBreakdown(
            slices = slices,
            totalPot = totalPot,
            contestedPot = contestedPot,
            winnersByPot = resolvedWinners,
            payoutsByPlayer = payouts.filterValues { it > 0 },
            contributionsByPlayer = contributionsByPlayer,
            netByPlayer = netByPlayer,
            oddChipsByPlayer = oddChips.filterValues { it > 0 },
            isComplete = allResolved
        )
    }

    /**
     * Quick split of a single total pot amount across 1+ winners without entering individual bets.
     */
    fun calculateQuickSplit(
        totalPot: Int,
        winnerIds: List<String>,
        clockwiseFromDealerOrder: List<String>,
        chipUnit: Int = 1
    ): PotPayoutBreakdown {
        val safePot = totalPot.coerceAtLeast(0)
        val distinctWinners = winnerIds.distinct()
        if (safePot <= 0) {
            return PotPayoutBreakdown(
                slices = emptyList(),
                totalPot = 0,
                contestedPot = 0,
                winnersByPot = emptyMap(),
                payoutsByPlayer = emptyMap(),
                contributionsByPlayer = emptyMap(),
                netByPlayer = emptyMap(),
                oddChipsByPlayer = emptyMap(),
                isComplete = false
            )
        }

        val slice = PotSlice(
            index = 0,
            amount = safePot,
            eligiblePlayerIds = distinctWinners,
            isUncalledReturn = false,
            autoWinnerId = null
        )

        if (distinctWinners.isEmpty()) {
            return PotPayoutBreakdown(
                slices = listOf(slice),
                totalPot = safePot,
                contestedPot = safePot,
                winnersByPot = emptyMap(),
                payoutsByPlayer = emptyMap(),
                contributionsByPlayer = emptyMap(),
                netByPlayer = emptyMap(),
                oddChipsByPlayer = emptyMap(),
                isComplete = false
            )
        }

        val (payouts, odd) = splitAmount(
            amount = safePot,
            winnerIds = distinctWinners,
            clockwiseFromDealerOrder = clockwiseFromDealerOrder,
            chipUnit = chipUnit
        )

        return PotPayoutBreakdown(
            slices = listOf(slice),
            totalPot = safePot,
            contestedPot = safePot,
            winnersByPot = mapOf(0 to distinctWinners),
            payoutsByPlayer = payouts,
            contributionsByPlayer = emptyMap(),
            netByPlayer = payouts,
            oddChipsByPlayer = odd,
            isComplete = true
        )
    }

    /**
     * Splits [amount] evenly across [winnerIds] in multiples of [chipUnit] (falling back to 1 if
     * [amount] is not divisible by [chipUnit]), awarding odd chips clockwise from left of Dealer.
     */
    fun splitAmount(
        amount: Int,
        winnerIds: List<String>,
        clockwiseFromDealerOrder: List<String>,
        chipUnit: Int = 1
    ): Pair<Map<String, Int>, Map<String, Int>> {
        val safeAmount = amount.coerceAtLeast(0)
        val distinct = winnerIds.distinct()
        if (safeAmount == 0 || distinct.isEmpty()) {
            return emptyMap<String, Int>() to emptyMap()
        }
        if (distinct.size == 1) {
            return mapOf(distinct.first() to safeAmount) to emptyMap()
        }

        val orderLookup = clockwiseFromDealerOrder.withIndex().associate { it.value to it.index }
        val orderedWinners = distinct.sortedBy { orderLookup[it] ?: Int.MAX_VALUE }

        val effectiveUnit = if (chipUnit > 1 && safeAmount % chipUnit == 0) chipUnit else 1
        val totalUnits = safeAmount / effectiveUnit
        val baseUnits = totalUnits / orderedWinners.size
        val remainderUnits = totalUnits % orderedWinners.size

        val payouts = LinkedHashMap<String, Int>(orderedWinners.size)
        val oddChips = LinkedHashMap<String, Int>()
        orderedWinners.forEachIndexed { idx, playerId ->
            val extra = if (idx < remainderUnits) effectiveUnit else 0
            payouts[playerId] = baseUnits * effectiveUnit + extra
            if (extra > 0) {
                oddChips[playerId] = extra
            }
        }
        return payouts to oddChips
    }
}

/**
 * Computes minimum end-of-night cash-out transfers between net losers and net winners.
 */
object PokerSettlementEngine {

    fun calculate(seats: List<PokerSeat>): PokerSettlementSummary {
        val totalChips = seats.sumOf { it.chips }
        val totalBuyIn = seats.sumOf { it.totalBuyIn }
        val discrepancy = totalChips - totalBuyIn
        val netByPlayer = seats.associate { it.id to it.netProfit }

        val debtors = seats
            .filter { it.netProfit < 0 }
            .map { it.id to -it.netProfit }
            .sortedByDescending { it.second }
            .toMutableList()

        val creditors = seats
            .filter { it.netProfit > 0 }
            .map { it.id to it.netProfit }
            .sortedByDescending { it.second }
            .toMutableList()

        val transfers = mutableListOf<PokerSettlementTransfer>()
        var dIdx = 0
        var cIdx = 0
        while (dIdx < debtors.size && cIdx < creditors.size) {
            val (debtorId, debt) = debtors[dIdx]
            val (creditorId, credit) = creditors[cIdx]
            val transferAmount = minOf(debt, credit)
            if (transferAmount > 0) {
                transfers += PokerSettlementTransfer(
                    fromPlayerId = debtorId,
                    toPlayerId = creditorId,
                    amount = transferAmount
                )
            }
            val nextDebt = debt - transferAmount
            val nextCredit = credit - transferAmount
            if (nextDebt == 0) dIdx++ else debtors[dIdx] = debtorId to nextDebt
            if (nextCredit == 0) cIdx++ else creditors[cIdx] = creditorId to nextCredit
        }

        return PokerSettlementSummary(
            totalChips = totalChips,
            totalBuyIn = totalBuyIn,
            discrepancy = discrepancy,
            netByPlayer = netByPlayer,
            transfers = transfers
        )
    }
}
