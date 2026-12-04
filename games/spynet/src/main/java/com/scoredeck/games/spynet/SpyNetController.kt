package com.scoredeck.games.spynet

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class SpyNetController(
    private val gameTitle: String = "SpyNet"
) : GameController {

    companion object {
        const val GAME_ID = "spynet"
        const val MIN_PLAYERS = SpyNetRules.MIN_PLAYERS
        const val MAX_PLAYERS = SpyNetRules.MAX_PLAYERS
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
        startMatch(group = group, partnerId = null)
    }

    fun startMatch(group: PlayerGroup, partnerId: String?) {
        val source = group.players
        if (source.size !in SpyNetRules.MIN_PLAYERS..SpyNetRules.MAX_PLAYERS) return

        val teams = source.size == SpyNetRules.TEAM_PLAYERS
        val anchorId = source.first().id
        val resolvedPartnerId = if (teams) {
            source.firstOrNull { it.id == partnerId && it.id != anchorId }?.id ?: source[1].id
        } else {
            null
        }
        val boards = source.map { player ->
            val teamId = when {
                !teams -> null
                player.id == anchorId || player.id == resolvedPartnerId -> SpyNetRules.TEAM_A
                else -> SpyNetRules.TEAM_B
            }
            SpyNetPlayer(
                id = player.id,
                name = player.name,
                colorHex = player.colorHex,
                teamId = teamId
            )
        }
        _match.value = SpyNetMatch(
            groupName = group.name,
            mode = if (teams) SpyNetMode.TEAMS else SpyNetMode.SOLO,
            players = boards
        )
        refreshMeta(bumpVersion = true)
    }

    fun addMission(playerId: String, stars: Int, conditional: Boolean): Boolean {
        val current = _match.value ?: return false
        val mission = SpyNetMission(
            id = UUID.randomUUID().toString(),
            stars = stars,
            conditional = conditional,
            conditionMet = false
        )
        val updated = current.withMission(playerId, mission) ?: return false
        _match.value = updated
        refreshMeta(bumpVersion = true)
        return true
    }

    fun removeMission(playerId: String, missionId: String): Boolean {
        val current = _match.value ?: return false
        val updated = current.withoutMission(playerId, missionId) ?: return false
        _match.value = updated
        refreshMeta(bumpVersion = true)
        return true
    }

    fun toggleCondition(playerId: String, missionId: String): Boolean {
        val current = _match.value ?: return false
        val updated = current.withConditionToggled(playerId, missionId) ?: return false
        _match.value = updated
        refreshMeta(bumpVersion = true)
        return true
    }

    fun addFunding(playerId: String, delta: Int): Boolean {
        val current = _match.value ?: return false
        val updated = current.withFunding(playerId, delta) ?: return false
        _match.value = updated
        refreshMeta(bumpVersion = true)
        return true
    }

    fun rematch(): Boolean {
        val current = _match.value ?: return false
        _match.value = current.resetScores()
        refreshMeta(bumpVersion = true)
        return true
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
        return when (action.type) {
            SpyNetActionType.ADD_MISSION -> {
                val playerId = action.playerId ?: return false
                val stars = action.stars ?: return false
                addMission(playerId, stars, action.conditional == true)
            }
            SpyNetActionType.REMOVE_MISSION -> {
                val playerId = action.playerId ?: return false
                val missionId = action.missionId ?: return false
                removeMission(playerId, missionId)
            }
            SpyNetActionType.TOGGLE_CONDITION -> {
                val playerId = action.playerId ?: return false
                val missionId = action.missionId ?: return false
                toggleCondition(playerId, missionId)
            }
            SpyNetActionType.ADD_FUNDING -> {
                val playerId = action.playerId ?: return false
                val delta = action.fundingDelta ?: return false
                addFunding(playerId, delta)
            }
            SpyNetActionType.REMATCH -> rematch()
        }
    }

    private fun refreshMeta(bumpVersion: Boolean) {
        val match = _match.value
        _hasActiveMatch.value = match != null
        _currentRound.value = null
        _activeGroupName.value = match?.groupName
        _castScoreboard.value = match?.toCastScoreboard(gameTitle)
        if (bumpVersion) {
            _stateVersion.update { it + 1L }
        }
    }
}
