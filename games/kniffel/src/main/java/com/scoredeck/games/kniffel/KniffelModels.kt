package com.scoredeck.games.kniffel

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

@Serializable
data class KniffelPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): KniffelPlayer =
            KniffelPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

/**
 * The 13 boxes of the official Kniffel score pad (Schmidt Spiele).
 *
 * - Upper section: only dice showing [face] count (0–5 dice × face).
 * - Three/Four of a kind and Chance: sum of all five dice (5–30).
 * - Full House 25, Small Straight 30, Large Straight 40, Kniffel 50 are fixed values.
 * Any box may be scratched with 0.
 */
@Serializable
enum class KniffelCategory(
    val isUpper: Boolean,
    val face: Int = 0,
    val fixedPoints: Int? = null
) {
    ONES(isUpper = true, face = 1),
    TWOS(isUpper = true, face = 2),
    THREES(isUpper = true, face = 3),
    FOURS(isUpper = true, face = 4),
    FIVES(isUpper = true, face = 5),
    SIXES(isUpper = true, face = 6),
    THREE_OF_A_KIND(isUpper = false),
    FOUR_OF_A_KIND(isUpper = false),
    FULL_HOUSE(isUpper = false, fixedPoints = 25),
    SMALL_STRAIGHT(isUpper = false, fixedPoints = 30),
    LARGE_STRAIGHT(isUpper = false, fixedPoints = 40),
    KNIFFEL(isUpper = false, fixedPoints = 50),
    CHANCE(isUpper = false);

    val isSumOfAllDice: Boolean
        get() = !isUpper && fixedPoints == null

    /** Every value that may legally be written into this box (0 = scratched). */
    val allowedValues: List<Int>
        get() = when {
            isUpper -> (0..KniffelScoring.DICE_COUNT).map { it * face }
            fixedPoints != null -> listOf(0, fixedPoints)
            else -> listOf(0) + (KniffelScoring.MIN_DICE_SUM..KniffelScoring.MAX_DICE_SUM).toList()
        }

    fun isValid(points: Int): Boolean = points in allowedValues

    /** Points scored par for the upper bonus (three of this face). */
    val upperPar: Int
        get() = if (isUpper) face * 3 else 0

    companion object {
        val upper: List<KniffelCategory> = entries.filter { it.isUpper }
        val lower: List<KniffelCategory> = entries.filter { !it.isUpper }
    }
}

/**
 * Pure official Kniffel scoring rules.
 */
object KniffelScoring {
    const val DICE_COUNT = 5
    const val MIN_DICE_SUM = 5
    const val MAX_DICE_SUM = 30
    const val UPPER_BONUS_THRESHOLD = 63
    const val UPPER_BONUS_POINTS = 35
    const val EXTRA_KNIFFEL_POINTS = 50
    const val TOTAL_ROUNDS = 13

    /** At most 12 additional Kniffels fit into the 13 turns after the Kniffel box holds 50. */
    const val MAX_EXTRA_KNIFFELS = TOTAL_ROUNDS - 1

    fun upperBonus(upperSum: Int): Int =
        if (upperSum >= UPPER_BONUS_THRESHOLD) UPPER_BONUS_POINTS else 0

    /**
     * Scores five dice for [category] using the standard rules (no joker).
     * Returns 0 when the dice do not satisfy the category.
     */
    fun scoreDice(category: KniffelCategory, dice: List<Int>): Int {
        require(dice.size == DICE_COUNT && dice.all { it in 1..6 }) { "Expected five dice 1–6" }
        val counts = (1..6).associateWith { face -> dice.count { it == face } }
        val sum = dice.sum()
        val maxSame = counts.values.max()
        val distinct = dice.toSet()
        return when (category) {
            KniffelCategory.ONES,
            KniffelCategory.TWOS,
            KniffelCategory.THREES,
            KniffelCategory.FOURS,
            KniffelCategory.FIVES,
            KniffelCategory.SIXES -> (counts[category.face] ?: 0) * category.face

            KniffelCategory.THREE_OF_A_KIND -> if (maxSame >= 3) sum else 0
            KniffelCategory.FOUR_OF_A_KIND -> if (maxSame >= 4) sum else 0
            KniffelCategory.FULL_HOUSE -> {
                val groups = counts.values.filter { it > 0 }.sorted()
                if (groups == listOf(2, 3)) 25 else 0
            }

            KniffelCategory.SMALL_STRAIGHT -> {
                val runs = listOf(setOf(1, 2, 3, 4), setOf(2, 3, 4, 5), setOf(3, 4, 5, 6))
                if (runs.any { distinct.containsAll(it) }) 30 else 0
            }

            KniffelCategory.LARGE_STRAIGHT ->
                if (distinct == setOf(1, 2, 3, 4, 5) || distinct == setOf(2, 3, 4, 5, 6)) 40 else 0

            KniffelCategory.KNIFFEL -> if (maxSame == 5) 50 else 0
            KniffelCategory.CHANCE -> sum
        }
    }
}

/**
 * One player's column on the Kniffel score pad.
 *
 * [fillOrder] remembers the order the boxes were filled so each entry maps to a turn
 * (used for stats progression), and [extraKniffels] counts the +50 bonus Kniffels.
 */
@Serializable
data class KniffelSheet(
    val scores: Map<KniffelCategory, Int> = emptyMap(),
    val fillOrder: List<KniffelCategory> = emptyList(),
    val extraKniffels: Int = 0
) {
    val filledCount: Int
        get() = scores.size

    val isComplete: Boolean
        get() = scores.size >= KniffelCategory.entries.size

    val isEmpty: Boolean
        get() = scores.isEmpty() && extraKniffels == 0

    val upperSum: Int
        get() = KniffelCategory.upper.sumOf { scores[it] ?: 0 }

    val upperBonus: Int
        get() = KniffelScoring.upperBonus(upperSum)

    val upperTotal: Int
        get() = upperSum + upperBonus

    /** Points still missing for the upper bonus (0 once reached). */
    val upperBonusMissing: Int
        get() = (KniffelScoring.UPPER_BONUS_THRESHOLD - upperSum).coerceAtLeast(0)

    /** True when the bonus can no longer be reached with the remaining upper boxes. */
    val upperBonusLost: Boolean
        get() {
            if (upperBonus > 0) return false
            val remainingMax = KniffelCategory.upper
                .filter { it !in scores }
                .sumOf { it.face * KniffelScoring.DICE_COUNT }
            return upperSum + remainingMax < KniffelScoring.UPPER_BONUS_THRESHOLD
        }

    /** Upper points relative to "three of each" par for the boxes filled so far. */
    val upperParDelta: Int
        get() = KniffelCategory.upper
            .filter { it in scores }
            .sumOf { (scores[it] ?: 0) - it.upperPar }

    val extraKniffelPoints: Int
        get() = extraKniffels * KniffelScoring.EXTRA_KNIFFEL_POINTS

    val lowerSum: Int
        get() = KniffelCategory.lower.sumOf { scores[it] ?: 0 }

    val lowerTotal: Int
        get() = lowerSum + extraKniffelPoints

    val total: Int
        get() = upperTotal + lowerTotal

    val canAddExtraKniffel: Boolean
        get() = scores[KniffelCategory.KNIFFEL] == KniffelCategory.KNIFFEL.fixedPoints &&
            extraKniffels < KniffelScoring.MAX_EXTRA_KNIFFELS

    val scratchedCount: Int
        get() = scores.values.count { it == 0 }

    fun scoreOf(category: KniffelCategory): Int? = scores[category]

    fun withScore(category: KniffelCategory, points: Int): KniffelSheet {
        if (!category.isValid(points)) return this
        if (scores[category] == points) return this
        val order = if (category in scores) fillOrder else fillOrder + category
        val extras = if (category == KniffelCategory.KNIFFEL && points != category.fixedPoints) 0 else extraKniffels
        return copy(scores = scores + (category to points), fillOrder = order, extraKniffels = extras)
    }

    fun withoutScore(category: KniffelCategory): KniffelSheet {
        if (category !in scores) return this
        val extras = if (category == KniffelCategory.KNIFFEL) 0 else extraKniffels
        return copy(scores = scores - category, fillOrder = fillOrder - category, extraKniffels = extras)
    }

    fun withExtraKniffels(count: Int): KniffelSheet {
        val allowed = if (scores[KniffelCategory.KNIFFEL] == KniffelCategory.KNIFFEL.fixedPoints) {
            count.coerceIn(0, KniffelScoring.MAX_EXTRA_KNIFFELS)
        } else {
            0
        }
        return if (allowed == extraKniffels) this else copy(extraKniffels = allowed)
    }

    /**
     * Points gained per filled turn, in fill order. The upper bonus is credited to the turn that
     * crossed 63; extra Kniffel bonuses are credited to the most recent turn.
     */
    fun turnDeltas(): List<Int> {
        var runningUpper = 0
        var bonusAwarded = false
        val deltas = fillOrder.map { cat ->
            val pts = scores[cat] ?: 0
            var delta = pts
            if (cat.isUpper) {
                runningUpper += pts
                if (!bonusAwarded && runningUpper >= KniffelScoring.UPPER_BONUS_THRESHOLD) {
                    bonusAwarded = true
                    delta += KniffelScoring.UPPER_BONUS_POINTS
                }
            }
            delta
        }.toMutableList()
        if (extraKniffelPoints > 0) {
            if (deltas.isEmpty()) deltas += extraKniffelPoints else deltas[deltas.lastIndex] += extraKniffelPoints
        }
        return deltas
    }
}

@Serializable
data class KniffelCellRef(
    val playerId: String,
    val category: KniffelCategory? = null
)

/** Restores a player's whole column; sheets are tiny, so this keeps undo exact. */
@Serializable
data class KniffelUndoOp(
    val playerId: String,
    val previousSheet: KniffelSheet
)

@Serializable
data class KniffelMatch(
    val groupName: String,
    val players: List<KniffelPlayer>,
    val sheets: Map<String, KniffelSheet>,
    val undoStack: List<KniffelUndoOp> = emptyList(),
    val lastEdit: KniffelCellRef? = null
) {
    fun sheetOf(playerId: String): KniffelSheet = sheets[playerId] ?: KniffelSheet()

    fun totalScore(playerId: String): Int = sheetOf(playerId).total

    private val minFilled: Int
        get() = players.minOfOrNull { sheetOf(it.id).filledCount } ?: 0

    val isFinished: Boolean
        get() = players.isNotEmpty() && players.all { sheetOf(it.id).isComplete }

    /** Turn number everyone is currently on (1–13). */
    val round: Int
        get() = (minFilled + 1).coerceAtMost(KniffelScoring.TOTAL_ROUNDS)

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    /** First player in seat order who still has to fill a box this turn. */
    val activePlayerId: String?
        get() = if (isFinished) {
            null
        } else {
            val min = minFilled
            players.firstOrNull { sheetOf(it.id).filledCount == min }?.id
        }

    fun hasAnyRecordedProgress(): Boolean =
        players.any { !sheetOf(it.id).isEmpty }

    /** Points the player wrote down in the given turn (null when not yet filled). */
    fun turnPoints(playerId: String, turn: Int): Int? {
        val sheet = sheetOf(playerId)
        val cat = sheet.fillOrder.getOrNull(turn - 1) ?: return null
        return sheet.scores[cat]
    }

    fun rankedPlayers(): List<KniffelPlayer> =
        players.sortedWith(
            compareByDescending<KniffelPlayer> { totalScore(it.id) }
                .thenBy { it.name.lowercase() }
        )

    fun rankOf(playerId: String): Int {
        val mine = totalScore(playerId)
        return 1 + players.count { totalScore(it.id) > mine }
    }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyRecordedProgress()) return emptySet()
        val max = players.maxOf { totalScore(it.id) }
        return players.filter { totalScore(it.id) == max }.map { it.id }.toSet()
    }

    fun winners(): List<KniffelPlayer> {
        if (!isFinished) return emptyList()
        val ids = leaderIds()
        return rankedPlayers().filter { it.id in ids }
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        val turn = round
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = turn,
            targetScore = null,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = if (isFinished) null else turnPoints(player.id, turn),
                    isLeader = player.id in leaders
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
        if (!isLive && !hasAnyRecordedProgress()) return null

        val deltasByPlayer = players.associate { it.id to sheetOf(it.id).turnDeltas() }
        val roundCount = deltasByPlayer.values.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1

        val rounds = (1..roundCount).map { turn ->
            val deltas = players.associate { p -> p.id to (deltasByPlayer[p.id]?.getOrNull(turn - 1) ?: 0) }
            val tags = players.associate { p ->
                val sheet = sheetOf(p.id)
                val cat = sheet.fillOrder.getOrNull(turn - 1)
                val list = buildList {
                    if (cat != null) {
                        val pts = sheet.scores[cat] ?: 0
                        if (cat == KniffelCategory.KNIFFEL && pts > 0) add("kniffel")
                        if (pts == 0) add("scratch")
                        if (cat.isUpper && (deltasByPlayer[p.id]?.getOrNull(turn - 1) ?: 0) > pts) add("upper_bonus")
                    }
                }
                p.id to list
            }.filterValues { it.isNotEmpty() }
            MatchRoundSnapshot(roundNumber = turn, deltas = deltas, tags = tags)
        }

        return CompletedMatchRecord(
            gameId = KniffelController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = rounds,
            finalScores = players.associate { it.id to totalScore(it.id) },
            winnerIds = if (hasAnyRecordedProgress()) leaderIds().toList() else emptyList(),
            extraHighlights = computeHighlights(),
            isLive = isLive
        )
    }

    private fun computeHighlights(): List<GameStatHighlight> {
        if (!hasAnyRecordedProgress()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Kniffel King — most Kniffels (box + extra bonus Kniffels)
        val kniffelCounts = players.associateWith { p ->
            val sheet = sheetOf(p.id)
            val base = if (sheet.scores[KniffelCategory.KNIFFEL] == 50) 1 else 0
            base + sheet.extraKniffels
        }
        val topKniffel = kniffelCounts.maxByOrNull { it.value }
        if (topKniffel != null && topKniffel.value > 0) {
            val n = topKniffel.value
            highlights += GameStatHighlight(
                id = "kniffel_king",
                title = "Kniffel King",
                playerName = topKniffel.key.name,
                detail = if (n == 1) "1 Kniffel (+50 pts)" else "$n Kniffels (+${n * 50} pts)",
                tone = HighlightTone.PRIMARY
            )
        }

        // 2. Upper Hand — best upper section with the 35-point bonus
        val topUpper = players.maxByOrNull { sheetOf(it.id).upperSum }
        if (topUpper != null) {
            val sheet = sheetOf(topUpper.id)
            if (sheet.upperBonus > 0) {
                highlights += GameStatHighlight(
                    id = "kniffel_upper_hand",
                    title = "Upper Hand",
                    playerName = topUpper.name,
                    detail = "${sheet.upperSum} upper pts (+${KniffelScoring.UPPER_BONUS_POINTS} bonus)",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        // 3. Clean Sheet — completed every box without scratching
        if (isFinished) {
            players.filter { sheetOf(it.id).scratchedCount == 0 }.forEach { p ->
                highlights += GameStatHighlight(
                    id = "kniffel_clean_sheet_${p.id}",
                    title = "Clean Sheet",
                    playerName = p.name,
                    detail = "No box scratched",
                    tone = HighlightTone.TERTIARY
                )
            }
        }

        // 4. Unlucky Roller — most scratched boxes (>= 3)
        val topScratch = players.maxByOrNull { sheetOf(it.id).scratchedCount }
        if (topScratch != null) {
            val count = sheetOf(topScratch.id).scratchedCount
            if (count >= 3) {
                highlights += GameStatHighlight(
                    id = "kniffel_unlucky",
                    title = "Unlucky Roller",
                    playerName = topScratch.name,
                    detail = "$count boxes scratched",
                    tone = HighlightTone.ERROR
                )
            }
        }

        return highlights
    }
}

@Serializable
enum class KniffelActionType {
    SET_SCORE,
    CLEAR_SCORE,
    SET_EXTRA_KNIFFELS,
    UNDO,
    REMATCH
}

@Serializable
data class KniffelRemoteAction(
    val type: KniffelActionType,
    val playerId: String? = null,
    val category: KniffelCategory? = null,
    val value: Int = 0
)

object KniffelSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: KniffelMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): KniffelMatch? =
        runCatching { json.decodeFromString<KniffelMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: KniffelRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): KniffelRemoteAction? =
        runCatching { json.decodeFromString<KniffelRemoteAction>(actionJson) }.getOrNull()
}
