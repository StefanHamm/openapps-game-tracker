package com.scoredeck.games.wizard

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
data class WizardPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): WizardPlayer =
            WizardPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
enum class WizardBidRule {
    /** Free bidding: total bids may equal the number of cards dealt in the round. */
    STANDARD,

    /** Plus/Minus (Hook Rule): dealer cannot make total bids equal the round's trick count. */
    FORBID_EVEN,

    /** Plus/Minus from Round 2+: Round 1 allows any bid, rounds 2+ forbid even total bids. */
    FORBID_EVEN_AFTER_ROUND_1;

    fun forbidsEvenBidsInRound(round: Int): Boolean = when (this) {
        STANDARD -> false
        FORBID_EVEN -> true
        FORBID_EVEN_AFTER_ROUND_1 -> round > 1
    }
}

@Serializable
enum class WizardRoundPhase {
    BIDDING,
    TRICKS
}

@Serializable
data class WizardPlayerEntry(
    val bid: Int? = null,
    val tricks: Int? = null
) {
    val isEmpty: Boolean
        get() = bid == null && tricks == null

    val isScored: Boolean
        get() = bid != null && tricks != null

    val isExactHit: Boolean
        get() = bid != null && tricks != null && bid == tricks

    /**
     * Official Wizard scoring:
     * - Exact bid (`bid == tricks`): +20 + (10 × tricks)
     * - Missed bid (`bid != tricks`): -10 × |tricks - bid|
     * Returns null until both bid and tricks have been entered.
     */
    fun calculateScore(): Int? {
        val b = bid ?: return null
        val t = tricks ?: return null
        return if (b == t) {
            WizardController.EXACT_BID_BONUS + (WizardController.POINTS_PER_TRICK * t)
        } else {
            -WizardController.PENALTY_PER_OFF_TRICK * abs(t - b)
        }
    }
}

@Serializable
data class WizardRoundRecord(
    val roundNumber: Int,
    val dealerId: String? = null,
    val entries: Map<String, WizardPlayerEntry>,
    val deltas: Map<String, Int>
)

data class WizardTvRoundRow(
    val roundNumber: Int,
    val entries: Map<String, WizardPlayerEntry>
)

@Serializable
data class WizardMatch(
    val groupName: String,
    val totalRounds: Int,
    val bidRule: WizardBidRule = WizardBidRule.STANDARD,
    val players: List<WizardPlayer>,
    val previousScores: Map<String, Int>,
    val currentEntries: Map<String, WizardPlayerEntry>,
    val round: Int = 1,
    val phase: WizardRoundPhase = WizardRoundPhase.BIDDING,
    val isFinished: Boolean = false,
    val history: List<WizardRoundRecord> = emptyList()
) {
    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    val completedRoundCount: Int
        get() = history.size

    val isFinalRound: Boolean
        get() = round >= totalRounds

    val dealerIndex: Int
        get() = if (players.isEmpty()) 0 else (round - 1) % players.size

    val firstBidderIndex: Int
        get() = if (players.isEmpty()) 0 else (dealerIndex + 1) % players.size

    val dealerId: String?
        get() = players.getOrNull(dealerIndex)?.id

    val firstBidderId: String?
        get() = players.getOrNull(firstBidderIndex)?.id

    fun entryOf(playerId: String): WizardPlayerEntry =
        currentEntries[playerId] ?: WizardPlayerEntry()

    fun bidOf(playerId: String): Int? = entryOf(playerId).bid

    fun tricksOf(playerId: String): Int? = entryOf(playerId).tricks

    fun roundScore(playerId: String): Int? = entryOf(playerId).calculateScore()

    fun totalScore(playerId: String): Int =
        (previousScores[playerId] ?: 0) + (roundScore(playerId) ?: 0)

    val enteredBidCount: Int
        get() = players.count { bidOf(it.id) != null }

    val allBidsEntered: Boolean
        get() = players.isNotEmpty() && players.all { bidOf(it.id) != null }

    val totalBids: Int
        get() = players.sumOf { bidOf(it.id) ?: 0 }

    val bidDifferenceFromRound: Int
        get() = totalBids - round

    val enteredTricksCount: Int
        get() = players.count { tricksOf(it.id) != null }

    val allTricksEntered: Boolean
        get() = players.isNotEmpty() && players.all { tricksOf(it.id) != null }

    val totalTricks: Int
        get() = players.sumOf { tricksOf(it.id) ?: 0 }

    val remainingTricks: Int
        get() = round - totalTricks

    val forbidsEvenBidsNow: Boolean
        get() = !isFinished && bidRule.forbidsEvenBidsInRound(round)

    /**
     * When the Hook Rule (no even bids) applies to the current round and every non-dealer
     * player has entered a bid, returns the single bid value (0..round) the dealer is
     * forbidden from choosing. Returns null if no restriction applies right now.
     */
    fun forbiddenDealerBid(): Int? {
        if (!forbidsEvenBidsNow) return null
        val dealer = dealerId ?: return null
        val nonDealers = players.filter { it.id != dealer }
        if (nonDealers.isEmpty() || nonDealers.any { bidOf(it.id) == null }) return null
        val otherSum = nonDealers.sumOf { bidOf(it.id) ?: 0 }
        val forbidden = round - otherSum
        return forbidden.takeIf { it in 0..round }
    }

    /** True if all bids are entered and their sum violates the active Hook Rule. */
    val hasEvenBidViolation: Boolean
        get() = forbidsEvenBidsNow && allBidsEntered && totalBids == round

    val canProceedToTricks: Boolean
        get() = !isFinished && allBidsEntered && !hasEvenBidViolation

    val canCommitRound: Boolean
        get() = !isFinished &&
            allBidsEntered &&
            !hasEvenBidViolation &&
            allTricksEntered &&
            totalTricks == round

    /**
     * When exactly one player is missing their tricks count and the remaining tricks
     * fall within 0..round, returns (player, remainingTricks) for one-tap auto-fill.
     */
    fun soleRemainingTricksPlayer(): Pair<WizardPlayer, Int>? {
        if (isFinished || phase != WizardRoundPhase.TRICKS) return null
        val missing = players.filter { tricksOf(it.id) == null }
        if (missing.size != 1) return null
        val rem = remainingTricks
        if (rem !in 0..round) return null
        return missing.first() to rem
    }

    val hasInProgressEntries: Boolean
        get() = currentEntries.values.any { !it.isEmpty }

    fun hasAnyScoredData(): Boolean =
        history.isNotEmpty() || currentEntries.values.any { it.isScored }

    fun hasAnyRecordedProgress(): Boolean = hasAnyScoredData()

    fun exactHitsCount(playerId: String): Int {
        val pastHits = history.count { it.entries[playerId]?.isExactHit == true }
        val currentHit = if (entryOf(playerId).isExactHit) 1 else 0
        return pastHits + currentHit
    }

    fun scoredRoundsCount(playerId: String): Int {
        val pastCount = history.count { it.entries[playerId]?.isScored == true }
        val currentCount = if (entryOf(playerId).isScored) 1 else 0
        return pastCount + currentCount
    }

    fun rankedPlayers(): List<WizardPlayer> =
        players.sortedWith(
            compareByDescending<WizardPlayer> { totalScore(it.id) }
                .thenBy { it.name.lowercase() }
        )

    fun rankOf(playerId: String): Int {
        val myScore = totalScore(playerId)
        return 1 + players.count { totalScore(it.id) > myScore }
    }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyScoredData()) return emptySet()
        val maxScore = players.maxOf { totalScore(it.id) }
        return players.filter { totalScore(it.id) == maxScore }.map { it.id }.toSet()
    }

    fun winners(): List<WizardPlayer> {
        if (!isFinished || players.isEmpty()) return emptyList()
        val maxScore = players.maxOf { totalScore(it.id) }
        return rankedPlayers().filter { totalScore(it.id) == maxScore }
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
                    WizardRoundRecord(
                        roundNumber = round,
                        dealerId = dealerId,
                        entries = players.associate { it.id to entryOf(it.id) },
                        deltas = players.associate { it.id to (roundScore(it.id) ?: 0) }
                    )
                )
            }
        }

        val finalScores = players.associate { it.id to totalScore(it.id) }
        val winnerIds = if (hasAnyScoredData()) {
            val maxScore = finalScores.values.maxOrNull() ?: 0
            players.filter { (finalScores[it.id] ?: 0) == maxScore }.map { it.id }
        } else {
            emptyList()
        }

        val roundSnapshots = allRecords.map { rec ->
            val tags = players.associate { p ->
                val entry = rec.entries[p.id]
                val list = buildList {
                    if (entry != null && entry.isScored) {
                        if (entry.isExactHit) {
                            add("exact")
                            if (entry.bid == 0) add("zero_hit")
                        } else {
                            add("miss")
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
            gameId = WizardController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeWizardHighlights(allRecords),
            isLive = isLive
        )
    }

    private fun computeWizardHighlights(records: List<WizardRoundRecord>): List<GameStatHighlight> {
        val scoredRecords = records.filter { rec ->
            rec.entries.values.any { it.isScored }
        }
        if (scoredRecords.isEmpty()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Oracle — highest exact-bid accuracy (across >= 2 scored rounds)
        if (scoredRecords.size >= 2) {
            val accuracyStats = players.mapNotNull { player ->
                val total = scoredRecords.count { it.entries[player.id]?.isScored == true }
                if (total == 0) return@mapNotNull null
                val hits = scoredRecords.count { it.entries[player.id]?.isExactHit == true }
                Triple(player, hits, total)
            }
            val topOracle = accuracyStats
                .filter { it.second > 0 }
                .maxWithOrNull(
                    compareBy<Triple<WizardPlayer, Int, Int>> { it.second.toDouble() / it.third.toDouble() }
                        .thenBy { it.second }
                )
            if (topOracle != null) {
                val pct = ((topOracle.second.toDouble() / topOracle.third.toDouble()) * 100.0).roundToInt()
                highlights += GameStatHighlight(
                    id = "wizard_oracle",
                    title = "Oracle",
                    playerName = topOracle.first.name,
                    detail = "$pct% exact bids (${topOracle.second}/${topOracle.third})",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        // 2. Crystal Ball — longest consecutive exact-bid streak (>= 3 rounds)
        if (scoredRecords.size >= 3) {
            var streakPlayer: WizardPlayer? = null
            var bestStreak = 0
            players.forEach { player ->
                var current = 0
                var maxForPlayer = 0
                scoredRecords.forEach { rec ->
                    if (rec.entries[player.id]?.isExactHit == true) {
                        current += 1
                        if (current > maxForPlayer) maxForPlayer = current
                    } else {
                        current = 0
                    }
                }
                if (maxForPlayer > bestStreak) {
                    bestStreak = maxForPlayer
                    streakPlayer = player
                }
            }
            if (streakPlayer != null && bestStreak >= 3) {
                highlights += GameStatHighlight(
                    id = "wizard_crystal_ball",
                    title = "Crystal Ball",
                    playerName = streakPlayer.name,
                    detail = "$bestStreak exact bids in a row",
                    tone = HighlightTone.PRIMARY
                )
            }
        }

        // 3. Boldest Call — highest single-round exact bid (>= 3 tricks)
        var boldPlayer: WizardPlayer? = null
        var boldBid = 0
        var boldScore = 0
        scoredRecords.forEach { rec ->
            players.forEach { player ->
                val entry = rec.entries[player.id]
                if (entry != null && entry.isExactHit) {
                    val b = entry.bid ?: 0
                    if (b > boldBid) {
                        boldBid = b
                        boldPlayer = player
                        boldScore = entry.calculateScore() ?: 0
                    }
                }
            }
        }
        if (boldPlayer != null && boldBid >= 3) {
            highlights += GameStatHighlight(
                id = "wizard_boldest_call",
                title = "Boldest Call",
                playerName = boldPlayer.name,
                detail = "Bid $boldBid, took $boldBid (+$boldScore)",
                tone = HighlightTone.TERTIARY
            )
        }

        // 4. Zero Hero — most exact 0-bid rounds (>= 2)
        val zeroHits = players.associateWith { player ->
            scoredRecords.count { rec ->
                val e = rec.entries[player.id]
                e != null && e.isExactHit && e.bid == 0
            }
        }
        val topZero = zeroHits.maxByOrNull { it.value }
        if (topZero != null && topZero.value >= 2) {
            highlights += GameStatHighlight(
                id = "wizard_zero_hero",
                title = "Zero Hero",
                playerName = topZero.key.name,
                detail = "${topZero.value} exact zero bids",
                tone = HighlightTone.SECONDARY
            )
        }

        // 5. Wild Guesser — most missed bids (>= 3)
        val missCounts = players.associateWith { player ->
            scoredRecords.count { rec ->
                val e = rec.entries[player.id]
                e != null && e.isScored && !e.isExactHit
            }
        }
        val topMiss = missCounts.maxByOrNull { it.value }
        if (topMiss != null && topMiss.value >= 3) {
            highlights += GameStatHighlight(
                id = "wizard_most_misses",
                title = "Wild Guesser",
                playerName = topMiss.key.name,
                detail = "${topMiss.value} missed bids",
                tone = HighlightTone.ERROR
            )
        }

        return highlights
    }

    fun recentRoundsForTv(limit: Int = 8): List<WizardTvRoundRow> {
        val completed = history.asReversed().map { record ->
            WizardTvRoundRow(
                roundNumber = record.roundNumber,
                entries = record.entries
            )
        }
        val liveOpen = !isFinished && players.any { !entryOf(it.id).isEmpty }
        val rows = if (liveOpen) {
            completed + WizardTvRoundRow(
                roundNumber = round,
                entries = players.associate { it.id to entryOf(it.id) }
            )
        } else {
            completed
        }
        return rows.takeLast(limit)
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
enum class WizardActionType {
    SET_BID,
    SET_TRICKS,
    SET_PHASE,
    NEXT_ROUND,
    PREVIOUS_ROUND,
    REMATCH
}

@Serializable
data class WizardRemoteAction(
    val type: WizardActionType,
    val playerId: String? = null,
    val value: Int? = null,
    val phase: WizardRoundPhase? = null
)

object WizardSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: WizardMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): WizardMatch? =
        runCatching { json.decodeFromString<WizardMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: WizardRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): WizardRemoteAction? =
        runCatching { json.decodeFromString<WizardRemoteAction>(actionJson) }.getOrNull()
}
