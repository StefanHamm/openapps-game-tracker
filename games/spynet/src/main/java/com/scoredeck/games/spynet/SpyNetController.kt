package com.scoredeck.games.spynet

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SpyNetController(
    private val gameTitle: String = "SpyNet"
) : GameController {

    companion object {
        const val GAME_ID = "spynet"
        const val DEFAULT_TARGET_SCORE = 100
        const val MAX_PLAYERS = 12
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<SpyNetMatch?>(null)
    val match: StateFlow<SpyNetMatch?> = _match.asStateFlow()

    private val _stateVersion = MutableStateFlow(0L)
    override val stateVersion: StateFlow<Long> = _stateVersion.asStateFlow()

    private val _hasActiveMatch = MutableStateFlow(false)
    override val hasActiveMatch: StateFlow<Boolean> = _hasActiveMatch.asStateFlow()

    private val _currentRound = MutableStateFlow<Int?>(null)
    override val currentRound: StateFlow<Int?> = _currentRound.asStateFlow()

    private val _activeGroupName = MutableStateFlow<String?>(null)
    override val activeGroupName: StateFlow<String?> = _activeGroupName.asStateFlow()

    private val _castScoreboard = MutableStateFlow<CastScoreboardState?>(null)
    override val castScoreboard: StateFlow<CastScoreboardState?> = _castScoreboard.asStateFlow()

    override fun startMatch(group: PlayerGroup) {
        startMatch(group = group, targetScore = DEFAULT_TARGET_SCORE)
    }

    fun startMatch(group: PlayerGroup, targetScore: Int?) {
        _match.value = SpyNetMatch(
            groupName = group.name,
            targetScore = targetScore,
            players = group.players.map(SpyNetPlayer::fromCore),
            scores = group.players.associate { it.id to 0 },
            roundDeltas = group.players.associate { it.id to 0 },
            round = 1
        )
        refreshMeta(bumpVersion = true)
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
        refreshMeta(bumpVersion = true)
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
        refreshMeta(bumpVersion = true)
    }

    fun nextRound() {
        _match.update { current ->
            current ?: return@update null
            val record = SpyNetRoundRecord(
                roundNumber = current.round,
                deltas = current.players.associate { it.id to (current.roundDeltas[it.id] ?: 0) }
            )
            current.copy(
                round = current.round + 1,
                roundDeltas = current.players.associate { it.id to 0 },
                history = listOf(record) + current.history
            )
        }
        refreshMeta(bumpVersion = true)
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
        refreshMeta(bumpVersion = true)
    }

    override fun endMatch() {
        _match.value = null
        refreshMeta(bumpVersion = true)
    }

    override fun buildCompletedMatchRecord(completedAtEpochMs: Long): CompletedMatchRecord? =
        _match.value?.toMatchRecord(
            gameTitle = gameTitle,
            completedAtEpochMs = completedAtEpochMs,
            isLive = false
        )

    override fun buildLiveMatchSnapshot(): CompletedMatchRecord? =
        _match.value?.toMatchRecord(
            gameTitle = gameTitle,
            completedAtEpochMs = System.currentTimeMillis(),
            isLive = true
        )

    override fun exportSyncSnapshotJson(): String? =
        _match.value?.let(SpyNetSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = SpyNetSyncCodec.decodeMatch(snapshotJson) ?: return false
        _match.value = decoded
        refreshMeta(bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = SpyNetSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            SpyNetActionType.ADD_POINTS -> {
                val playerId = action.playerId ?: return false
                val points = action.points ?: return false
                addPoints(playerId, points)
            }
            SpyNetActionType.PREVIOUS_ROUND -> previousRound()
            SpyNetActionType.NEXT_ROUND -> nextRound()
            SpyNetActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun refreshMeta(bumpVersion: Boolean) {
        val match = _match.value
        _hasActiveMatch.value = match != null
        _currentRound.value = match?.round
        _activeGroupName.value = match?.groupName
        _castScoreboard.value = match?.toCastScoreboard(gameTitle)
        if (bumpVersion) {
            _stateVersion.update { it + 1L }
        }
    }
}
