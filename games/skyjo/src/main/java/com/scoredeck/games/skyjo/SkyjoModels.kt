package com.scoredeck.games.skyjo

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
data class SkyjoPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): SkyjoPlayer =
            SkyjoPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
enum class SkyjoVariant {
    /** Classic Skyjo: cards -2..12, lowest score wins, first to target ends game. */
    CLASSIC,

    /** Skyjo Action: adds Star Line bonuses (3★ = -10, 4★ = -15). */
    ACTION;

    val hasActionBonuses: Boolean
        get() = this == ACTION
}

/**
 * Per-player score entry for the current round.
 *
 * Supports both direct numeric entry ([manualScore]) and card-by-card tallying
 * ([cards], optional Action [starLines3]/[starLines4], or explicit [isClearedZero]).
 */
@Serializable
data class SkyjoRoundEntry(
    val manualScore: Int? = null,
    val cards: List<Int> = emptyList(),
    val starLines3: Int = 0,
    val starLines4: Int = 0,
    val isClearedZero: Boolean = false
) {
    val isEntered: Boolean
        get() = manualScore != null ||
            cards.isNotEmpty() ||
            starLines3 > 0 ||
            starLines4 > 0 ||
            isClearedZero

    val isEmpty: Boolean
        get() = !isEntered

    val isCardTally: Boolean
        get() = manualScore == null && (cards.isNotEmpty() || starLines3 > 0 || starLines4 > 0 || isClearedZero)

    fun starLineBonus(variant: SkyjoVariant = SkyjoVariant.CLASSIC): Int =
        if (variant.hasActionBonuses) {
            -(starLines3 * SkyjoController.STAR_LINE_3_BONUS + starLines4 * SkyjoController.STAR_LINE_4_BONUS)
        } else {
            0
        }

    fun rawScore(variant: SkyjoVariant = SkyjoVariant.CLASSIC): Int =
        manualScore ?: (cards.sum() + starLineBonus(variant))

    fun cardCount(): Int = cards.size

    fun countOfCard(value: Int): Int = cards.count { it == value }

    fun breakdownText(
        variant: SkyjoVariant = SkyjoVariant.CLASSIC,
        doubled: Boolean = false
    ): String? {
        if (!isEntered) return null
        val raw = rawScore(variant)
        val finalScore = if (doubled) raw * 2 else raw

        if (manualScore != null) {
            return if (doubled) "$raw × 2 = $finalScore" else null
        }

        val parts = mutableListOf<String>()
        if (cards.isNotEmpty()) {
            parts += cards.joinToString(" + ") { if (it < 0) "($it)" else it.toString() }
        }
        if (variant.hasActionBonuses) {
            repeat(starLines3) { parts += "-10 (3★)" }
            repeat(starLines4) { parts += "-15 (4★)" }
        }
        if (parts.isEmpty()) {
            return if (isClearedZero) "0" else null
        }
        return if (doubled) {
            "(${parts.joinToString(" ")}) × 2 = $finalScore"
        } else if (parts.size > 1 || starLines3 > 0 || starLines4 > 0) {
            "${parts.joinToString(" ")} = $raw"
        } else {
            null
        }
    }
}

@Serializable
data class SkyjoRoundRecord(
    val roundNumber: Int,
    val rawScores: Map<String, Int>,
    val deltas: Map<String, Int>,
    val finisherId: String? = null,
    val doubledPlayerId: String? = null,
    val entries: Map<String, SkyjoRoundEntry> = emptyMap()
)

/** Round snapshot rendered on TV / Cast: live entries, or the last booked round while the new round is blank. */
data class SkyjoTvRound(
    val roundNumber: Int,
    val rawScores: Map<String, Int>,
    val roundPoints: Map<String, Int>,
    val totals: Map<String, Int>,
    val finisherId: String?,
    val doubledPlayerId: String?,
    val enteredIds: Set<String>
)

@Serializable
data class SkyjoMatch(
    val groupName: String,
    val targetScore: Int? = SkyjoController.DEFAULT_TARGET_SCORE,
    val variant: SkyjoVariant = SkyjoVariant.CLASSIC,
    /** Official Magilano Skyjo rule: finisher must have the strictly lowest score; ties still double positive points. */
    val doubleOnTie: Boolean = true,
    val players: List<SkyjoPlayer>,
    val previousScores: Map<String, Int>,
    val currentEntries: Map<String, SkyjoRoundEntry>,
    val currentFinisherId: String? = null,
    val round: Int = 1,
    val history: List<SkyjoRoundRecord> = emptyList()
) {
    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    val hasInProgressEntries: Boolean
        get() = currentEntries.values.any { it.isEntered } || currentFinisherId != null

    fun entryOf(playerId: String): SkyjoRoundEntry =
        currentEntries[playerId] ?: SkyjoRoundEntry()

    fun playersMissingRoundEntry(): List<SkyjoPlayer> =
        players.filter { !entryOf(it.id).isEntered }

    fun rawRoundScore(playerId: String): Int =
        entryOf(playerId).rawScore(variant)

    /**
     * Official Skyjo doubling penalty:
     * - Applies ONLY to [currentFinisherId].
     * - Applies ONLY when the finisher's raw round score is strictly positive (> 0).
     *   Zero and negative scores are never doubled.
     * - Applies when another player has a lower (or equal, when [doubleOnTie] is true) raw score.
     * - During live entry ([treatUnenteredAsZero] = false), compares only against other players who
     *   have already entered a score so blank opponents don't trigger false doubling previews.
     */
    fun isDoubledInCurrentRound(
        playerId: String,
        treatUnenteredAsZero: Boolean = false
    ): Boolean {
        if (playerId != currentFinisherId) return false
        val finisherEntry = entryOf(playerId)
        if (!finisherEntry.isEntered && !treatUnenteredAsZero) return false
        val finisherRaw = finisherEntry.rawScore(variant)
        if (finisherRaw <= 0) return false

        val otherRaws = players
            .filter { it.id != playerId }
            .mapNotNull { other ->
                val e = entryOf(other.id)
                when {
                    e.isEntered -> e.rawScore(variant)
                    treatUnenteredAsZero -> 0
                    else -> null
                }
            }
        if (otherRaws.isEmpty()) return false
        return if (doubleOnTie) {
            otherRaws.any { it <= finisherRaw }
        } else {
            otherRaws.any { it < finisherRaw }
        }
    }

    /**
     * True when the finisher is not strictly lowest (so would normally double) but is protected
     * because their round score is 0 or negative.
     */
    fun isProtectedFromDoubling(playerId: String): Boolean {
        if (playerId != currentFinisherId) return false
        val finisherEntry = entryOf(playerId)
        if (!finisherEntry.isEntered) return false
        val finisherRaw = finisherEntry.rawScore(variant)
        if (finisherRaw > 0) return false
        val otherRaws = players
            .filter { it.id != playerId && entryOf(it.id).isEntered }
            .map { entryOf(it.id).rawScore(variant) }
        if (otherRaws.isEmpty()) return false
        return if (doubleOnTie) {
            otherRaws.any { it <= finisherRaw }
        } else {
            otherRaws.any { it < finisherRaw }
        }
    }

    fun roundScore(playerId: String, treatUnenteredAsZero: Boolean = false): Int {
        val raw = rawRoundScore(playerId)
        return if (isDoubledInCurrentRound(playerId, treatUnenteredAsZero)) raw * 2 else raw
    }

    fun totalScore(playerId: String): Int =
        (previousScores[playerId] ?: 0) + roundScore(playerId)

    /** Ranked lowest total score first (Skyjo: lowest score wins). */
    fun rankedPlayers(): List<SkyjoPlayer> =
        players.sortedWith(
            compareBy<SkyjoPlayer> { totalScore(it.id) }
                .thenBy { it.name.lowercase() }
        )

    /** Stable ordering during a round (sorted by committed previous scores ascending). */
    fun displayOrderedPlayers(): List<SkyjoPlayer> =
        players.sortedWith(
            compareBy<SkyjoPlayer> { previousScores[it.id] ?: 0 }
                .thenBy { players.indexOf(it) }
        )

    /** Standard competition rank (1 = lowest total score; ties share rank). */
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
     * Returns the round number in which the end threshold ([targetScore]) was reached, or null
     * if the match is still ongoing.
     *
     * Waits until either a committed round reached the threshold (and the next round is still empty)
     * or every player has entered a score for the current round.
     */
    fun targetReachedRound(): Int? {
        val target = targetScore ?: return null
        if (players.isEmpty()) return null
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

    /** Returns all winning player(s) with the lowest cumulative score once the game threshold is reached. */
    fun winners(): List<SkyjoPlayer> {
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
        val treatUnenteredAsZero = !isLive

        val currentRoundRecord = if (includeCurrentRound) {
            val raws = players.associate { it.id to rawRoundScore(it.id) }
            val deltas = players.associate { it.id to roundScore(it.id, treatUnenteredAsZero) }
            val doubledId = currentFinisherId?.takeIf {
                isDoubledInCurrentRound(it, treatUnenteredAsZero)
            }
            SkyjoRoundRecord(
                roundNumber = round,
                rawScores = raws,
                deltas = deltas,
                finisherId = currentFinisherId,
                doubledPlayerId = doubledId,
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
                val list = buildList {
                    if (rec.finisherId == p.id) add("finisher")
                    if (rec.doubledPlayerId == p.id) add("doubled")
                    if (delta < 0) add("negative")
                    if (delta == 0) add("zero")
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
            gameId = SkyjoController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = targetScore,
            lowestScoreWins = true,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeSkyjoHighlights(allRecords),
            isLive = isLive
        )
    }

    private fun computeSkyjoHighlights(records: List<SkyjoRoundRecord>): List<GameStatHighlight> {
        if (records.isEmpty()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Sub-Zero Hero (lowest negative round or most negative rounds)
        val negCounts = players.associateWith { p ->
            records.count { (it.deltas[p.id] ?: 0) < 0 }
        }
        val topNeg = negCounts.maxByOrNull { it.value }
        if (topNeg != null && topNeg.value > 0) {
            val lowestNeg = records.minOf { it.deltas[topNeg.key.id] ?: 0 }
            val plural = if (topNeg.value == 1) "round" else "rounds"
            highlights += GameStatHighlight(
                id = "skyjo_sub_zero",
                title = "Sub-Zero",
                playerName = topNeg.key.name,
                detail = "${topNeg.value} negative $plural (best $lowestNeg)",
                tone = HighlightTone.SECONDARY
            )
        }

        // 2. Clean Finisher (most rounds ended without getting doubled)
        val cleanFinishes = players.associateWith { p ->
            records.count { it.finisherId == p.id && it.doubledPlayerId != p.id }
        }
        val topClean = cleanFinishes.maxByOrNull { it.value }
        if (topClean != null && topClean.value >= 2) {
            highlights += GameStatHighlight(
                id = "skyjo_clean_finisher",
                title = "Clean Closer",
                playerName = topClean.key.name,
                detail = "Ended ${topClean.value} rounds safely",
                tone = HighlightTone.PRIMARY
            )
        }

        // 3. Doubled! (caught by the ×2 penalty)
        val doubledCounts = players.associateWith { p ->
            records.count { it.doubledPlayerId == p.id }
        }
        val topDoubled = doubledCounts.maxByOrNull { it.value }
        if (topDoubled != null && topDoubled.value > 0) {
            val extraPenalty = records
                .filter { it.doubledPlayerId == topDoubled.key.id }
                .sumOf { (it.deltas[topDoubled.key.id] ?: 0) - (it.rawScores[topDoubled.key.id] ?: 0) }
            val times = if (topDoubled.value == 1) "1 time" else "${topDoubled.value} times"
            highlights += GameStatHighlight(
                id = "skyjo_doubled",
                title = "Doubled ×2",
                playerName = topDoubled.key.name,
                detail = "Doubled $times (+$extraPenalty extra)",
                tone = HighlightTone.ERROR
            )
        }

        // 4. Ice Cold (multiple 0-point rounds)
        val zeroCounts = players.associateWith { p ->
            records.count { (it.deltas[p.id] ?: Int.MAX_VALUE) == 0 }
        }
        val topZero = zeroCounts.maxByOrNull { it.value }
        if (topZero != null && topZero.value >= 2) {
            highlights += GameStatHighlight(
                id = "skyjo_zero_rounds",
                title = "Zero Hero",
                playerName = topZero.key.name,
                detail = "${topZero.value} zero-point rounds",
                tone = HighlightTone.TERTIARY
            )
        }

        return highlights
    }

    fun tvRound(): SkyjoTvRound {
        val hasLive = currentEntries.values.any { it.isEntered } || currentFinisherId != null
        if (hasLive || history.isEmpty()) {
            return SkyjoTvRound(
                roundNumber = round,
                rawScores = players.associate { it.id to rawRoundScore(it.id) },
                roundPoints = players.associate { it.id to roundScore(it.id) },
                totals = players.associate { it.id to totalScore(it.id) },
                finisherId = currentFinisherId,
                doubledPlayerId = currentFinisherId?.takeIf { isDoubledInCurrentRound(it) },
                enteredIds = players.filter { entryOf(it.id).isEntered }.map { it.id }.toSet()
            )
        }
        val last = history.first()
        return SkyjoTvRound(
            roundNumber = last.roundNumber,
            rawScores = players.associate { it.id to (last.rawScores[it.id] ?: 0) },
            roundPoints = players.associate { it.id to (last.deltas[it.id] ?: 0) },
            totals = players.associate { it.id to (previousScores[it.id] ?: 0) },
            finisherId = last.finisherId,
            doubledPlayerId = last.doubledPlayerId,
            enteredIds = players.map { it.id }.toSet()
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
                    roundDelta = if (entryOf(player.id).isEntered) roundScore(player.id) else null,
                    isLeader = player.id in leaders
                )
            }
        )
    }
}

@Serializable
enum class SkyjoActionType {
    SET_MANUAL_SCORE,
    ADD_CARD,
    REMOVE_LAST_CARD,
    REMOVE_CARD_VALUE,
    ADJUST_STAR_LINE_3,
    ADJUST_STAR_LINE_4,
    MARK_CLEARED_ZERO,
    CLEAR_ENTRY,
    TOGGLE_FINISHER,
    PREVIOUS_ROUND,
    NEXT_ROUND,
    REMATCH
}

@Serializable
data class SkyjoRemoteAction(
    val type: SkyjoActionType,
    val playerId: String? = null,
    val value: Int? = null
)

object SkyjoSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: SkyjoMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): SkyjoMatch? =
        runCatching { json.decodeFromString<SkyjoMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: SkyjoRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): SkyjoRemoteAction? =
        runCatching { json.decodeFromString<SkyjoRemoteAction>(actionJson) }.getOrNull()
}
