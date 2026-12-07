package com.scoredeck.games.skullking

import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable
data class SkullKingPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): SkullKingPlayer =
            SkullKingPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
enum class SkullKingScoringMode {
    /**
     * Classic Skull King scoring:
     * - Bid 0: exact = +(10 × cards) + bonus, miss = -(10 × cards)
     * - Bid > 0: exact = +(20 × bid) + bonus, miss = -(10 × |tricks - bid|)
     * - Rascal of Roatan wager: +wager on exact bid, -wager on miss.
     */
    CLASSIC,

    /**
     * Rascal's Scoring (Grandpa Beck's official alternate scoring):
     * - Grapeshot (default): Direct hit = +(10 × cards) + bonus + wager;
     *   Glancing blow (off by 1) = +(5 × cards) + bonus/2 + wager/2;
     *   Complete miss (off by 2+) = -wager (0 base, no bonus).
     * - Cannonball (all-or-nothing): Direct hit = +(15 × cards) + bonus + wager;
     *   Any miss = -wager.
     */
    RASCAL
}

@Serializable
enum class SkullKingRascalBet {
    /** Standard Rascal's bet: 10×cards on exact, 5×cards + half bonus on off-by-1. */
    GRAPESHOT,

    /** High-risk Cannonball bet: 15×cards on exact, 0 on any miss. */
    CANNONBALL
}

@Serializable
enum class SkullKingRoundSchedule {
    /** Classic 10-round voyage: 1, 2, 3, 4, 5, 6, 7, 8, 9, 10 cards. */
    STANDARD,

    /** Even Keel (5 rounds): 2, 4, 6, 8, 10 cards. */
    EVEN_KEEL,

    /** Skip to the Good Part (5 rounds): 6, 7, 8, 9, 10 cards. */
    HIGH_SEAS,

    /** Broadside / Barrage (5 rounds): 10, 10, 10, 10, 10 cards. */
    BARRAGE
}

@Serializable
enum class SkullKingRoundPhase {
    BIDDING,
    TRICKS
}

@Serializable
data class SkullKingPlayerEntry(
    val bid: Int? = null,
    val tricks: Int? = null,
    val rascalBet: SkullKingRascalBet = SkullKingRascalBet.GRAPESHOT,
    val colorFourteens: Int = 0,
    val blackFourteens: Int = 0,
    val mermaidCaptures: Int = 0,
    val pirateCaptures: Int = 0,
    val skullKingCaptures: Int = 0,
    val lootAlliances: Int = 0,
    val customBonus: Int = 0,
    val wager: Int = 0
) {
    val itemizedBonus: Int
        get() = (colorFourteens * SkullKingController.BONUS_COLOR_14) +
            (blackFourteens * SkullKingController.BONUS_BLACK_14) +
            (mermaidCaptures * SkullKingController.BONUS_PIRATE_CAPTURES_MERMAID) +
            (pirateCaptures * SkullKingController.BONUS_SKULL_KING_CAPTURES_PIRATE) +
            (skullKingCaptures * SkullKingController.BONUS_MERMAID_CAPTURES_SKULL_KING) +
            (lootAlliances * SkullKingController.BONUS_LOOT_ALLIANCE)

    /** Total declared bonus points before bid-accuracy gating (always >= 0). */
    val totalBonus: Int
        get() = (itemizedBonus + customBonus).coerceAtLeast(0)

    val hasBonusOrWager: Boolean
        get() = totalBonus > 0 || wager > 0

    val isEmpty: Boolean
        get() = bid == null &&
            tricks == null &&
            rascalBet == SkullKingRascalBet.GRAPESHOT &&
            colorFourteens == 0 &&
            blackFourteens == 0 &&
            mermaidCaptures == 0 &&
            pirateCaptures == 0 &&
            skullKingCaptures == 0 &&
            lootAlliances == 0 &&
            customBonus == 0 &&
            wager == 0

    val isScored: Boolean
        get() = bid != null && tricks != null

    val isExactHit: Boolean
        get() {
            val b = bid ?: return false
            val t = tricks ?: return false
            return b == t
        }

    fun isGlancingBlow(scoringMode: SkullKingScoringMode): Boolean {
        if (scoringMode != SkullKingScoringMode.RASCAL) return false
        if (rascalBet != SkullKingRascalBet.GRAPESHOT) return false
        val b = bid ?: return false
        val t = tricks ?: return false
        return abs(t - b) == 1
    }

    /** Bonus actually awarded given bid accuracy and scoring mode. */
    fun awardedBonus(scoringMode: SkullKingScoringMode): Int {
        if (!isScored) return 0
        return when {
            isExactHit -> totalBonus
            isGlancingBlow(scoringMode) -> totalBonus / 2
            else -> 0
        }
    }

    /** Rascal of Roatan wager delta actually applied given bid accuracy and scoring mode. */
    fun awardedWager(scoringMode: SkullKingScoringMode): Int {
        if (!isScored || wager == 0) return 0
        return when {
            isExactHit -> wager
            isGlancingBlow(scoringMode) -> wager / 2
            else -> -wager
        }
    }

    /**
     * Calculates the player's round score for [cardsDealt] under [scoringMode].
     * Returns null until both bid and tricks have been entered.
     */
    fun calculateScore(cardsDealt: Int, scoringMode: SkullKingScoringMode): Int? {
        val b = bid ?: return null
        val t = tricks ?: return null
        val diff = abs(t - b)
        val bonusAward = awardedBonus(scoringMode)
        val wagerAward = awardedWager(scoringMode)

        val baseScore = when (scoringMode) {
            SkullKingScoringMode.CLASSIC -> {
                if (b == 0) {
                    if (t == 0) {
                        SkullKingController.ZERO_BID_POINTS_PER_CARD * cardsDealt
                    } else {
                        -SkullKingController.ZERO_BID_POINTS_PER_CARD * cardsDealt
                    }
                } else {
                    if (t == b) {
                        SkullKingController.EXACT_BID_POINTS_PER_TRICK * b
                    } else {
                        -SkullKingController.MISS_PENALTY_PER_TRICK * diff
                    }
                }
            }

            SkullKingScoringMode.RASCAL -> {
                when (rascalBet) {
                    SkullKingRascalBet.GRAPESHOT -> when {
                        diff == 0 -> SkullKingController.RASCAL_DIRECT_PER_CARD * cardsDealt
                        diff == 1 -> SkullKingController.RASCAL_GLANCING_PER_CARD * cardsDealt
                        else -> 0
                    }

                    SkullKingRascalBet.CANNONBALL -> when {
                        diff == 0 -> SkullKingController.RASCAL_CANNONBALL_PER_CARD * cardsDealt
                        else -> 0
                    }
                }
            }
        }

        return baseScore + bonusAward + wagerAward
    }
}

@Serializable
data class SkullKingRoundRecord(
    val roundNumber: Int,
    val cardsDealt: Int,
    val dealerId: String? = null,
    val voidedTricks: Int = 0,
    val entries: Map<String, SkullKingPlayerEntry>,
    val deltas: Map<String, Int>
)

data class SkullKingTvRoundRow(
    val roundNumber: Int,
    val cardsDealt: Int,
    val entries: Map<String, SkullKingPlayerEntry>,
    val deltas: Map<String, Int?> = emptyMap(),
    val voidedTricks: Int = 0,
    val isLive: Boolean = false
)

@Serializable
data class SkullKingMatch(
    val groupName: String,
    val scoringMode: SkullKingScoringMode = SkullKingScoringMode.CLASSIC,
    val schedule: SkullKingRoundSchedule = SkullKingRoundSchedule.STANDARD,
    val cardsPerRound: List<Int> = SkullKingController.STANDARD_SCHEDULE,
    val players: List<SkullKingPlayer>,
    val previousScores: Map<String, Int>,
    val currentEntries: Map<String, SkullKingPlayerEntry>,
    val round: Int = 1,
    val phase: SkullKingRoundPhase = SkullKingRoundPhase.BIDDING,
    val voidedTricks: Int = 0,
    val isFinished: Boolean = false,
    val history: List<SkullKingRoundRecord> = emptyList()
) {
    val totalRounds: Int
        get() = cardsPerRound.size.coerceAtLeast(1)

    val cardsDealt: Int
        get() = cardsPerRound.getOrElse(round - 1) { round }.coerceAtLeast(1)

    val isRascalMode: Boolean
        get() = scoringMode == SkullKingScoringMode.RASCAL

    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    val completedRoundCount: Int
        get() = history.size

    val isFinalRound: Boolean
        get() = round >= totalRounds

    val dealerIndex: Int
        get() = if (players.isEmpty()) 0 else (round - 1) % players.size

    val firstLeadIndex: Int
        get() = if (players.isEmpty()) 0 else (dealerIndex + 1) % players.size

    val dealerId: String?
        get() = players.getOrNull(dealerIndex)?.id

    val firstLeadId: String?
        get() = players.getOrNull(firstLeadIndex)?.id

    fun entryOf(playerId: String): SkullKingPlayerEntry =
        currentEntries[playerId] ?: SkullKingPlayerEntry()

    fun bidOf(playerId: String): Int? = entryOf(playerId).bid

    fun tricksOf(playerId: String): Int? = entryOf(playerId).tricks

    fun roundScore(playerId: String): Int? {
        if (isFinished) return null
        return entryOf(playerId).calculateScore(cardsDealt = cardsDealt, scoringMode = scoringMode)
    }

    fun totalScore(playerId: String): Int =
        (previousScores[playerId] ?: 0) + (roundScore(playerId) ?: 0)

    val enteredBidCount: Int
        get() = players.count { bidOf(it.id) != null }

    val allBidsEntered: Boolean
        get() = players.isNotEmpty() && players.all { bidOf(it.id) != null }

    val totalBids: Int
        get() = players.sumOf { bidOf(it.id) ?: 0 }

    val bidDifferenceFromCards: Int
        get() = totalBids - cardsDealt

    val effectiveRoundTricks: Int
        get() = (cardsDealt - voidedTricks).coerceAtLeast(0)

    val enteredTricksCount: Int
        get() = players.count { tricksOf(it.id) != null }

    val allTricksEntered: Boolean
        get() = players.isNotEmpty() && players.all { tricksOf(it.id) != null }

    val totalTricks: Int
        get() = players.sumOf { tricksOf(it.id) ?: 0 }

    val remainingTricks: Int
        get() = effectiveRoundTricks - totalTricks

    val canProceedToTricks: Boolean
        get() = !isFinished && allBidsEntered

    val canCommitRound: Boolean
        get() = !isFinished &&
            allBidsEntered &&
            allTricksEntered &&
            totalTricks == effectiveRoundTricks

    /**
     * When exactly one player is missing their tricks count and the remaining tricks
     * fall within 0..effectiveRoundTricks, returns (player, remainingTricks) for one-tap auto-fill.
     */
    fun soleRemainingTricksPlayer(): Pair<SkullKingPlayer, Int>? {
        if (isFinished || phase != SkullKingRoundPhase.TRICKS) return null
        val missing = players.filter { tricksOf(it.id) == null }
        if (missing.size != 1) return null
        val rem = remainingTricks
        if (rem !in 0..effectiveRoundTricks) return null
        return missing.first() to rem
    }

    val hasInProgressEntries: Boolean
        get() = currentEntries.values.any { !it.isEmpty } || voidedTricks > 0

    fun hasAnyScoredData(): Boolean =
        history.isNotEmpty() || currentEntries.values.any { it.isScored }

    fun hasAnyRecordedProgress(): Boolean = hasAnyScoredData()

    fun exactHitsCount(playerId: String): Int {
        val pastHits = history.count { it.entries[playerId]?.isExactHit == true }
        val currentHit = if (!isFinished && entryOf(playerId).isExactHit) 1 else 0
        return pastHits + currentHit
    }

    fun scoredRoundsCount(playerId: String): Int {
        val pastCount = history.count { it.entries[playerId]?.isScored == true }
        val currentCount = if (!isFinished && entryOf(playerId).isScored) 1 else 0
        return pastCount + currentCount
    }

    fun totalAwardedBonus(playerId: String): Int {
        val pastBonus = history.sumOf { it.entries[playerId]?.awardedBonus(scoringMode) ?: 0 }
        val currentBonus = if (!isFinished) entryOf(playerId).awardedBonus(scoringMode) else 0
        return pastBonus + currentBonus
    }

    fun rankedPlayers(): List<SkullKingPlayer> =
        players.sortedWith(
            compareByDescending<SkullKingPlayer> { totalScore(it.id) }
                .thenBy { it.name.lowercase() }
        )

    fun rankOf(playerId: String): Int {
        val myScore = totalScore(playerId)
        return 1 + players.count { totalScore(it.id) > myScore }
    }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyScoredData()) return emptySet()
        val bestScore = players.maxOf { totalScore(it.id) }
        return players.filter { totalScore(it.id) == bestScore }.map { it.id }.toSet()
    }

    fun winners(): List<SkullKingPlayer> {
        if (!isFinished || players.isEmpty()) return emptyList()
        val bestScore = players.maxOf { totalScore(it.id) }
        return rankedPlayers().filter { totalScore(it.id) == bestScore }
    }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val completedRounds = history.sortedBy { it.roundNumber }
        val includeCurrentRound = !isFinished && (
            currentEntries.values.any { it.isScored } || completedRounds.isEmpty()
            )

        val allRecords = buildList {
            addAll(completedRounds)
            if (includeCurrentRound) {
                add(
                    SkullKingRoundRecord(
                        roundNumber = round,
                        cardsDealt = cardsDealt,
                        dealerId = dealerId,
                        voidedTricks = voidedTricks,
                        entries = players.associate { it.id to entryOf(it.id) },
                        deltas = players.associate { it.id to (roundScore(it.id) ?: 0) }
                    )
                )
            }
        }

        val finalScores = players.associate { it.id to totalScore(it.id) }
        val winnerIds = if (hasAnyScoredData()) {
            val bestScore = finalScores.values.maxOrNull() ?: 0
            players.filter { (finalScores[it.id] ?: 0) == bestScore }.map { it.id }
        } else {
            emptyList()
        }

        val roundSnapshots = allRecords.map { rec ->
            val tags = players.associate { p ->
                val entry = rec.entries[p.id]
                val list = buildList {
                    if (entry != null && entry.isScored) {
                        when {
                            entry.isExactHit -> {
                                add("exact")
                                if (entry.bid == 0) add("zero_hit")
                            }

                            entry.isGlancingBlow(scoringMode) -> add("glancing")
                            else -> add("miss")
                        }
                        if (entry.awardedBonus(scoringMode) > 0) add("bonus")
                        if (isRascalMode && entry.rascalBet == SkullKingRascalBet.CANNONBALL) {
                            add("cannonball")
                        }
                    }
                }
                p.id to list
            }.filterValues { it.isNotEmpty() }

            MatchRoundSnapshot(
                roundNumber = rec.roundNumber,
                deltas = rec.deltas,
                tags = tags
            )
        }

        return CompletedMatchRecord(
            gameId = SkullKingController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeHighlights(allRecords),
            isLive = isLive
        )
    }

    private fun computeHighlights(records: List<SkullKingRoundRecord>): List<GameStatHighlight> {
        val scoredRecords = records.filter { rec ->
            rec.entries.values.any { it.isScored }
        }
        if (scoredRecords.isEmpty()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Sharpshooter — highest exact-bid accuracy (>= 2 scored rounds)
        if (scoredRecords.size >= 2) {
            val accuracyStats = players.mapNotNull { player ->
                val total = scoredRecords.count { it.entries[player.id]?.isScored == true }
                if (total == 0) return@mapNotNull null
                val hits = scoredRecords.count { it.entries[player.id]?.isExactHit == true }
                Triple(player, hits, total)
            }
            val topAccuracy = accuracyStats
                .filter { it.second > 0 }
                .maxWithOrNull(
                    compareBy<Triple<SkullKingPlayer, Int, Int>> {
                        it.second.toDouble() / it.third.toDouble()
                    }.thenBy { it.second }
                )
            if (topAccuracy != null) {
                val pct = ((topAccuracy.second.toDouble() / topAccuracy.third.toDouble()) * 100.0).roundToInt()
                highlights += GameStatHighlight(
                    id = "skullking_sharpshooter",
                    title = "Sharpshooter",
                    playerName = topAccuracy.first.name,
                    detail = "$pct% exact bids (${topAccuracy.second}/${topAccuracy.third})",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        // 2. Bounty Hunter — most total awarded bonus points (>= 20)
        val bonusTotals = players.associateWith { player ->
            scoredRecords.sumOf { rec ->
                rec.entries[player.id]?.awardedBonus(scoringMode) ?: 0
            }
        }
        val topBonus = bonusTotals.maxByOrNull { it.value }
        if (topBonus != null && topBonus.value >= 20) {
            highlights += GameStatHighlight(
                id = "skullking_bounty_hunter",
                title = "Bounty Hunter",
                playerName = topBonus.key.name,
                detail = "+${topBonus.value} bonus pts earned",
                tone = HighlightTone.TERTIARY
            )
        }

        // 3. Ghost Ship — most exact zero bids (>= 2)
        val zeroHits = players.associateWith { player ->
            scoredRecords.count { rec ->
                val e = rec.entries[player.id]
                e != null && e.isExactHit && e.bid == 0
            }
        }
        val topZero = zeroHits.maxByOrNull { it.value }
        if (topZero != null && topZero.value >= 2) {
            highlights += GameStatHighlight(
                id = "skullking_ghost_ship",
                title = "Ghost Ship",
                playerName = topZero.key.name,
                detail = "${topZero.value} exact zero bids",
                tone = HighlightTone.PRIMARY
            )
        }

        // 4. Plunderer — biggest single round haul (>= 60 pts)
        var bestHaulPlayer: SkullKingPlayer? = null
        var bestHaulScore = 0
        var bestHaulRound = 0
        scoredRecords.forEach { rec ->
            players.forEach { player ->
                val delta = rec.deltas[player.id] ?: 0
                if (delta > bestHaulScore) {
                    bestHaulScore = delta
                    bestHaulPlayer = player
                    bestHaulRound = rec.roundNumber
                }
            }
        }
        if (bestHaulPlayer != null && bestHaulScore >= 60) {
            highlights += GameStatHighlight(
                id = "skullking_plunderer",
                title = "Biggest Plunder",
                playerName = bestHaulPlayer.name,
                detail = "+$bestHaulScore pts in Round $bestHaulRound",
                tone = HighlightTone.PRIMARY
            )
        }

        // 5. Walk the Plank — most missed bids (>= 3)
        val missCounts = players.associateWith { player ->
            scoredRecords.count { rec ->
                val e = rec.entries[player.id]
                e != null && e.isScored && !e.isExactHit && !e.isGlancingBlow(scoringMode)
            }
        }
        val topMiss = missCounts.maxByOrNull { it.value }
        if (topMiss != null && topMiss.value >= 3) {
            highlights += GameStatHighlight(
                id = "skullking_walk_the_plank",
                title = "Walk the Plank",
                playerName = topMiss.key.name,
                detail = "${topMiss.value} missed bids",
                tone = HighlightTone.ERROR
            )
        }

        return highlights
    }

    fun allRoundsForTv(): List<SkullKingTvRoundRow> {
        val completed = history.asReversed().map { record ->
            SkullKingTvRoundRow(
                roundNumber = record.roundNumber,
                cardsDealt = record.cardsDealt,
                entries = record.entries,
                deltas = record.deltas.mapValues { (_, v) -> v },
                voidedTricks = record.voidedTricks,
                isLive = false
            )
        }
        val liveOpen = !isFinished && (
            players.any { !entryOf(it.id).isEmpty } || voidedTricks > 0
            )
        return if (liveOpen) {
            completed + SkullKingTvRoundRow(
                roundNumber = round,
                cardsDealt = cardsDealt,
                entries = players.associate { it.id to entryOf(it.id) },
                deltas = players.associate { it.id to roundScore(it.id) },
                voidedTricks = voidedTricks,
                isLive = true
            )
        } else {
            completed
        }
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = round,
            targetScore = null,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = roundScore(player.id),
                    isLeader = player.id in leaders
                )
            }
        )
    }
}

@Serializable
enum class SkullKingActionType {
    SET_BID,
    SET_TRICKS,
    SET_PHASE,
    SET_RASCAL_BET,
    SET_BONUS,
    ADJUST_CUSTOM_BONUS,
    SET_VOIDED_TRICKS,
    NEXT_ROUND,
    PREVIOUS_ROUND,
    REMATCH
}

@Serializable
data class SkullKingRemoteAction(
    val type: SkullKingActionType,
    val playerId: String? = null,
    val value: Int? = null,
    val phase: SkullKingRoundPhase? = null,
    val rascalBet: SkullKingRascalBet? = null,
    val colorFourteens: Int? = null,
    val blackFourteens: Int? = null,
    val mermaidCaptures: Int? = null,
    val pirateCaptures: Int? = null,
    val skullKingCaptures: Int? = null,
    val lootAlliances: Int? = null,
    val customBonus: Int? = null,
    val wager: Int? = null
)

object SkullKingSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: SkullKingMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): SkullKingMatch? =
        runCatching { json.decodeFromString<SkullKingMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: SkullKingRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): SkullKingRemoteAction? =
        runCatching { json.decodeFromString<SkullKingRemoteAction>(actionJson) }.getOrNull()
}
