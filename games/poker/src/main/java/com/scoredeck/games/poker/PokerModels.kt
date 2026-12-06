package com.scoredeck.games.poker

import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import com.scoredeck.core.stats.MatchScoreKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object PokerRules {
    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 10
    const val DEFAULT_STARTING_STACK = 1000
    const val DEFAULT_SMALL_BLIND = 10
    const val DEFAULT_BIG_BLIND = 20
    const val DEFAULT_CHIP_UNIT = 5
    const val MAX_UNDO_STEPS = 40
    const val MAX_POT_HISTORY = 50

    val STARTING_STACK_PRESETS: List<Int> = listOf(500, 1000, 2000, 5000)
    val BLIND_LEVEL_PRESETS: List<Pair<Int, Int>> = listOf(
        5 to 10,
        10 to 20,
        25 to 50,
        50 to 100,
        100 to 200,
        200 to 400
    )
    val CHIP_UNIT_PRESETS: List<Int> = listOf(1, 5, 10, 25, 100)
}

@Serializable
enum class PokerSeatRole {
    DEALER,
    SMALL_BLIND,
    BIG_BLIND,
    DEALER_SMALL_BLIND
}

@Serializable
enum class PokerPotMode {
    SIDE_POT,
    QUICK_SPLIT
}

@Serializable
data class PokerSeat(
    val id: String,
    val name: String,
    val colorHex: Long,
    val chips: Int,
    val totalBuyIn: Int,
    val buyInCount: Int = 1,
    val handsWon: Int = 0,
    val sittingOut: Boolean = false
) {
    val netProfit: Int
        get() = chips - totalBuyIn

    val isBusted: Boolean
        get() = chips <= 0

    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player, startingStack: Int): PokerSeat = PokerSeat(
            id = player.id,
            name = player.name,
            colorHex = player.colorHex,
            chips = startingStack,
            totalBuyIn = startingStack,
            buyInCount = 1,
            handsWon = 0,
            sittingOut = false
        )
    }
}

@Serializable
data class PokerPotLogEntry(
    val handNumber: Int,
    val totalPot: Int,
    val potCount: Int,
    val winnerIds: List<String>,
    val payoutsByPlayer: Map<String, Int>,
    val netByPlayer: Map<String, Int>,
    val mode: PokerPotMode
)

@Serializable
data class PokerNetSnapshot(
    val stepNumber: Int,
    val netByPlayer: Map<String, Int>,
    val winnerIds: List<String> = emptyList()
)

@Serializable
data class PokerMatch(
    val groupName: String,
    val startingStack: Int = PokerRules.DEFAULT_STARTING_STACK,
    val smallBlind: Int = PokerRules.DEFAULT_SMALL_BLIND,
    val bigBlind: Int = PokerRules.DEFAULT_BIG_BLIND,
    val ante: Int = 0,
    val chipUnit: Int = PokerRules.DEFAULT_CHIP_UNIT,
    val dealerIndex: Int = 0,
    val players: List<PokerSeat>,
    val potHistory: List<PokerPotLogEntry> = emptyList(),
    val netHistory: List<PokerNetSnapshot> = emptyList(),
    val hasRecordedChanges: Boolean = false
) {
    val totalChipsOnTable: Int
        get() = players.sumOf { it.chips }

    val totalBuyIns: Int
        get() = players.sumOf { it.totalBuyIn }

    val chipDiscrepancy: Int
        get() = totalChipsOnTable - totalBuyIns

    val recordedPotsCount: Int
        get() = potHistory.size

    fun seat(playerId: String): PokerSeat? = players.firstOrNull { it.id == playerId }

    fun activeSeats(): List<PokerSeat> = players.filter { !it.sittingOut && it.chips > 0 }

    /**
     * Resolves Dealer (D), Small Blind (SB), and Big Blind (BB) badges for active players,
     * following standard Texas Hold'em rules (including Heads-Up where Dealer = SB).
     */
    fun seatRoles(): Map<String, PokerSeatRole> {
        if (players.isEmpty()) return emptyMap()
        val eligibleIndices = players.indices.filter { !players[it].sittingOut }
        if (eligibleIndices.isEmpty()) return emptyMap()

        val safeDealerIdx = dealerIndex.coerceIn(0, players.lastIndex)
        val dealerPosInEligible = eligibleIndices.indexOfFirst { it >= safeDealerIdx }
            .let { if (it == -1) 0 else it }

        val dealerSeatIdx = eligibleIndices[dealerPosInEligible]
        val roles = LinkedHashMap<String, PokerSeatRole>()

        if (eligibleIndices.size == 1) {
            roles[players[dealerSeatIdx].id] = PokerSeatRole.DEALER
            return roles
        }

        if (eligibleIndices.size == 2) {
            // Heads-up: Dealer posts Small Blind, other seat posts Big Blind
            val bbSeatIdx = eligibleIndices[(dealerPosInEligible + 1) % 2]
            roles[players[dealerSeatIdx].id] = PokerSeatRole.DEALER_SMALL_BLIND
            roles[players[bbSeatIdx].id] = PokerSeatRole.BIG_BLIND
            return roles
        }

        val sbSeatIdx = eligibleIndices[(dealerPosInEligible + 1) % eligibleIndices.size]
        val bbSeatIdx = eligibleIndices[(dealerPosInEligible + 2) % eligibleIndices.size]
        roles[players[dealerSeatIdx].id] = PokerSeatRole.DEALER
        roles[players[sbSeatIdx].id] = PokerSeatRole.SMALL_BLIND
        roles[players[bbSeatIdx].id] = PokerSeatRole.BIG_BLIND
        return roles
    }

    /**
     * Player IDs in clockwise order starting with the first seat left of the Dealer button.
     * Used by [PokerPotCalculator] for odd-chip split pot distribution.
     */
    fun clockwiseFromLeftOfDealerIds(): List<String> {
        if (players.isEmpty()) return emptyList()
        val safeDealer = dealerIndex.coerceIn(0, players.lastIndex)
        return List(players.size) { offset ->
            players[(safeDealer + 1 + offset) % players.size].id
        }
    }

    fun rankedPlayers(): List<PokerSeat> = players.sortedWith(
        compareByDescending<PokerSeat> { it.netProfit }
            .thenByDescending { it.chips }
            .thenByDescending { it.handsWon }
            .thenBy { it.name.lowercase() }
    )

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasRecordedChanges) return emptySet()
        val topNet = players.maxOf { it.netProfit }
        val topCandidates = players.filter { it.netProfit == topNet }
        if (topNet == 0 && players.all { it.handsWon == 0 }) return emptySet()
        val topChips = topCandidates.maxOf { it.chips }
        return topCandidates.filter { it.chips == topChips }.map { it.id }.toSet()
    }

    fun withChipDelta(playerId: String, delta: Int): PokerMatch? {
        if (delta == 0) return null
        val target = seat(playerId) ?: return null
        val nextChips = (target.chips + delta).coerceAtLeast(0)
        if (nextChips == target.chips) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(chips = nextChips) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withExactChips(playerId: String, exactChips: Int): PokerMatch? {
        val target = seat(playerId) ?: return null
        val nextChips = exactChips.coerceAtLeast(0)
        if (nextChips == target.chips) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(chips = nextChips) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withRebuy(playerId: String, amount: Int = startingStack): PokerMatch? {
        val safeAmount = amount.coerceAtLeast(1)
        if (seat(playerId) == null) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) {
                    p.copy(
                        chips = p.chips + safeAmount,
                        totalBuyIn = p.totalBuyIn + safeAmount,
                        buyInCount = p.buyInCount + 1,
                        sittingOut = false
                    )
                } else {
                    p
                }
            },
            hasRecordedChanges = true
        )
    }

    fun withBuyInAdjustment(playerId: String, delta: Int): PokerMatch? {
        if (delta == 0) return null
        val target = seat(playerId) ?: return null
        val nextBuyIn = (target.totalBuyIn + delta).coerceAtLeast(0)
        if (nextBuyIn == target.totalBuyIn) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(totalBuyIn = nextBuyIn) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withHandsWonDelta(playerId: String, delta: Int): PokerMatch? {
        if (delta == 0) return null
        val target = seat(playerId) ?: return null
        val nextWins = (target.handsWon + delta).coerceAtLeast(0)
        if (nextWins == target.handsWon) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(handsWon = nextWins) else p
            },
            hasRecordedChanges = true
        )
    }

    fun withToggleSittingOut(playerId: String): PokerMatch? {
        if (seat(playerId) == null) return null
        return copy(
            players = players.map { p ->
                if (p.id == playerId) p.copy(sittingOut = !p.sittingOut) else p
            }
        )
    }

    fun withNextDealer(): PokerMatch? {
        if (players.size < 2) return null
        val eligibleIndices = players.indices.filter { !players[it].sittingOut }
        val nextIdx = if (eligibleIndices.size >= 2) {
            val currentPos = eligibleIndices.indexOfFirst { it >= dealerIndex }
                .let { if (it == -1) 0 else it }
            eligibleIndices[(currentPos + 1) % eligibleIndices.size]
        } else {
            (dealerIndex + 1) % players.size
        }
        return copy(dealerIndex = nextIdx)
    }

    fun withSetDealer(playerId: String): PokerMatch? {
        val idx = players.indexOfFirst { it.id == playerId }
        if (idx == -1 || idx == dealerIndex) return null
        return copy(dealerIndex = idx)
    }

    fun withBlinds(small: Int, big: Int, nextAnte: Int = ante): PokerMatch? {
        val safeSmall = small.coerceAtLeast(0)
        val safeBig = big.coerceAtLeast(1)
        val safeAnte = nextAnte.coerceAtLeast(0)
        if (safeSmall == smallBlind && safeBig == bigBlind && safeAnte == ante) return null
        return copy(smallBlind = safeSmall, bigBlind = safeBig, ante = safeAnte)
    }

    fun withChipUnit(unit: Int): PokerMatch? {
        val safeUnit = unit.coerceAtLeast(1)
        if (safeUnit == chipUnit) return null
        return copy(chipUnit = safeUnit)
    }

    /**
     * Applies a completed Side & Split Pot calculation to player stacks, win counters, and pot history.
     */
    fun withAppliedSidePot(
        inputs: List<PotContributionInput>,
        winnersByPot: Map<Int, List<String>>,
        deadChips: Int = 0,
        rotateDealer: Boolean = true
    ): PokerMatch? {
        val breakdown = PokerPotCalculator.calculateBreakdown(
            inputs = inputs,
            winnersByPot = winnersByPot,
            clockwiseFromDealerOrder = clockwiseFromLeftOfDealerIds(),
            chipUnit = chipUnit,
            deadChips = deadChips
        )
        if (!breakdown.isComplete || breakdown.totalPot <= 0) return null

        val contestedWinners = breakdown.slices
            .filterNot { it.isUncalledReturn }
            .flatMap { breakdown.winnersByPot[it.index].orEmpty() }
            .distinct()

        val updatedPlayers = players.map { seat ->
            val netDelta = breakdown.netByPlayer[seat.id] ?: 0
            val wonHand = seat.id in contestedWinners
            seat.copy(
                chips = (seat.chips + netDelta).coerceAtLeast(0),
                handsWon = if (wonHand) seat.handsWon + 1 else seat.handsWon
            )
        }

        val nextHandNumber = potHistory.size + 1
        val logEntry = PokerPotLogEntry(
            handNumber = nextHandNumber,
            totalPot = breakdown.contestedPot.takeIf { it > 0 } ?: breakdown.totalPot,
            potCount = breakdown.slices.count { !it.isUncalledReturn }.coerceAtLeast(1),
            winnerIds = contestedWinners,
            payoutsByPlayer = breakdown.payoutsByPlayer,
            netByPlayer = breakdown.netByPlayer,
            mode = PokerPotMode.SIDE_POT
        )

        val snapshot = PokerNetSnapshot(
            stepNumber = netHistory.size + 1,
            netByPlayer = updatedPlayers.associate { it.id to it.netProfit },
            winnerIds = contestedWinners
        )

        val base = copy(
            players = updatedPlayers,
            potHistory = (potHistory + logEntry).takeLast(PokerRules.MAX_POT_HISTORY),
            netHistory = netHistory + snapshot,
            hasRecordedChanges = true
        )
        return if (rotateDealer) base.withNextDealer() ?: base else base
    }

    /**
     * Applies a Quick Split result (adds each winner's share to their stack and increments wins).
     */
    fun withAppliedQuickSplit(
        totalPot: Int,
        winnerIds: List<String>,
        rotateDealer: Boolean = true
    ): PokerMatch? {
        val validWinners = winnerIds.distinct().filter { seat(it) != null }
        val breakdown = PokerPotCalculator.calculateQuickSplit(
            totalPot = totalPot,
            winnerIds = validWinners,
            clockwiseFromDealerOrder = clockwiseFromLeftOfDealerIds(),
            chipUnit = chipUnit
        )
        if (!breakdown.isComplete || breakdown.totalPot <= 0) return null

        val updatedPlayers = players.map { seat ->
            val payout = breakdown.payoutsByPlayer[seat.id] ?: 0
            if (payout > 0) {
                seat.copy(
                    chips = seat.chips + payout,
                    handsWon = seat.handsWon + 1
                )
            } else {
                seat
            }
        }

        val nextHandNumber = potHistory.size + 1
        val logEntry = PokerPotLogEntry(
            handNumber = nextHandNumber,
            totalPot = breakdown.totalPot,
            potCount = 1,
            winnerIds = validWinners,
            payoutsByPlayer = breakdown.payoutsByPlayer,
            netByPlayer = breakdown.payoutsByPlayer,
            mode = PokerPotMode.QUICK_SPLIT
        )

        val snapshot = PokerNetSnapshot(
            stepNumber = netHistory.size + 1,
            netByPlayer = updatedPlayers.associate { it.id to it.netProfit },
            winnerIds = validWinners
        )

        val base = copy(
            players = updatedPlayers,
            potHistory = (potHistory + logEntry).takeLast(PokerRules.MAX_POT_HISTORY),
            netHistory = netHistory + snapshot,
            hasRecordedChanges = true
        )
        return if (rotateDealer) base.withNextDealer() ?: base else base
    }

    fun resetMatch(): PokerMatch = copy(
        dealerIndex = 0,
        players = players.map { seat ->
            seat.copy(
                chips = startingStack,
                totalBuyIn = startingStack,
                buyInCount = 1,
                handsWon = 0,
                sittingOut = false
            )
        },
        potHistory = emptyList(),
        netHistory = emptyList(),
        hasRecordedChanges = false
    )

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = recordedPotsCount.takeIf { it > 0 } ?: 1,
            targetScore = null,
            rankedScores = rankedPlayers().map { seat ->
                CastPlayerScore(
                    player = seat.toCorePlayer(),
                    score = seat.chips,
                    roundDelta = seat.netProfit.takeIf { it != 0 },
                    isLeader = seat.id in leaders
                )
            }
        )
    }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasRecordedChanges) return null

        val currentNet = players.associate { it.id to it.netProfit }
        val snapshots = buildList {
            addAll(netHistory)
            val last = netHistory.lastOrNull()
            if (last == null || last.netByPlayer != currentNet) {
                add(
                    PokerNetSnapshot(
                        stepNumber = (last?.stepNumber ?: 0) + 1,
                        netByPlayer = currentNet
                    )
                )
            }
        }

        val rounds = mutableListOf<MatchRoundSnapshot>()
        var previousNet = players.associate { it.id to 0 }
        snapshots.forEach { snap ->
            val deltas = players.associate { seat ->
                val curr = snap.netByPlayer[seat.id] ?: seat.netProfit
                seat.id to (curr - (previousNet[seat.id] ?: 0))
            }
            val tags = snap.winnerIds.associateWith { listOf("pot_win") }
            rounds += MatchRoundSnapshot(
                roundNumber = snap.stepNumber,
                deltas = deltas,
                tags = tags
            )
            previousNet = snap.netByPlayer
        }

        val finalScores = players.associate { it.id to it.netProfit }
        val winners = leaderIds().toList().ifEmpty {
            val topNet = players.maxOf { it.netProfit }
            players.filter { it.netProfit == topNet }.map { it.id }
        }

        return CompletedMatchRecord(
            gameId = PokerController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = rounds,
            finalScores = finalScores,
            winnerIds = winners,
            extraHighlights = computeHighlights(),
            isLive = isLive,
            scoreKind = MatchScoreKind.POINTS,
            placementRanks = finishRanks()
        )
    }

    private fun finishRanks(): Map<String, Int> {
        val ordered = rankedPlayers()
        val ranks = mutableMapOf<String, Int>()
        ordered.forEachIndexed { index, seat ->
            val previous = ordered.getOrNull(index - 1)
            val tied = previous != null &&
                previous.netProfit == seat.netProfit &&
                previous.chips == seat.chips &&
                previous.handsWon == seat.handsWon
            ranks[seat.id] = if (tied) ranks.getValue(previous.id) else index + 1
        }
        return ranks
    }

    private fun computeHighlights(): List<GameStatHighlight> {
        val highlights = mutableListOf<GameStatHighlight>()

        val topWinner = players.maxByOrNull { it.handsWon }
        if (topWinner != null && topWinner.handsWon >= 2) {
            highlights += GameStatHighlight(
                id = "poker_pot_collector",
                title = "Pot Collector",
                playerName = topWinner.name,
                detail = "${topWinner.handsWon} pots won",
                tone = HighlightTone.PRIMARY
            )
        }

        val biggestPot = potHistory.maxByOrNull { it.totalPot }
        if (biggestPot != null && biggestPot.totalPot > 0) {
            val winnerNames = biggestPot.winnerIds.mapNotNull { seat(it)?.name }.joinToString(" & ")
            highlights += GameStatHighlight(
                id = "poker_biggest_pot",
                title = "Biggest Pot",
                playerName = winnerNames.ifBlank { null },
                detail = "${biggestPot.totalPot} chips" + if (biggestPot.winnerIds.size > 1) " (split)" else "",
                tone = HighlightTone.SECONDARY
            )
        }

        val mostRebuys = players.maxByOrNull { it.buyInCount }
        if (mostRebuys != null && mostRebuys.buyInCount >= 2) {
            highlights += GameStatHighlight(
                id = "poker_deep_pockets",
                title = "Deep Pockets",
                playerName = mostRebuys.name,
                detail = "${mostRebuys.buyInCount} buy-ins (${mostRebuys.totalBuyIn} total)",
                tone = HighlightTone.TERTIARY
            )
        }

        return highlights
    }
}

@Serializable
enum class PokerActionType {
    ADJUST_CHIPS,
    SET_EXACT_CHIPS,
    REBUY,
    ADJUST_BUY_IN,
    ADJUST_HANDS_WON,
    TOGGLE_SITTING_OUT,
    NEXT_DEALER,
    SET_DEALER,
    SET_BLINDS,
    SET_CHIP_UNIT,
    APPLY_SIDE_POT,
    APPLY_QUICK_SPLIT,
    UNDO,
    REMATCH
}

@Serializable
data class PokerRemoteAction(
    val type: PokerActionType,
    val playerId: String? = null,
    val delta: Int? = null,
    val value: Int? = null,
    val smallBlind: Int? = null,
    val bigBlind: Int? = null,
    val ante: Int? = null,
    val deadChips: Int? = null,
    val rotateDealer: Boolean? = null,
    val contributions: List<PotContributionInput>? = null,
    val winnersByPot: Map<Int, List<String>>? = null,
    val winnerIds: List<String>? = null
)

object PokerSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: PokerMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): PokerMatch? =
        runCatching { json.decodeFromString<PokerMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: PokerRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): PokerRemoteAction? =
        runCatching { json.decodeFromString<PokerRemoteAction>(actionJson) }.getOrNull()
}
