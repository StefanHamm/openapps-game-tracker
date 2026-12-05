package com.scoredeck.stats.analytics

import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.HighlightTone
import kotlin.math.abs

enum class PlayerSortOption {
    MOST_WINS,
    WIN_RATE,
    MOST_GAMES,
    BEST_SCORE,
    NAME
}

enum class MatchHighlightKind {
    BEST_ROUND,
    COMEBACK,
    START_TO_FINISH,
    CLOSE_CALL,
    THRILLER,
    ROCKET,
    STRONG_FINISH,
    HOT_STREAK,
    METRONOME,
    CUSTOM
}

data class ComputedMatchHighlight(
    val id: String,
    val kind: MatchHighlightKind,
    val playerName: String? = null,
    val primaryValue: Int = 0,
    val secondaryValue: Int = 0,
    val thirdValue: Int = 0,
    val customTitle: String? = null,
    val customDetail: String? = null,
    val tone: HighlightTone = HighlightTone.PRIMARY
)

data class PlayerScoreSeries(
    val player: Player,
    /** Cumulative scores starting at round 0 (value 0) through round N. */
    val cumulativePoints: List<Int>,
    /** Individual delta for each round (1..N). */
    val roundDeltas: List<Int>,
    val finalScore: Int,
    val finalRank: Int,
    val bestRoundDelta: Int,
    val avgRoundDelta: Double
)

data class MatchAnalysis(
    val match: CompletedMatchRecord,
    val series: List<PlayerScoreSeries>,
    val leadChanges: Int,
    val highlights: List<ComputedMatchHighlight>,
    val minScore: Int,
    val maxScore: Int
)

data class ScoreRecordCallout(
    val value: Int,
    val playerName: String,
    val playerColorHex: Long,
    val gameTitle: String,
    val roundNumber: Int? = null
)

data class GameStatsBreakdown(
    val gameId: String,
    val gameTitle: String,
    val matchesPlayed: Int,
    val totalRounds: Int,
    val averageWinningScore: Double,
    val topWinnerName: String?,
    val topWinnerWins: Int,
    /** True when every match in this game tracks a running total such as life, not points. */
    val tracksLife: Boolean = false
)

data class GroupStatsBreakdown(
    val groupKey: String,
    val groupName: String,
    val matchesPlayed: Int,
    val totalRounds: Int,
    val uniquePlayers: Int,
    val topWinnerName: String?,
    val topWinnerWins: Int
)

data class WinDistributionEntry(
    val playerKey: String,
    val playerName: String,
    val colorHex: Long,
    val wins: Int,
    val gamesPlayed: Int,
    val winRatePercent: Int
)

data class GlobalStatsOverview(
    val totalMatches: Int,
    val totalRounds: Int,
    val uniquePlayers: Int,
    val avgRoundsPerMatch: Double,
    val highestScore: ScoreRecordCallout?,
    val bestSingleRound: ScoreRecordCallout?,
    val gameBreakdowns: List<GameStatsBreakdown>,
    val winDistribution: List<WinDistributionEntry>,
    val groupBreakdowns: List<GroupStatsBreakdown> = emptyList(),
    /** True when every match in this overview is a life / running-total game. */
    val lifeStatsOnly: Boolean = false
)

data class PlayerGameBreakdown(
    val gameId: String,
    val gameTitle: String,
    val gamesPlayed: Int,
    val wins: Int,
    val winRatePercent: Int,
    val avgScore: Double,
    val bestScore: Int,
    val tracksLife: Boolean = false
)

data class PlayerStatsSummary(
    val playerKey: String,
    val displayName: String,
    val colorHex: Long,
    val gamesPlayed: Int,
    val wins: Int,
    val winRatePercent: Int,
    val podiums: Int,
    val currentWinStreak: Int,
    val bestWinStreak: Int,
    val avgFinalScore: Double,
    val bestFinalScore: Int,
    val bestSingleRound: Int,
    val avgPointsPerRound: Double,
    val totalPoints: Int,
    /** Latest matches first (up to 5): true = win, false = loss. */
    val recentForm: List<Boolean>,
    /** Chronological final scores (oldest to newest, up to 10) for trend sparkline. */
    val recentScoreTrend: List<Int>,
    val perGameStats: List<PlayerGameBreakdown>,
    val matches: List<CompletedMatchRecord>,
    /** Career score tiles are life totals (this player has no points-game results in the filter). */
    val tracksLife: Boolean = false
)

/**
 * Pure Kotlin cross-game statistics & match analytics engine.
 * Works identically across all ScoreDeck sub-apps (`:apps:hub`, `:apps:flipseven`, `:apps:template`, etc.).
 */
object StatsAnalyticsEngine {

    fun normalizePlayerKey(name: String): String =
        name.trim().lowercase()

    fun normalizeGroupKey(groupName: String): String =
        groupName.trim().lowercase()

    fun availableGames(matches: List<CompletedMatchRecord>): List<Pair<String, String>> =
        matches
            .groupBy { it.gameId }
            .map { (id, list) -> id to list.first().gameTitle }
            .sortedBy { it.second.lowercase() }

    fun availableGroups(matches: List<CompletedMatchRecord>): List<Pair<String, String>> =
        matches
            .mapNotNull { match ->
                val display = match.groupName.trim()
                if (display.isEmpty()) null else normalizeGroupKey(display) to display
            }
            .groupBy { it.first }
            .map { (key, list) -> key to list.first().second }
            .sortedBy { it.second.lowercase() }

    fun filterMatches(
        matches: List<CompletedMatchRecord>,
        gameId: String? = null,
        playerKey: String? = null,
        groupKey: String? = null
    ): List<CompletedMatchRecord> =
        matches.filter { match ->
            val gameOk = gameId == null || match.gameId == gameId
            val groupOk = groupKey == null || normalizeGroupKey(match.groupName) == groupKey
            val playerOk = playerKey == null || match.players.any { normalizePlayerKey(it.name) == playerKey }
            gameOk && groupOk && playerOk
        }

    fun computeGlobalOverview(matches: List<CompletedMatchRecord>): GlobalStatsOverview {
        if (matches.isEmpty()) {
            return GlobalStatsOverview(
                totalMatches = 0,
                totalRounds = 0,
                uniquePlayers = 0,
                avgRoundsPerMatch = 0.0,
                highestScore = null,
                bestSingleRound = null,
                gameBreakdowns = emptyList(),
                winDistribution = emptyList()
            )
        }

        val totalRounds = matches.sumOf { it.rounds.size.coerceAtLeast(1) }
        val avgRounds = totalRounds.toDouble() / matches.size.toDouble()
        val lifeStatsOnly = matches.all { it.tracksLife }
        // Life totals are not comparable with points. When both are present, records come from points games.
        val recordMatches = if (lifeStatsOnly) matches else matches.filter { !it.tracksLife }

        val playerSummaries = computePlayerSummaries(matches, PlayerSortOption.MOST_WINS)

        var highestScore: ScoreRecordCallout? = null
        var bestRound: ScoreRecordCallout? = null

        recordMatches.forEach { match ->
            match.players.forEach { player ->
                if (lifeStatsOnly && !isStandingWinner(match, player.id)) return@forEach
                val finalScore = match.finalScores[player.id] ?: 0
                if (highestScore == null || finalScore > highestScore!!.value) {
                    highestScore = ScoreRecordCallout(
                        value = finalScore,
                        playerName = player.name,
                        playerColorHex = player.colorHex,
                        gameTitle = match.gameTitle
                    )
                }
            }
            match.rounds.forEach { round ->
                match.players.forEach { player ->
                    val delta = round.deltas[player.id] ?: 0
                    if (lifeStatsOnly && delta <= 0) return@forEach
                    if (bestRound == null || delta > bestRound!!.value) {
                        bestRound = ScoreRecordCallout(
                            value = delta,
                            playerName = player.name,
                            playerColorHex = player.colorHex,
                            gameTitle = match.gameTitle,
                            roundNumber = round.roundNumber
                        )
                    }
                }
            }
        }

        val gameBreakdowns = matches
            .groupBy { it.gameId }
            .map { (gameId, gameMatches) ->
                val title = gameMatches.first().gameTitle
                val roundsSum = gameMatches.sumOf { it.rounds.size.coerceAtLeast(1) }
                val winningScores = gameMatches.mapNotNull { m ->
                    m.winnerIds.firstOrNull()?.let { wid -> m.finalScores[wid] }
                }
                val avgWinScore = if (winningScores.isNotEmpty()) winningScores.average() else 0.0
                val winnerCounts = mutableMapOf<String, Pair<String, Int>>()
                gameMatches.forEach { m ->
                    m.winners().forEach { winner ->
                        val key = normalizePlayerKey(winner.name)
                        val prev = winnerCounts[key]
                        winnerCounts[key] = winner.name to ((prev?.second ?: 0) + 1)
                    }
                }
                val topWinner = winnerCounts.values.maxByOrNull { it.second }
                GameStatsBreakdown(
                    gameId = gameId,
                    gameTitle = title,
                    matchesPlayed = gameMatches.size,
                    totalRounds = roundsSum,
                    averageWinningScore = avgWinScore,
                    topWinnerName = topWinner?.first,
                    topWinnerWins = topWinner?.second ?: 0,
                    tracksLife = gameMatches.all { it.tracksLife }
                )
            }
            .sortedByDescending { it.matchesPlayed }

        val groupBreakdowns = matches
            .mapNotNull { m ->
                val trimmed = m.groupName.trim()
                if (trimmed.isEmpty()) null else normalizeGroupKey(trimmed) to m
            }
            .groupBy({ it.first }, { it.second })
            .map { (groupKey, groupMatches) ->
                val displayName = groupMatches.first().groupName.trim()
                val roundsSum = groupMatches.sumOf { it.rounds.size.coerceAtLeast(1) }
                val uniquePlayersCount = groupMatches
                    .flatMap { it.players }
                    .map { normalizePlayerKey(it.name) }
                    .filter { it.isNotEmpty() }
                    .toSet()
                    .size
                val winnerCounts = mutableMapOf<String, Pair<String, Int>>()
                groupMatches.forEach { m ->
                    m.winners().forEach { winner ->
                        val key = normalizePlayerKey(winner.name)
                        val prev = winnerCounts[key]
                        winnerCounts[key] = winner.name to ((prev?.second ?: 0) + 1)
                    }
                }
                val topWinner = winnerCounts.values.maxByOrNull { it.second }
                GroupStatsBreakdown(
                    groupKey = groupKey,
                    groupName = displayName,
                    matchesPlayed = groupMatches.size,
                    totalRounds = roundsSum,
                    uniquePlayers = uniquePlayersCount,
                    topWinnerName = topWinner?.first,
                    topWinnerWins = topWinner?.second ?: 0
                )
            }
            .sortedWith(
                compareByDescending<GroupStatsBreakdown> { it.matchesPlayed }
                    .thenBy { it.groupName.lowercase() }
            )

        val winDistribution = playerSummaries
            .filter { it.wins > 0 }
            .take(8)
            .map { summary ->
                WinDistributionEntry(
                    playerKey = summary.playerKey,
                    playerName = summary.displayName,
                    colorHex = summary.colorHex,
                    wins = summary.wins,
                    gamesPlayed = summary.gamesPlayed,
                    winRatePercent = summary.winRatePercent
                )
            }

        return GlobalStatsOverview(
            totalMatches = matches.size,
            totalRounds = totalRounds,
            uniquePlayers = playerSummaries.size,
            avgRoundsPerMatch = avgRounds,
            highestScore = highestScore,
            bestSingleRound = bestRound,
            gameBreakdowns = gameBreakdowns,
            winDistribution = winDistribution,
            groupBreakdowns = groupBreakdowns,
            lifeStatsOnly = lifeStatsOnly
        )
    }

    fun computePlayerSummaries(
        matches: List<CompletedMatchRecord>,
        sortBy: PlayerSortOption = PlayerSortOption.MOST_WINS
    ): List<PlayerStatsSummary> {
        if (matches.isEmpty()) return emptyList()

        // Chronological order (oldest -> newest) for streaks and trend calculation
        val chronological = matches.sortedBy { it.completedAtEpochMs }

        data class Accumulator(
            val key: String,
            var displayName: String,
            var colorHex: Long,
            var gamesPlayed: Int = 0,
            var wins: Int = 0,
            var podiums: Int = 0,
            var currentStreak: Int = 0,
            var bestStreak: Int = 0,
            val outcomes: MutableList<Boolean> = mutableListOf(),
            val gameMap: MutableMap<String, MutableList<Pair<CompletedMatchRecord, Player>>> = mutableMapOf(),
            val participatedMatches: MutableList<CompletedMatchRecord> = mutableListOf()
        )

        val map = linkedMapOf<String, Accumulator>()

        chronological.forEach { match ->
            val ranked = match.rankedPlayers()
            val rankById = if (match.placementRanks.isNotEmpty()) {
                match.placementRanks
            } else {
                computeRanks(ranked, match.finalScores, match.lowestScoreWins)
            }

            match.players.forEach { player ->
                val key = normalizePlayerKey(player.name)
                if (key.isEmpty()) return@forEach
                val acc = map.getOrPut(key) {
                    Accumulator(key = key, displayName = player.name, colorHex = player.colorHex)
                }
                acc.displayName = player.name
                acc.colorHex = player.colorHex
                acc.gamesPlayed += 1

                val isWin = player.id in match.winnerIds
                if (isWin) {
                    acc.wins += 1
                    acc.currentStreak += 1
                    if (acc.currentStreak > acc.bestStreak) acc.bestStreak = acc.currentStreak
                } else {
                    acc.currentStreak = 0
                }
                acc.outcomes += isWin

                val rank = rankById[player.id] ?: ranked.size
                if (rank <= 3) acc.podiums += 1

                acc.gameMap.getOrPut(match.gameId) { mutableListOf() }.add(match to player)
                acc.participatedMatches += match
            }
        }

        val summaries = map.values.map { acc ->
            val winRate = if (acc.gamesPlayed > 0) {
                ((acc.wins.toDouble() / acc.gamesPlayed.toDouble()) * 100.0).toInt()
            } else {
                0
            }
            val pointsMatches = acc.participatedMatches.filter { !it.tracksLife }
            val lifeMatches = acc.participatedMatches.filter { it.tracksLife }
            val scoringMatches = pointsMatches.ifEmpty { lifeMatches }
            val tracksLife = pointsMatches.isEmpty() && lifeMatches.isNotEmpty()

            var totalFinalScore = 0
            var bestFinalScore = Int.MIN_VALUE
            var bestSingleRound = Int.MIN_VALUE
            var totalRoundPoints = 0
            var totalRoundsCount = 0
            val scores = mutableListOf<Int>()
            scoringMatches.forEach { match ->
                val player = match.players.firstOrNull { normalizePlayerKey(it.name) == acc.key } ?: return@forEach
                val finalScore = match.finalScores[player.id] ?: 0
                totalFinalScore += finalScore
                scores += finalScore
                val countsAsBest = !tracksLife || isStandingWinner(match, player.id)
                if (countsAsBest && finalScore > bestFinalScore) bestFinalScore = finalScore
                match.rounds.forEach { round ->
                    val delta = round.deltas[player.id] ?: 0
                    totalRoundPoints += delta
                    totalRoundsCount += 1
                    if ((tracksLife && delta > 0) || !tracksLife) {
                        if (delta > bestSingleRound) bestSingleRound = delta
                    }
                }
            }
            if (tracksLife && bestFinalScore == Int.MIN_VALUE && scores.isNotEmpty()) {
                bestFinalScore = scores.max()
            }
            val scoringGames = scoringMatches.size
            val avgFinal = if (scoringGames > 0) {
                totalFinalScore.toDouble() / scoringGames.toDouble()
            } else {
                0.0
            }
            val avgPerRound = if (totalRoundsCount > 0) {
                totalRoundPoints.toDouble() / totalRoundsCount.toDouble()
            } else {
                0.0
            }

            val perGame = acc.gameMap.map { (gameId, entries) ->
                val title = entries.first().first.gameTitle
                val gCount = entries.size
                val gWins = entries.count { (m, p) -> p.id in m.winnerIds }
                val gTracksLife = entries.all { it.first.tracksLife }
                val gScores = entries.map { (m, p) -> m.finalScores[p.id] ?: 0 }
                val winningScores = entries.mapNotNull { (m, p) ->
                    if (isStandingWinner(m, p.id)) m.finalScores[p.id] else null
                }
                val bestScore = if (gTracksLife) {
                    winningScores.maxOrNull() ?: gScores.maxOrNull() ?: 0
                } else {
                    gScores.maxOrNull() ?: 0
                }
                PlayerGameBreakdown(
                    gameId = gameId,
                    gameTitle = title,
                    gamesPlayed = gCount,
                    wins = gWins,
                    winRatePercent = if (gCount > 0) ((gWins.toDouble() / gCount) * 100.0).toInt() else 0,
                    avgScore = if (gScores.isNotEmpty()) gScores.average() else 0.0,
                    bestScore = bestScore,
                    tracksLife = gTracksLife
                )
            }.sortedByDescending { it.gamesPlayed }

            PlayerStatsSummary(
                playerKey = acc.key,
                displayName = acc.displayName,
                colorHex = acc.colorHex,
                gamesPlayed = acc.gamesPlayed,
                wins = acc.wins,
                winRatePercent = winRate,
                podiums = acc.podiums,
                currentWinStreak = acc.currentStreak,
                bestWinStreak = acc.bestStreak,
                avgFinalScore = avgFinal,
                bestFinalScore = if (bestFinalScore == Int.MIN_VALUE) 0 else bestFinalScore,
                bestSingleRound = if (bestSingleRound == Int.MIN_VALUE) 0 else bestSingleRound,
                avgPointsPerRound = avgPerRound,
                totalPoints = totalFinalScore,
                recentForm = acc.outcomes.takeLast(5).reversed(),
                recentScoreTrend = scores.takeLast(10),
                perGameStats = perGame,
                matches = acc.participatedMatches.sortedByDescending { it.completedAtEpochMs },
                tracksLife = tracksLife
            )
        }

        return when (sortBy) {
            PlayerSortOption.MOST_WINS -> summaries.sortedWith(
                compareByDescending<PlayerStatsSummary> { it.wins }
                    .thenByDescending { it.winRatePercent }
                    .thenByDescending { it.gamesPlayed }
                    .thenBy { it.displayName.lowercase() }
            )

            PlayerSortOption.WIN_RATE -> summaries.sortedWith(
                compareByDescending<PlayerStatsSummary> { it.winRatePercent }
                    .thenByDescending { it.wins }
                    .thenByDescending { it.gamesPlayed }
                    .thenBy { it.displayName.lowercase() }
            )

            PlayerSortOption.MOST_GAMES -> summaries.sortedWith(
                compareByDescending<PlayerStatsSummary> { it.gamesPlayed }
                    .thenByDescending { it.wins }
                    .thenBy { it.displayName.lowercase() }
            )

            PlayerSortOption.BEST_SCORE -> summaries.sortedWith(
                compareByDescending<PlayerStatsSummary> { it.bestFinalScore }
                    .thenByDescending { it.avgFinalScore }
                    .thenBy { it.displayName.lowercase() }
            )

            PlayerSortOption.NAME -> summaries.sortedBy { it.displayName.lowercase() }
        }
    }

    fun analyzeMatch(match: CompletedMatchRecord): MatchAnalysis {
        val rankedPlayers = match.rankedPlayers()
        val finalRanks = if (match.placementRanks.isNotEmpty()) {
            match.placementRanks
        } else {
            computeRanks(rankedPlayers, match.finalScores, match.lowestScoreWins)
        }
        val sortedRounds = match.rounds.sortedBy { it.roundNumber }

        // Points games start at 0. Life games start at the opening total so the first turn is a change, not +40.
        val cumulativeByPlayer = mutableMapOf<String, MutableList<Int>>()
        val deltasByPlayer = mutableMapOf<String, MutableList<Int>>()
        match.players.forEach { p ->
            cumulativeByPlayer[p.id] = mutableListOf(match.openingScores[p.id] ?: 0)
            deltasByPlayer[p.id] = mutableListOf()
        }

        if (sortedRounds.isEmpty()) {
            match.players.forEach { p ->
                val opening = match.openingScores[p.id] ?: 0
                val finalVal = match.finalScores[p.id] ?: opening
                val list = cumulativeByPlayer[p.id]!!
                if (match.openingScores.isEmpty()) {
                    list.add(finalVal)
                    deltasByPlayer[p.id]!!.add(finalVal)
                } else if (finalVal != opening) {
                    list.add(finalVal)
                    deltasByPlayer[p.id]!!.add(finalVal - opening)
                } else if (list.size < 2) {
                    list.add(finalVal)
                }
            }
        } else {
            sortedRounds.forEach { round ->
                match.players.forEach { p ->
                    val delta = round.deltas[p.id] ?: 0
                    val list = cumulativeByPlayer[p.id]!!
                    val nextTotal = list.last() + delta
                    list.add(nextTotal)
                    deltasByPlayer[p.id]!!.add(delta)
                }
            }
        }

        val series = rankedPlayers.map { player ->
            val cum = cumulativeByPlayer[player.id] ?: listOf(0)
            val deltas = deltasByPlayer[player.id] ?: emptyList()
            val finalScore = match.finalScores[player.id] ?: cum.lastOrNull() ?: 0
            val bestDelta = when {
                match.lowestScoreWins -> deltas.minOrNull() ?: 0
                match.tracksLife -> deltas.filter { it > 0 }.maxOrNull() ?: 0
                else -> deltas.maxOrNull() ?: 0
            }
            val avgDelta = if (deltas.isNotEmpty()) deltas.average() else 0.0
            PlayerScoreSeries(
                player = player,
                cumulativePoints = cum,
                roundDeltas = deltas,
                finalScore = finalScore,
                finalRank = finalRanks[player.id] ?: 1,
                bestRoundDelta = bestDelta,
                avgRoundDelta = avgDelta
            )
        }

        val allValues = series.flatMap { it.cumulativePoints } + listOfNotNull(match.targetScore)
        val minScore = (allValues.minOrNull() ?: 0).coerceAtMost(0)
        val maxScore = (allValues.maxOrNull() ?: 10).coerceAtLeast(10)

        // Track round-by-round leader and rank progression
        var leadChanges = 0
        var previousSoleLeader: String? = null
        val roundRanksList = mutableListOf<Map<String, Int>>() // index 0 = round 1

        if (sortedRounds.isNotEmpty() && match.players.isNotEmpty()) {
            for (rIdx in sortedRounds.indices) {
                val scoresAfterRound = match.players.associate { p ->
                    p.id to (cumulativeByPlayer[p.id]?.getOrNull(rIdx + 1) ?: 0)
                }
                val ranks = computeRanks(match.players, scoresAfterRound, match.lowestScoreWins)
                roundRanksList.add(ranks)

                val leaders = ranks.filterValues { it == 1 }.keys
                if (leaders.size == 1 && scoresAfterRound.values.any { it != 0 }) {
                    val soleLeader = leaders.first()
                    if (previousSoleLeader != null && soleLeader != previousSoleLeader) {
                        leadChanges += 1
                    }
                    previousSoleLeader = soleLeader
                }
            }
        }

        val highlights = buildList {
            // 1. Best Round
            if (sortedRounds.isNotEmpty()) {
                var bestPlayer: Player? = null
                var bestDelta: Int? = null
                var bestRoundNum = 1
                sortedRounds.forEach { r ->
                    match.players.forEach { p ->
                        val d = r.deltas[p.id] ?: 0
                        val isBetter = if (match.lowestScoreWins) {
                            bestDelta == null || d < bestDelta!!
                        } else {
                            bestDelta == null || d > bestDelta!!
                        }
                        if (isBetter) {
                            bestDelta = d
                            bestPlayer = p
                            bestRoundNum = r.roundNumber
                        }
                    }
                }
                if (bestPlayer != null && bestDelta != null && (match.lowestScoreWins || bestDelta!! > 0)) {
                    add(
                        ComputedMatchHighlight(
                            id = "best_round",
                            kind = MatchHighlightKind.BEST_ROUND,
                            playerName = bestPlayer!!.name,
                            primaryValue = bestDelta!!,
                            secondaryValue = bestRoundNum,
                            tone = HighlightTone.PRIMARY
                        )
                    )
                }
            }

            // 2. Start to Finish OR Comeback (for the winner, when >= 2 rounds)
            val winnerId = match.winnerIds.firstOrNull()
            val winnerPlayer = match.players.firstOrNull { it.id == winnerId }
            if (winnerPlayer != null && roundRanksList.size >= 2) {
                val ledAllRounds = roundRanksList.all { it[winnerPlayer.id] == 1 }
                if (ledAllRounds) {
                    add(
                        ComputedMatchHighlight(
                            id = "start_to_finish",
                            kind = MatchHighlightKind.START_TO_FINISH,
                            playerName = winnerPlayer.name,
                            primaryValue = sortedRounds.size,
                            tone = HighlightTone.TERTIARY
                        )
                    )
                } else {
                    var maxDeficit = 0
                    var deficitRound = 0
                    for (rIdx in 0 until sortedRounds.size - 1) {
                        val scoresAfter = match.players.associate { p ->
                            p.id to (cumulativeByPlayer[p.id]?.getOrNull(rIdx + 1) ?: 0)
                        }
                        val winnerScore = scoresAfter[winnerPlayer.id] ?: 0
                        val leaderScore = if (match.lowestScoreWins) {
                            scoresAfter.values.minOrNull() ?: 0
                        } else {
                            scoresAfter.values.maxOrNull() ?: 0
                        }
                        val deficit = if (match.lowestScoreWins) {
                            winnerScore - leaderScore
                        } else {
                            leaderScore - winnerScore
                        }
                        if (deficit > maxDeficit) {
                            maxDeficit = deficit
                            deficitRound = sortedRounds[rIdx].roundNumber
                        }
                    }
                    if (maxDeficit >= 10) {
                        add(
                            ComputedMatchHighlight(
                                id = "comeback",
                                kind = MatchHighlightKind.COMEBACK,
                                playerName = winnerPlayer.name,
                                primaryValue = maxDeficit,
                                secondaryValue = deficitRound,
                                tone = HighlightTone.SECONDARY
                            )
                        )
                    }
                }
            }

            // 3. Close Call (small victory margin). Life games are won by elimination, not by a point margin.
            if (rankedPlayers.size >= 2 && match.winnerIds.size == 1 && !match.isLive && !match.tracksLife) {
                val firstScore = match.finalScores[rankedPlayers[0].id] ?: 0
                val secondScore = match.finalScores[rankedPlayers[1].id] ?: 0
                val margin = abs(firstScore - secondScore)
                val threshold = (abs(firstScore) * 0.12).toInt().coerceIn(5, 18)
                if (margin in 1..threshold) {
                    add(
                        ComputedMatchHighlight(
                            id = "close_call",
                            kind = MatchHighlightKind.CLOSE_CALL,
                            playerName = rankedPlayers[0].name,
                            primaryValue = margin,
                            tone = HighlightTone.TERTIARY
                        )
                    )
                }
            }

            // 4. Thriller (lead changed multiple times)
            if (leadChanges >= 2) {
                add(
                    ComputedMatchHighlight(
                        id = "thriller",
                        kind = MatchHighlightKind.THRILLER,
                        playerName = null,
                        primaryValue = leadChanges,
                        tone = HighlightTone.PRIMARY
                    )
                )
            }

            // 5. Rocket (biggest single-round rank jump >= 2 places)
            if (roundRanksList.size >= 2 && match.players.size >= 3) {
                var rocketPlayer: Player? = null
                var rocketFrom = 0
                var rocketTo = 0
                var rocketJump = 0
                var rocketRound = 0
                for (rIdx in 1 until roundRanksList.size) {
                    val prevRanks = roundRanksList[rIdx - 1]
                    val currRanks = roundRanksList[rIdx]
                    match.players.forEach { p ->
                        val prev = prevRanks[p.id] ?: return@forEach
                        val curr = currRanks[p.id] ?: return@forEach
                        val jump = prev - curr
                        if (jump > rocketJump) {
                            rocketJump = jump
                            rocketPlayer = p
                            rocketFrom = prev
                            rocketTo = curr
                            rocketRound = sortedRounds[rIdx].roundNumber
                        }
                    }
                }
                if (rocketPlayer != null && rocketJump >= 2) {
                    add(
                        ComputedMatchHighlight(
                            id = "rocket",
                            kind = MatchHighlightKind.ROCKET,
                            playerName = rocketPlayer!!.name,
                            primaryValue = rocketFrom,
                            secondaryValue = rocketTo,
                            thirdValue = rocketRound,
                            tone = HighlightTone.SECONDARY
                        )
                    )
                }
            }

            // 6. Strong Finish (best score in final round, when >= 2 rounds)
            if (sortedRounds.size >= 2 && !match.lowestScoreWins) {
                val lastRound = sortedRounds.last()
                val topFinisher = match.players.maxByOrNull { lastRound.deltas[it.id] ?: 0 }
                val topDelta = topFinisher?.let { lastRound.deltas[it.id] ?: 0 } ?: 0
                if (topFinisher != null && topDelta >= 15) {
                    add(
                        ComputedMatchHighlight(
                            id = "strong_finish",
                            kind = MatchHighlightKind.STRONG_FINISH,
                            playerName = topFinisher.name,
                            primaryValue = topDelta,
                            tone = HighlightTone.PRIMARY
                        )
                    )
                }
            }

            // 7. Hot Streak (consecutive positive scoring rounds >= 3)
            if (sortedRounds.size >= 3 && !match.lowestScoreWins) {
                var streakPlayer: Player? = null
                var bestStreak = 0
                match.players.forEach { p ->
                    var current = 0
                    var maxForPlayer = 0
                    sortedRounds.forEach { r ->
                        if ((r.deltas[p.id] ?: 0) > 0) {
                            current += 1
                            if (current > maxForPlayer) maxForPlayer = current
                        } else {
                            current = 0
                        }
                    }
                    if (maxForPlayer > bestStreak) {
                        bestStreak = maxForPlayer
                        streakPlayer = p
                    }
                }
                if (streakPlayer != null && bestStreak >= 3) {
                    add(
                        ComputedMatchHighlight(
                            id = "hot_streak",
                            kind = MatchHighlightKind.HOT_STREAK,
                            playerName = streakPlayer!!.name,
                            primaryValue = bestStreak,
                            tone = HighlightTone.SECONDARY
                        )
                    )
                }
            }

            // 8. Metronome (most consistent positive scoring player across 3+ scoring rounds)
            if (sortedRounds.size >= 3 && !match.lowestScoreWins && !match.tracksLife) {
                var bestConsistentPlayer: Player? = null
                var smallestSpread = Int.MAX_VALUE
                var minVal = 0
                var maxVal = 0
                match.players.forEach { p ->
                    val scoringRounds = sortedRounds.mapNotNull { r ->
                        (r.deltas[p.id] ?: 0).takeIf { it > 0 }
                    }
                    if (scoringRounds.size >= 3) {
                        val lo = scoringRounds.min()
                        val hi = scoringRounds.max()
                        val spread = hi - lo
                        if (spread < smallestSpread) {
                            smallestSpread = spread
                            bestConsistentPlayer = p
                            minVal = lo
                            maxVal = hi
                        }
                    }
                }
                if (bestConsistentPlayer != null && smallestSpread <= 12) {
                    add(
                        ComputedMatchHighlight(
                            id = "metronome",
                            kind = MatchHighlightKind.METRONOME,
                            playerName = bestConsistentPlayer!!.name,
                            primaryValue = minVal,
                            secondaryValue = maxVal,
                            tone = HighlightTone.PRIMARY
                        )
                    )
                }
            }

            // 9. Game-specific custom highlights provided by the game plugin
            match.extraHighlights.forEach { extra ->
                add(
                    ComputedMatchHighlight(
                        id = "custom_${extra.id}",
                        kind = MatchHighlightKind.CUSTOM,
                        playerName = extra.playerName,
                        customTitle = extra.title,
                        customDetail = extra.detail,
                        tone = extra.tone
                    )
                )
            }
        }

        return MatchAnalysis(
            match = match,
            series = series,
            leadChanges = leadChanges,
            highlights = highlights,
            minScore = minScore,
            maxScore = maxScore
        )
    }

    private fun isStandingWinner(match: CompletedMatchRecord, playerId: String): Boolean {
        if (!match.tracksLife) return playerId in match.winnerIds
        val rank = match.placementRanks[playerId]
        return if (rank != null) rank == 1 else playerId in match.winnerIds
    }

    private fun computeRanks(
        players: List<Player>,
        scores: Map<String, Int>,
        lowestScoreWins: Boolean
    ): Map<String, Int> = players.associate { player ->
        val myScore = scores[player.id] ?: 0
        val betterCount = if (lowestScoreWins) {
            players.count { (scores[it.id] ?: 0) < myScore }
        } else {
            players.count { (scores[it.id] ?: 0) > myScore }
        }
        player.id to (betterCount + 1)
    }
}
