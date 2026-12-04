package com.scoredeck.games.spynet

import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.MatchRoundSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SpyNetPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): SpyNetPlayer =
            SpyNetPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
data class SpyNetRoundRecord(
    val roundNumber: Int,
    val deltas: Map<String, Int>
)

@Serializable
data class SpyNetMatch(
    val groupName: String,
    val targetScore: Int?,
    val players: List<SpyNetPlayer>,
    val scores: Map<String, Int>,
    val roundDeltas: Map<String, Int>,
    val round: Int = 1,
    val history: List<SpyNetRoundRecord> = emptyList()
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
            gameId = SpyNetController.GAME_ID,
            gameTitle = gameTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = targetScore,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = rounds,
            finalScores = finalScores,
            winnerIds = winnerIds,
            isLive = isLive
        )
    }

    fun rankedPlayers(): List<SpyNetPlayer> =
        players.sortedWith(compareByDescending<SpyNetPlayer> { scores[it.id] ?: 0 }.thenBy { it.name.lowercase() })

    fun leaderId(): String? {
        if (scores.values.none { it != 0 }) return null
        return rankedPlayers().firstOrNull()?.id
    }

    fun recentRoundsForTv(limit: Int = 8): List<SpyNetRoundRecord> {
        val completed = history.asReversed()
        val liveHasPoints = roundDeltas.values.any { it != 0 }
        val rows = if (liveHasPoints || history.isEmpty()) {
            completed + SpyNetRoundRecord(roundNumber = round, deltas = roundDeltas)
        } else {
            completed
        }
        return rows.takeLast(limit)
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leader = leaderId()
        return CastScoreboardState(
            gameTitle = gameTitle,
            groupName = groupName,
            roundNumber = round,
            targetScore = targetScore,
            rankedScores = rankedPlayers().map { player ->
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = scores[player.id] ?: 0,
                    roundDelta = roundDeltas[player.id] ?: 0,
                    isLeader = player.id == leader
                )
            }
        )
    }
}

@Serializable
enum class SpyNetActionType {
    ADD_POINTS,
    PREVIOUS_ROUND,
    NEXT_ROUND,
    REMATCH
}

@Serializable
data class SpyNetRemoteAction(
    val type: SpyNetActionType,
    val playerId: String? = null,
    val points: Int? = null
)

object SpyNetSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: SpyNetMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): SpyNetMatch? =
        runCatching { json.decodeFromString<SpyNetMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: SpyNetRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): SpyNetRemoteAction? =
        runCatching { json.decodeFromString<SpyNetRemoteAction>(actionJson) }.getOrNull()
}
