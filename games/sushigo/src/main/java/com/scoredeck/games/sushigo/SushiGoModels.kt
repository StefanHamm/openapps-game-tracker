package com.scoredeck.games.sushigo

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
data class SushiGoPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): SushiGoPlayer =
            SushiGoPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
enum class SushiGoCardType {
    MAKI,
    TEMPURA,
    SASHIMI,
    DUMPLING,
    EGG_NIGIRI,
    SALMON_NIGIRI,
    SQUID_NIGIRI,
    WASABI_EGG,
    WASABI_SALMON,
    WASABI_SQUID,
    PUDDING;

    val maxPerRound: Int
        get() = when (this) {
            MAKI -> 30
            else -> 15
        }
}

/**
 * Cards collected by one player during a single Sushi Go! round.
 *
 * - [makiIcons] counts total Maki roll icons (1, 2, or 3 per card).
 * - Wasabi-boosted Nigiri are tracked separately from plain Nigiri so scoring is unambiguous.
 * - [puddings] counts Pudding cards drafted this round (kept across all 3 rounds and scored at game end).
 */
@Serializable
data class SushiGoRoundEntry(
    val makiIcons: Int = 0,
    val tempura: Int = 0,
    val sashimi: Int = 0,
    val dumplings: Int = 0,
    val eggNigiri: Int = 0,
    val salmonNigiri: Int = 0,
    val squidNigiri: Int = 0,
    val wasabiEgg: Int = 0,
    val wasabiSalmon: Int = 0,
    val wasabiSquid: Int = 0,
    val puddings: Int = 0
) {
    val isEmpty: Boolean
        get() = makiIcons == 0 &&
            tempura == 0 &&
            sashimi == 0 &&
            dumplings == 0 &&
            eggNigiri == 0 &&
            salmonNigiri == 0 &&
            squidNigiri == 0 &&
            wasabiEgg == 0 &&
            wasabiSalmon == 0 &&
            wasabiSquid == 0 &&
            puddings == 0

    /** +5 points per pair of Tempura. */
    val tempuraPoints: Int
        get() = (tempura / 2) * SushiGoScoring.TEMPURA_PAIR_POINTS

    /** +10 points per triplet of Sashimi. */
    val sashimiPoints: Int
        get() = (sashimi / 3) * SushiGoScoring.SASHIMI_TRIO_POINTS

    /** Dumpling ladder: 0, 1, 3, 6, 10, 15 (5+ caps at 15). */
    val dumplingPoints: Int
        get() = SushiGoScoring.dumplingPoints(dumplings)

    /** Plain Nigiri (1/2/3) + Wasabi-tripled Nigiri (3/6/9). */
    val nigiriPoints: Int
        get() = (eggNigiri * 1) +
            (salmonNigiri * 2) +
            (squidNigiri * 3) +
            (wasabiEgg * 3) +
            (wasabiSalmon * 6) +
            (wasabiSquid * 9)

    val wasabiPoints: Int
        get() = (wasabiEgg * 3) + (wasabiSalmon * 6) + (wasabiSquid * 9)

    /** All individual card points for this round (excluding shared Maki & end-game Pudding bonuses). */
    val individualPoints: Int
        get() = tempuraPoints + sashimiPoints + dumplingPoints + nigiriPoints

    fun countOf(type: SushiGoCardType): Int = when (type) {
        SushiGoCardType.MAKI -> makiIcons
        SushiGoCardType.TEMPURA -> tempura
        SushiGoCardType.SASHIMI -> sashimi
        SushiGoCardType.DUMPLING -> dumplings
        SushiGoCardType.EGG_NIGIRI -> eggNigiri
        SushiGoCardType.SALMON_NIGIRI -> salmonNigiri
        SushiGoCardType.SQUID_NIGIRI -> squidNigiri
        SushiGoCardType.WASABI_EGG -> wasabiEgg
        SushiGoCardType.WASABI_SALMON -> wasabiSalmon
        SushiGoCardType.WASABI_SQUID -> wasabiSquid
        SushiGoCardType.PUDDING -> puddings
    }

    fun withCount(type: SushiGoCardType, value: Int): SushiGoRoundEntry {
        val clamped = value.coerceIn(0, type.maxPerRound)
        return when (type) {
            SushiGoCardType.MAKI -> copy(makiIcons = clamped)
            SushiGoCardType.TEMPURA -> copy(tempura = clamped)
            SushiGoCardType.SASHIMI -> copy(sashimi = clamped)
            SushiGoCardType.DUMPLING -> copy(dumplings = clamped)
            SushiGoCardType.EGG_NIGIRI -> copy(eggNigiri = clamped)
            SushiGoCardType.SALMON_NIGIRI -> copy(salmonNigiri = clamped)
            SushiGoCardType.SQUID_NIGIRI -> copy(squidNigiri = clamped)
            SushiGoCardType.WASABI_EGG -> copy(wasabiEgg = clamped)
            SushiGoCardType.WASABI_SALMON -> copy(wasabiSalmon = clamped)
            SushiGoCardType.WASABI_SQUID -> copy(wasabiSquid = clamped)
            SushiGoCardType.PUDDING -> copy(puddings = clamped)
        }
    }

    fun adjusted(type: SushiGoCardType, delta: Int): SushiGoRoundEntry =
        withCount(type, countOf(type) + delta)
}

/**
 * Pure official Sushi Go! scoring rules.
 */
object SushiGoScoring {
    const val MAKI_FIRST_POINTS = 6
    const val MAKI_SECOND_POINTS = 3
    const val TEMPURA_PAIR_POINTS = 5
    const val SASHIMI_TRIO_POINTS = 10
    const val PUDDING_MOST_POINTS = 6
    const val PUDDING_FEWEST_PENALTY = 6

    fun dumplingPoints(count: Int): Int = when {
        count <= 0 -> 0
        count == 1 -> 1
        count == 2 -> 3
        count == 3 -> 6
        count == 4 -> 10
        else -> 15
    }

    /** Official starting hand size per round for 2–5 players. */
    fun cardsPerRound(playerCount: Int): Int? = when (playerCount) {
        2 -> 10
        3 -> 9
        4 -> 8
        5 -> 7
        else -> null
    }

    /**
     * Official Maki Roll scoring for one round:
     * - Only players with at least 1 Maki icon can score.
     * - Most Maki icons splits +6 (rounded down).
     * - If 1st place is NOT tied, 2nd most Maki icons (> 0) splits +3 (rounded down).
     * - If 1st place IS tied, no 2nd place points are awarded.
     */
    fun computeMakiBonuses(makiCounts: Map<String, Int>): Map<String, Int> {
        val result = makiCounts.keys.associateWith { 0 }.toMutableMap()
        val positive = makiCounts.filterValues { it > 0 }
        if (positive.isEmpty()) return result

        val maxMaki = positive.values.max()
        val firstPlaceIds = positive.filterValues { it == maxMaki }.keys
        val firstShare = MAKI_FIRST_POINTS / firstPlaceIds.size
        firstPlaceIds.forEach { result[it] = firstShare }

        if (firstPlaceIds.size == 1) {
            val remaining = positive.filterKeys { it !in firstPlaceIds }
            if (remaining.isNotEmpty()) {
                val secondMaki = remaining.values.max()
                val secondPlaceIds = remaining.filterValues { it == secondMaki }.keys
                val secondShare = MAKI_SECOND_POINTS / secondPlaceIds.size
                secondPlaceIds.forEach { result[it] = secondShare }
            }
        }
        return result
    }

    /**
     * Official end-of-game Pudding scoring:
     * - If all players have the same total number of Puddings, nobody scores or loses points.
     * - Most Puddings splits +6 (rounded down).
     * - Fewest Puddings splits -6 (rounded down), EXCEPT in 2-player games where nobody loses points.
     */
    fun computePuddingBonuses(
        puddingTotals: Map<String, Int>,
        playerCount: Int = puddingTotals.size
    ): Map<String, Int> {
        val result = puddingTotals.keys.associateWith { 0 }.toMutableMap()
        if (puddingTotals.size < 2) return result

        val maxPuddings = puddingTotals.values.max()
        val minPuddings = puddingTotals.values.min()
        if (maxPuddings == minPuddings) return result

        val mostIds = puddingTotals.filterValues { it == maxPuddings }.keys
        val mostShare = PUDDING_MOST_POINTS / mostIds.size
        mostIds.forEach { result[it] = mostShare }

        if (playerCount > 2) {
            val fewestIds = puddingTotals.filterValues { it == minPuddings }.keys
            val fewestPenalty = -(PUDDING_FEWEST_PENALTY / fewestIds.size)
            fewestIds.forEach { result[it] = fewestPenalty }
        }
        return result
    }
}

@Serializable
data class SushiGoRoundRecord(
    val roundNumber: Int,
    val entries: Map<String, SushiGoRoundEntry>,
    val makiBonuses: Map<String, Int>,
    val roundDeltas: Map<String, Int>
)

data class SushiGoTvRoundRow(
    val roundNumber: Int,
    val roundDeltas: Map<String, Int>,
    val makiBonuses: Map<String, Int>,
    val isLive: Boolean = false
)

@Serializable
data class SushiGoMatch(
    val groupName: String,
    val totalRounds: Int = SushiGoController.TOTAL_ROUNDS,
    val players: List<SushiGoPlayer>,
    val previousScores: Map<String, Int>,
    val currentEntries: Map<String, SushiGoRoundEntry>,
    val round: Int = 1,
    val isFinished: Boolean = false,
    val history: List<SushiGoRoundRecord> = emptyList()
) {
    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    val isFinalRound: Boolean
        get() = round >= totalRounds

    val hasInProgressEntries: Boolean
        get() = currentEntries.values.any { !it.isEmpty }

    fun playersMissingRoundEntry(): List<SushiGoPlayer> =
        players.filter { entryOf(it.id).isEmpty }

    fun entryOf(playerId: String): SushiGoRoundEntry =
        currentEntries[playerId] ?: SushiGoRoundEntry()

    fun currentMakiBonuses(): Map<String, Int> =
        SushiGoScoring.computeMakiBonuses(
            players.associate { it.id to entryOf(it.id).makiIcons }
        )

    fun currentMakiBonus(playerId: String): Int =
        currentMakiBonuses()[playerId] ?: 0

    fun currentRoundScore(playerId: String): Int =
        if (isFinished) 0 else entryOf(playerId).individualPoints + currentMakiBonus(playerId)

    /** Total Puddings collected across all completed rounds plus the active round (if unfinished). */
    fun totalPuddings(playerId: String): Int {
        val past = history.sumOf { it.entries[playerId]?.puddings ?: 0 }
        val active = if (isFinished) 0 else entryOf(playerId).puddings
        return past + active
    }

    fun puddingTotalsMap(): Map<String, Int> =
        players.associate { it.id to totalPuddings(it.id) }

    /**
     * End-of-game Pudding bonuses based on cumulative Pudding totals.
     * Applied live during the final round (so players see projected final standings) and once finished.
     */
    fun puddingBonuses(): Map<String, Int> =
        SushiGoScoring.computePuddingBonuses(
            puddingTotals = puddingTotalsMap(),
            playerCount = players.size
        )

    fun appliedPuddingBonus(playerId: String): Int =
        if (isFinished || isFinalRound) (puddingBonuses()[playerId] ?: 0) else 0

    fun totalScore(playerId: String): Int =
        (previousScores[playerId] ?: 0) +
            currentRoundScore(playerId) +
            appliedPuddingBonus(playerId)

    fun hasAnyRecordedProgress(): Boolean =
        history.isNotEmpty() || currentEntries.values.any { !it.isEmpty }

    /**
     * Official Sushi Go! ranking:
     * 1. Highest total score
     * 2. Most total Pudding cards (official tiebreaker)
     * 3. Alphabetical by name for stable display
     */
    fun rankedPlayers(): List<SushiGoPlayer> =
        players.sortedWith(
            compareByDescending<SushiGoPlayer> { totalScore(it.id) }
                .thenByDescending { totalPuddings(it.id) }
                .thenBy { it.name.lowercase() }
        )

    fun rankOf(playerId: String): Int {
        val myScore = totalScore(playerId)
        val myPuddings = totalPuddings(playerId)
        return 1 + players.count { other ->
            val otherScore = totalScore(other.id)
            otherScore > myScore || (otherScore == myScore && totalPuddings(other.id) > myPuddings)
        }
    }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyRecordedProgress()) return emptySet()
        val maxScore = players.maxOf { totalScore(it.id) }
        val topByScore = players.filter { totalScore(it.id) == maxScore }
        val maxPuddings = topByScore.maxOf { totalPuddings(it.id) }
        return topByScore.filter { totalPuddings(it.id) == maxPuddings }.map { it.id }.toSet()
    }

    fun winners(): List<SushiGoPlayer> {
        if (!isFinished || players.isEmpty()) return emptyList()
        val ids = leaderIds()
        return if (ids.isEmpty()) {
            rankedPlayers()
        } else {
            rankedPlayers().filter { it.id in ids }
        }
    }

    /** True when the final victory was decided by the Pudding tiebreaker between tied top scorers. */
    fun wonByPuddingTiebreaker(): Boolean {
        if (!isFinished || players.size < 2) return false
        val maxScore = players.maxOf { totalScore(it.id) }
        val topByScore = players.filter { totalScore(it.id) == maxScore }
        if (topByScore.size < 2) return false
        val winnerSet = leaderIds()
        return winnerSet.size < topByScore.size
    }

    fun roundsForTv(): List<SushiGoTvRoundRow> {
        val completed = history.sortedBy { it.roundNumber }.map { rec ->
            SushiGoTvRoundRow(
                roundNumber = rec.roundNumber,
                roundDeltas = rec.roundDeltas,
                makiBonuses = rec.makiBonuses
            )
        }
        return if (!isFinished && players.any { !entryOf(it.id).isEmpty }) {
            val liveMaki = currentMakiBonuses()
            completed + SushiGoTvRoundRow(
                roundNumber = round,
                roundDeltas = players.associate { it.id to currentRoundScore(it.id) },
                makiBonuses = liveMaki,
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
                val delta = if (isFinished) {
                    appliedPuddingBonus(player.id).takeIf { it != 0 }
                } else {
                    (currentRoundScore(player.id) + appliedPuddingBonus(player.id))
                        .takeIf { it != 0 || !entryOf(player.id).isEmpty }
                }
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = delta,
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

        val completedRounds = history.sortedBy { it.roundNumber }
        val includeCurrentRound = !isFinished && (
            currentEntries.values.any { !it.isEmpty } || completedRounds.isEmpty()
        )
        val liveMaki = currentMakiBonuses()

        val allRecords = buildList {
            addAll(completedRounds)
            if (includeCurrentRound) {
                add(
                    SushiGoRoundRecord(
                        roundNumber = round,
                        entries = players.associate { it.id to entryOf(it.id) },
                        makiBonuses = liveMaki,
                        roundDeltas = players.associate { it.id to currentRoundScore(it.id) }
                    )
                )
            }
        }

        val puddingBonusMap = if (isFinished || isFinalRound) puddingBonuses() else emptyMap()
        val finalScores = players.associate { it.id to totalScore(it.id) }
        val winnerIds = if (hasAnyRecordedProgress()) {
            leaderIds().toList()
        } else {
            emptyList()
        }

        val roundSnapshots = allRecords.mapIndexed { idx, rec ->
            val isLastIncludedFinalRound =
                (isFinished || isFinalRound) && idx == allRecords.lastIndex && rec.roundNumber >= totalRounds
            val deltas = players.associate { p ->
                val base = rec.roundDeltas[p.id] ?: 0
                val pudding = if (isLastIncludedFinalRound) (puddingBonusMap[p.id] ?: 0) else 0
                p.id to (base + pudding)
            }
            val tags = players.associate { p ->
                val entry = rec.entries[p.id] ?: SushiGoRoundEntry()
                val maki = rec.makiBonuses[p.id] ?: 0
                val pudding = if (isLastIncludedFinalRound) (puddingBonusMap[p.id] ?: 0) else 0
                val list = buildList {
                    if (maki >= SushiGoScoring.MAKI_FIRST_POINTS) add("maki_1st")
                    else if (maki > 0) add("maki_bonus")
                    if (entry.sashimi >= 3) add("sashimi")
                    if (entry.wasabiSquid > 0) add("wasabi_squid")
                    if (pudding > 0) add("pudding_most")
                    if (pudding < 0) add("pudding_fewest")
                }
                p.id to list
            }.filterValues { it.isNotEmpty() }

            MatchRoundSnapshot(
                roundNumber = rec.roundNumber,
                deltas = deltas,
                tags = tags
            )
        }

        return CompletedMatchRecord(
            gameId = SushiGoController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeSushiGoHighlights(allRecords, puddingBonusMap),
            isLive = isLive
        )
    }

    private fun computeSushiGoHighlights(
        records: List<SushiGoRoundRecord>,
        puddingBonusMap: Map<String, Int>
    ): List<GameStatHighlight> {
        if (records.isEmpty()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Maki Master — most total Maki icons across the game
        val makiTotals = players.associateWith { p ->
            records.sumOf { it.entries[p.id]?.makiIcons ?: 0 }
        }
        val topMaki = makiTotals.maxByOrNull { it.value }
        if (topMaki != null && topMaki.value > 0) {
            val totalMakiPts = records.sumOf { it.makiBonuses[topMaki.key.id] ?: 0 }
            highlights += GameStatHighlight(
                id = "sushigo_maki_master",
                title = "Maki Master",
                playerName = topMaki.key.name,
                detail = "${topMaki.value} icons (+$totalMakiPts pts)",
                tone = HighlightTone.PRIMARY
            )
        }

        // 2. Sweet Tooth — most total Puddings
        val puddingTotals = players.associateWith { p ->
            records.sumOf { it.entries[p.id]?.puddings ?: 0 }
        }
        val topPudding = puddingTotals.maxByOrNull { it.value }
        if (topPudding != null && topPudding.value > 0) {
            val bonus = puddingBonusMap[topPudding.key.id] ?: 0
            val detail = if (bonus > 0) {
                "${topPudding.value} puddings (+$bonus pts)"
            } else {
                "${topPudding.value} puddings"
            }
            highlights += GameStatHighlight(
                id = "sushigo_sweet_tooth",
                title = "Sweet Tooth",
                playerName = topPudding.key.name,
                detail = detail,
                tone = HighlightTone.TERTIARY
            )
        }

        // 3. Wasabi Kick — most Wasabi-tripled Nigiri points
        val wasabiTotals = players.associateWith { p ->
            records.sumOf { it.entries[p.id]?.wasabiPoints ?: 0 }
        }
        val topWasabi = wasabiTotals.maxByOrNull { it.value }
        if (topWasabi != null && topWasabi.value >= 9) {
            highlights += GameStatHighlight(
                id = "sushigo_wasabi_kick",
                title = "Wasabi Kick",
                playerName = topWasabi.key.name,
                detail = "+${topWasabi.value} pts on Wasabi combos",
                tone = HighlightTone.SECONDARY
            )
        }

        // 4. Sashimi Chef — most completed Sashimi triplets
        val sashimiSets = players.associateWith { p ->
            records.sumOf { (it.entries[p.id]?.sashimi ?: 0) / 3 }
        }
        val topSashimi = sashimiSets.maxByOrNull { it.value }
        if (topSashimi != null && topSashimi.value >= 1) {
            val sets = topSashimi.value
            val label = if (sets == 1) "1 set" else "$sets sets"
            highlights += GameStatHighlight(
                id = "sushigo_sashimi_chef",
                title = "Sashimi Chef",
                playerName = topSashimi.key.name,
                detail = "$label (+${sets * SushiGoScoring.SASHIMI_TRIO_POINTS} pts)",
                tone = HighlightTone.SECONDARY
            )
        }

        // 5. Dumpling Feast — best single-round Dumpling haul (>= 4)
        var bestDumplingPlayer: SushiGoPlayer? = null
        var bestDumplingCount = 0
        records.forEach { rec ->
            players.forEach { p ->
                val count = rec.entries[p.id]?.dumplings ?: 0
                if (count > bestDumplingCount) {
                    bestDumplingCount = count
                    bestDumplingPlayer = p
                }
            }
        }
        if (bestDumplingPlayer != null && bestDumplingCount >= 4) {
            val pts = SushiGoScoring.dumplingPoints(bestDumplingCount)
            highlights += GameStatHighlight(
                id = "sushigo_dumpling_feast",
                title = "Dumpling Feast",
                playerName = bestDumplingPlayer.name,
                detail = "$bestDumplingCount in one round (+$pts pts)",
                tone = HighlightTone.PRIMARY
            )
        }

        return highlights
    }
}

@Serializable
enum class SushiGoActionType {
    ADJUST_CARD,
    SET_CARD_COUNT,
    CLEAR_PLAYER_ROUND,
    NEXT_ROUND,
    PREVIOUS_ROUND,
    REMATCH
}

@Serializable
data class SushiGoRemoteAction(
    val type: SushiGoActionType,
    val playerId: String? = null,
    val cardType: SushiGoCardType? = null,
    val value: Int = 0
)

object SushiGoSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: SushiGoMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): SushiGoMatch? =
        runCatching { json.decodeFromString<SushiGoMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: SushiGoRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): SushiGoRemoteAction? =
        runCatching { json.decodeFromString<SushiGoRemoteAction>(actionJson) }.getOrNull()
}
