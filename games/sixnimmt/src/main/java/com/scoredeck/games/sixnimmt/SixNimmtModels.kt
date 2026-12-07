package com.scoredeck.games.sixnimmt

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

/**
 * Pure Kotlin reference rules for 6 nimmt! (Wolfgang Kramer / AMIGO).
 */
object SixNimmtRules {
    const val MIN_CARD_NUMBER = 1
    const val MAX_CARD_NUMBER = 104
    const val CARDS_PER_HAND = 10
    const val STARTING_ROWS = 4
    const val OFFICIAL_LIMIT = 66

    /** The five bullhead penalty tiers present across the 104-card 6 nimmt! deck. */
    val BULLHEAD_TIERS: List<Int> = listOf(1, 2, 3, 5, 7)

    /**
     * Returns the official bullhead (Hornochsen) penalty count for any card numbered 1..104:
     * - Card 55 -> 7 bullheads
     * - Other multiples of 11 (11, 22, 33, 44, 66, 77, 88, 99) -> 5 bullheads
     * - Multiples of 10 (10, 20, ..., 100) -> 3 bullheads
     * - Other multiples of 5 (5, 15, 25, 35, 45, 65, 75, 85, 95) -> 2 bullheads
     * - All other cards -> 1 bullhead
     * Returns 0 for out-of-range card numbers.
     */
    fun bullheadsForCard(cardNumber: Int): Int {
        if (cardNumber !in MIN_CARD_NUMBER..MAX_CARD_NUMBER) return 0
        return when {
            cardNumber == 55 -> 7
            cardNumber % 11 == 0 -> 5
            cardNumber % 10 == 0 -> 3
            cardNumber % 5 == 0 -> 2
            else -> 1
        }
    }

    /**
     * Official Profi / Tactics variant deck size: uses cards `1..(players * 10 + 4)`, capped at 104.
     */
    fun tacticsMaxCard(playerCount: Int): Int {
        val count = playerCount.coerceAtLeast(SixNimmtController.MIN_PLAYERS)
        return (count * CARDS_PER_HAND + STARTING_ROWS).coerceAtMost(MAX_CARD_NUMBER)
    }

    /** Total bullheads contained in cards `1..maxCard`. Classic 104-card deck has 171 bullheads. */
    fun totalBullheadsInDeck(maxCard: Int = MAX_CARD_NUMBER): Int =
        (MIN_CARD_NUMBER..maxCard.coerceIn(MIN_CARD_NUMBER, MAX_CARD_NUMBER))
            .sumOf(::bullheadsForCard)
}

@Serializable
data class SixNimmtPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): SixNimmtPlayer =
            SixNimmtPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
enum class SixNimmtVariant {
    /** Classic 6 nimmt!: full 1–104 deck, fewest bullheads wins once a player hits the limit (66). */
    CLASSIC,

    /** Official Tactics / Profi variant: uses only cards 1..(players × 10 + 4) so every card is known. */
    TACTICS;

    val isTactics: Boolean
        get() = this == TACTICS
}

/**
 * Per-player bullhead entry for the current round.
 *
 * Supports both direct numeric entry / quick increments ([manualScore]) and card-by-card
 * bullhead tallying ([bullheadCards] with values in {1, 2, 3, 5, 7}), plus one-tap
 * [isCleanZero] for surviving a round without taking any bullheads.
 */
@Serializable
data class SixNimmtRoundEntry(
    val manualScore: Int? = null,
    val bullheadCards: List<Int> = emptyList(),
    val isCleanZero: Boolean = false
) {
    val isEntered: Boolean
        get() = manualScore != null || bullheadCards.isNotEmpty() || isCleanZero

    val isEmpty: Boolean
        get() = !isEntered

    val isCardTally: Boolean
        get() = manualScore == null && (bullheadCards.isNotEmpty() || isCleanZero)

    val caughtCard55: Boolean
        get() = bullheadCards.contains(7)

    fun bullheads(): Int = (manualScore ?: bullheadCards.sum()).coerceAtLeast(0)

    fun cardCount(): Int = bullheadCards.size

    fun countOfTier(tier: Int): Int = bullheadCards.count { it == tier }

    fun breakdownText(): String? {
        if (!isEntered) return null
        if (manualScore != null) return null
        if (bullheadCards.isEmpty()) return if (isCleanZero) "0" else null

        val parts = SixNimmtRules.BULLHEAD_TIERS.mapNotNull { tier ->
            val count = countOfTier(tier)
            if (count > 0) "${count}×${tier}" else null
        }
        return if (parts.isEmpty()) {
            null
        } else {
            "${parts.joinToString(" + ")} = ${bullheads()}"
        }
    }
}

@Serializable
data class SixNimmtRoundRecord(
    val roundNumber: Int,
    val deltas: Map<String, Int>,
    val entries: Map<String, SixNimmtRoundEntry> = emptyMap()
)

/** Round snapshot rendered on TV / Cast: live entries, or the last completed round while the new round is blank. */
data class SixNimmtTvRound(
    val roundNumber: Int,
    val roundBullheads: Map<String, Int>,
    val totals: Map<String, Int>,
    val enteredIds: Set<String>,
    val caught55Ids: Set<String>
)

@Serializable
data class SixNimmtMatch(
    val groupName: String,
    val targetScore: Int? = SixNimmtController.DEFAULT_TARGET_SCORE,
    val variant: SixNimmtVariant = SixNimmtVariant.CLASSIC,
    val players: List<SixNimmtPlayer>,
    val previousScores: Map<String, Int>,
    val currentEntries: Map<String, SixNimmtRoundEntry>,
    val round: Int = 1,
    val history: List<SixNimmtRoundRecord> = emptyList()
) {
    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    val hasInProgressEntries: Boolean
        get() = currentEntries.values.any { it.isEntered }

    val deckMaxCard: Int
        get() = if (variant.isTactics) {
            SixNimmtRules.tacticsMaxCard(players.size)
        } else {
            SixNimmtRules.MAX_CARD_NUMBER
        }

    fun entryOf(playerId: String): SixNimmtRoundEntry =
        currentEntries[playerId] ?: SixNimmtRoundEntry()

    fun playersMissingRoundEntry(): List<SixNimmtPlayer> =
        players.filter { !entryOf(it.id).isEntered }

    fun roundBullheads(playerId: String): Int =
        entryOf(playerId).bullheads()

    fun totalScore(playerId: String): Int =
        (previousScores[playerId] ?: 0) + roundBullheads(playerId)

    fun roundBullheadSum(): Int =
        players.sumOf { roundBullheads(it.id) }

    fun isOverLimit(playerId: String): Boolean {
        val target = targetScore ?: return false
        return target > 0 && totalScore(playerId) >= target
    }

    /** Ranked fewest bullheads first (6 nimmt!: lowest score wins). */
    fun rankedPlayers(): List<SixNimmtPlayer> =
        players.sortedWith(
            compareBy<SixNimmtPlayer> { totalScore(it.id) }
                .thenBy { it.name.lowercase() }
        )

    /** Stable ordering during a round (sorted by committed previous bullheads ascending). */
    fun displayOrderedPlayers(): List<SixNimmtPlayer> =
        players.sortedWith(
            compareBy<SixNimmtPlayer> { previousScores[it.id] ?: 0 }
                .thenBy { players.indexOf(it) }
        )

    /** Standard competition rank (1 = fewest bullheads; ties share rank). */
    fun rankOf(playerId: String): Int {
        val myScore = totalScore(playerId)
        return 1 + players.count { totalScore(it.id) < myScore }
    }

    fun hasAnyRecordedProgress(): Boolean =
        history.isNotEmpty() || currentEntries.values.any { it.isEntered } || previousScores.values.any { it != 0 }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyRecordedProgress()) return emptySet()
        val eligible = if (history.isEmpty()) {
            players.filter { entryOf(it.id).isEntered }
        } else {
            players
        }
        if (eligible.isEmpty()) return emptySet()
        val best = eligible.minOf { totalScore(it.id) }
        return eligible.filter { totalScore(it.id) == best }.map { it.id }.toSet()
    }

    /**
     * Returns the round number in which the bullhead limit ([targetScore]) was reached,
     * or null if the match is still ongoing.
     *
     * Waits until either a committed round reached the limit (while the next round is blank)
     * or every player has entered a score for the current round.
     */
    fun targetReachedRound(): Int? {
        val target = targetScore ?: return null
        if (target <= 0 || players.isEmpty()) return null
        if (history.isNotEmpty() && !hasInProgressEntries) {
            if (players.any { (previousScores[it.id] ?: 0) >= target }) {
                return history.first().roundNumber
            }
        }
        if (players.all { entryOf(it.id).isEntered }) {
            if (players.any { totalScore(it.id) >= target }) {
                return round
            }
        }
        return null
    }

    /** Returns all winning player(s) with the fewest cumulative bullheads once the limit is reached. */
    fun winners(): List<SixNimmtPlayer> {
        if (targetReachedRound() == null || players.isEmpty()) return emptyList()
        val best = players.minOf { totalScore(it.id) }
        return rankedPlayers().filter { totalScore(it.id) == best }
    }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val completedRounds = history.sortedBy { it.roundNumber }
        val includeCurrentRound = currentEntries.values.any { it.isEntered } || completedRounds.isEmpty()

        val currentRoundRecord = if (includeCurrentRound) {
            SixNimmtRoundRecord(
                roundNumber = round,
                deltas = players.associate { it.id to roundBullheads(it.id) },
                entries = players.associate { it.id to entryOf(it.id) }
            )
        } else {
            null
        }

        val allRecords = buildList {
            addAll(completedRounds)
            if (currentRoundRecord != null) add(currentRoundRecord)
        }

        val finalScores = players.associate { p ->
            val prev = previousScores[p.id] ?: 0
            val cur = currentRoundRecord?.deltas?.get(p.id) ?: 0
            p.id to (prev + cur)
        }

        val winnerIds = if (hasAnyRecordedProgress()) {
            val minScore = finalScores.values.minOrNull() ?: 0
            players.filter { (finalScores[it.id] ?: 0) == minScore }.map { it.id }
        } else {
            emptyList()
        }

        val roundSnapshots = allRecords.map { rec ->
            val tags = players.associate { p ->
                val delta = rec.deltas[p.id] ?: 0
                val entry = rec.entries[p.id]
                val list = buildList {
                    if (delta == 0) add("clean")
                    if (delta >= 15) add("heavy")
                    if (entry?.caughtCard55 == true) add("card55")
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
            gameId = SixNimmtController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = targetScore,
            lowestScoreWins = true,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeSixNimmtHighlights(allRecords),
            isLive = isLive
        )
    }

    private fun computeSixNimmtHighlights(records: List<SixNimmtRoundRecord>): List<GameStatHighlight> {
        if (records.isEmpty()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Untouched (most 0-bullhead rounds)
        val cleanCounts = players.associateWith { p ->
            records.count { rec ->
                val entry = rec.entries[p.id]
                val entered = entry == null || entry.isEntered
                entered && (rec.deltas[p.id] ?: 0) == 0
            }
        }
        val topClean = cleanCounts.maxByOrNull { it.value }
        if (topClean != null && topClean.value >= 1) {
            val plural = if (topClean.value == 1) "round" else "rounds"
            highlights += GameStatHighlight(
                id = "sixnimmt_clean_rounds",
                title = "Untouched",
                playerName = topClean.key.name,
                detail = "${topClean.value} zero-bullhead $plural",
                tone = HighlightTone.SECONDARY
            )
        }

        // 2. Bull Magnet (heaviest single-round haul)
        var maxDelta = 0
        var maxPlayer: SixNimmtPlayer? = null
        var maxRoundNum = 0
        for (rec in records) {
            for (p in players) {
                val delta = rec.deltas[p.id] ?: 0
                if (delta > maxDelta) {
                    maxDelta = delta
                    maxPlayer = p
                    maxRoundNum = rec.roundNumber
                }
            }
        }
        if (maxPlayer != null && maxDelta >= 10) {
            highlights += GameStatHighlight(
                id = "sixnimmt_heavy_round",
                title = "Bull Magnet",
                playerName = maxPlayer.name,
                detail = "+$maxDelta bullheads in round $maxRoundNum",
                tone = HighlightTone.ERROR
            )
        }

        // 3. Caught 55! (took the 7-bullhead card 55 via card tally)
        val card55Counts = players.associateWith { p ->
            records.sumOf { rec -> rec.entries[p.id]?.countOfTier(7) ?: 0 }
        }
        val top55 = card55Counts.maxByOrNull { it.value }
        if (top55 != null && top55.value > 0) {
            val times = if (top55.value == 1) "1 time" else "${top55.value} times"
            highlights += GameStatHighlight(
                id = "sixnimmt_caught_55",
                title = "Caught 55!",
                playerName = top55.key.name,
                detail = "Took the 7-bullhead card $times",
                tone = HighlightTone.TERTIARY
            )
        }

        // 4. Cool Head (lowest average bullheads per round over 2+ rounds)
        if (records.size >= 2) {
            val bestAvgPlayer = players.minByOrNull { p ->
                records.sumOf { it.deltas[p.id] ?: 0 }
            }
            if (bestAvgPlayer != null) {
                val sum = records.sumOf { it.deltas[bestAvgPlayer.id] ?: 0 }
                val avg = sum.toDouble() / records.size.toDouble()
                val avgText = if (sum % records.size == 0) {
                    "${sum / records.size}"
                } else {
                    String.format(java.util.Locale.US, "%.1f", avg)
                }
                highlights += GameStatHighlight(
                    id = "sixnimmt_cool_head",
                    title = "Cool Head",
                    playerName = bestAvgPlayer.name,
                    detail = "$avgText bullheads/round avg",
                    tone = HighlightTone.PRIMARY
                )
            }
        }

        return highlights
    }

    fun tvRound(): SixNimmtTvRound {
        val hasLive = currentEntries.values.any { it.isEntered }
        if (hasLive || history.isEmpty()) {
            return SixNimmtTvRound(
                roundNumber = round,
                roundBullheads = players.associate { it.id to roundBullheads(it.id) },
                totals = players.associate { it.id to totalScore(it.id) },
                enteredIds = players.filter { entryOf(it.id).isEntered }.map { it.id }.toSet(),
                caught55Ids = players.filter { entryOf(it.id).caughtCard55 }.map { it.id }.toSet()
            )
        }
        val last = history.first()
        return SixNimmtTvRound(
            roundNumber = last.roundNumber,
            roundBullheads = players.associate { it.id to (last.deltas[it.id] ?: 0) },
            totals = players.associate { it.id to (previousScores[it.id] ?: 0) },
            enteredIds = players.map { it.id }.toSet(),
            caught55Ids = players.filter { last.entries[it.id]?.caughtCard55 == true }.map { it.id }.toSet()
        )
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = round,
            targetScore = targetScore,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = if (entryOf(player.id).isEntered) roundBullheads(player.id) else null,
                    isLeader = player.id in leaders
                )
            }
        )
    }
}

@Serializable
enum class SixNimmtActionType {
    SET_MANUAL_SCORE,
    ADJUST_MANUAL_DELTA,
    ADD_BULLHEAD_CARD,
    REMOVE_LAST_CARD,
    REMOVE_CARD_TIER,
    MARK_CLEAN_ZERO,
    CLEAR_ENTRY,
    PREVIOUS_ROUND,
    NEXT_ROUND,
    REMATCH
}

@Serializable
data class SixNimmtRemoteAction(
    val type: SixNimmtActionType,
    val playerId: String? = null,
    val value: Int? = null
)

object SixNimmtSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: SixNimmtMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): SixNimmtMatch? =
        runCatching { json.decodeFromString<SixNimmtMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: SixNimmtRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): SixNimmtRemoteAction? =
        runCatching { json.decodeFromString<SixNimmtRemoteAction>(actionJson) }.getOrNull()
}
