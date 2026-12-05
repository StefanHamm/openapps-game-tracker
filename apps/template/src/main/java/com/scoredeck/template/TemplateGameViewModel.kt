package com.scoredeck.template

import androidx.lifecycle.ViewModel
import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.MatchRoundSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TemplateRoundRecord(
    val roundNumber: Int,
    val deltas: Map<String, Int>,
    val isLive: Boolean = false
)

data class TemplateMatch(
    val groupName: String,
    val targetScore: Int?,
    val players: List<Player>,
    val scores: Map<String, Int>,
    val roundDeltas: Map<String, Int>,
    val round: Int = 1,
    val history: List<TemplateRoundRecord> = emptyList()
) {
    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    fun hasAnyRecordedProgress(): Boolean =
        history.isNotEmpty() || scores.values.any { it != 0 } || roundDeltas.values.any { it != 0 }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val completedRounds = history.sortedBy { it.roundNumber }
        val includeCurrentRound = roundDeltas.values.any { it != 0 } || completedRounds.isEmpty()
        val rounds = buildList {
            completedRounds.forEach { rec ->
                add(MatchRoundSnapshot(roundNumber = rec.roundNumber, deltas = rec.deltas))
            }
            if (includeCurrentRound) {
                add(MatchRoundSnapshot(roundNumber = round, deltas = roundDeltas))
            }
        }
        val finalScores = players.associate { it.id to (scores[it.id] ?: 0) }
        val maxScore = finalScores.values.maxOrNull() ?: 0
        val winnerIds = if (finalScores.values.any { it != 0 }) {
            players.filter { (finalScores[it.id] ?: 0) == maxScore }.map { it.id }
        } else {
            emptyList()
        }

        return CompletedMatchRecord(
            gameId = "template",
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = targetScore,
            lowestScoreWins = false,
            players = players,
            rounds = rounds,
            finalScores = finalScores,
            winnerIds = winnerIds,
            isLive = isLive
        )
    }
    fun rankedPlayers(): List<Player> =
        players.sortedWith(compareByDescending<Player> { scores[it.id] ?: 0 }.thenBy { it.name.lowercase() })

    fun leaderId(): String? {
        if (scores.values.none { it != 0 }) return null
        return rankedPlayers().firstOrNull()?.id
    }

    fun allRoundsForTv(): List<TemplateRoundRecord> {
        val completed = history.asReversed().map { it.copy(isLive = false) }
        val liveHasPoints = roundDeltas.values.any { it != 0 }
        return if (liveHasPoints || history.isEmpty()) {
            completed + TemplateRoundRecord(roundNumber = round, deltas = roundDeltas, isLive = true)
        } else {
            completed
        }
    }

    fun recentRoundsForTv(limit: Int = 8): List<TemplateRoundRecord> =
        allRoundsForTv().takeLast(limit)

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leader = leaderId()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = round,
            targetScore = targetScore,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player,
                    score = scores[player.id] ?: 0,
                    roundDelta = roundDeltas[player.id] ?: 0,
                    isLeader = player.id == leader
                )
            }
        )
    }
}

class TemplateGameViewModel : ViewModel() {

    private val _match = MutableStateFlow<TemplateMatch?>(null)
    val match: StateFlow<TemplateMatch?> = _match.asStateFlow()

    fun startMatch(group: PlayerGroup, targetScore: Int?) {
        _match.value = TemplateMatch(
            groupName = group.name,
            targetScore = targetScore,
            players = group.players,
            scores = group.players.associate { it.id to 0 },
            roundDeltas = group.players.associate { it.id to 0 },
            round = 1
        )
    }

    fun addPoints(playerId: String, delta: Int) {
        if (delta == 0) return
        _match.update { current ->
            current ?: return@update null
            val nextScore = (current.scores[playerId] ?: 0) + delta
            val nextDelta = (current.roundDeltas[playerId] ?: 0) + delta
            current.copy(
                scores = current.scores + (playerId to nextScore),
                roundDeltas = current.roundDeltas + (playerId to nextDelta)
            )
        }
    }

    fun previousRound() {
        _match.update { current ->
            val lastRecord = current?.history?.firstOrNull() ?: return@update current
            val restoredScores = current.players.associate { player ->
                val currentScore = current.scores[player.id] ?: 0
                val unbookedDelta = current.roundDeltas[player.id] ?: 0
                player.id to (currentScore - unbookedDelta)
            }
            val restoredDeltas = current.players.associate { player ->
                player.id to (lastRecord.deltas[player.id] ?: 0)
            }
            current.copy(
                round = lastRecord.roundNumber,
                scores = restoredScores,
                roundDeltas = restoredDeltas,
                history = current.history.drop(1)
            )
        }
    }

    fun nextRound() {
        _match.update { current ->
            current ?: return@update null
            val record = TemplateRoundRecord(
                roundNumber = current.round,
                deltas = current.players.associate { it.id to (current.roundDeltas[it.id] ?: 0) }
            )
            current.copy(
                round = current.round + 1,
                roundDeltas = current.players.associate { it.id to 0 },
                history = listOf(record) + current.history
            )
        }
    }

    fun rematch() {
        _match.update { current ->
            current ?: return@update null
            current.copy(
                scores = current.players.associate { it.id to 0 },
                roundDeltas = current.players.associate { it.id to 0 },
                round = 1,
                history = emptyList()
            )
        }
    }

    fun endMatch() {
        _match.value = null
    }
}
