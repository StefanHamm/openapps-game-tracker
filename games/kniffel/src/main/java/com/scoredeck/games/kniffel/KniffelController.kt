package com.scoredeck.games.kniffel

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for the dice game Kniffel.
 * Implements [GameController] so it plugs directly into both `:apps:kniffel` and `:apps:hub`,
 * and syncs over Bluetooth/WLAN via `:sync`.
 */
class KniffelController(
    private val gameTitle: String = "Kniffel"
) : GameController {

    companion object {
        const val GAME_ID = "kniffel"
        const val MIN_PLAYERS = 1
        const val UNDO_LIMIT = 40
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<KniffelMatch?>(null)
    val match: StateFlow<KniffelMatch?> = _match.asStateFlow()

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
        val players = group.players.map(KniffelPlayer::fromCore)
        updateMatch {
            KniffelMatch(
                groupName = group.name,
                players = players,
                sheets = players.associate { it.id to KniffelSheet() }
            )
        }
    }

    fun setScore(playerId: String, category: KniffelCategory, points: Int) {
        if (!category.isValid(points)) return
        editSheet(playerId, KniffelCellRef(playerId, category)) { it.withScore(category, points) }
    }

    fun clearScore(playerId: String, category: KniffelCategory) {
        editSheet(playerId, KniffelCellRef(playerId, category)) { it.withoutScore(category) }
    }

    fun setExtraKniffels(playerId: String, count: Int) {
        editSheet(playerId, KniffelCellRef(playerId, null)) { it.withExtraKniffels(count) }
    }

    fun adjustExtraKniffels(playerId: String, delta: Int) {
        val current = _match.value?.sheetOf(playerId)?.extraKniffels ?: return
        setExtraKniffels(playerId, current + delta)
    }

    fun undo() {
        updateMatch { current ->
            current ?: return@updateMatch null
            val op = current.undoStack.lastOrNull() ?: return@updateMatch current
            current.copy(
                sheets = current.sheets + (op.playerId to op.previousSheet),
                undoStack = current.undoStack.dropLast(1),
                lastEdit = null
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                sheets = current.players.associate { it.id to KniffelSheet() },
                undoStack = emptyList(),
                lastEdit = null
            )
        }
    }

    override fun endMatch() {
        updateMatch { null }
    }

    private fun editSheet(
        playerId: String,
        cell: KniffelCellRef,
        transform: (KniffelSheet) -> KniffelSheet
    ) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val before = current.sheetOf(playerId)
            val after = transform(before)
            if (after == before) return@updateMatch current
            current.copy(
                sheets = current.sheets + (playerId to after),
                undoStack = (current.undoStack + KniffelUndoOp(playerId, before)).takeLast(UNDO_LIMIT),
                lastEdit = cell
            )
        }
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
        _match.value?.let(KniffelSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = KniffelSyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = KniffelSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            KniffelActionType.SET_SCORE -> {
                val pid = action.playerId ?: return false
                val cat = action.category ?: return false
                setScore(pid, cat, action.value)
            }

            KniffelActionType.CLEAR_SCORE -> {
                val pid = action.playerId ?: return false
                val cat = action.category ?: return false
                clearScore(pid, cat)
            }

            KniffelActionType.SET_EXTRA_KNIFFELS -> {
                val pid = action.playerId ?: return false
                setExtraKniffels(pid, action.value)
            }

            KniffelActionType.UNDO -> undo()
            KniffelActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun updateMatch(transform: (KniffelMatch?) -> KniffelMatch?) {
        val prev = _match.value
        val next = transform(prev)
        if (next === prev) return
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: KniffelMatch?, bumpVersion: Boolean) {
        _match.value = next
        _hasActiveMatch.value = next != null
        _currentRound.value = next?.round
        _activeGroupName.value = next?.groupName
        _castScoreboard.value = next?.toCastScoreboard(gameTitle)
        if (bumpVersion) {
            _stateVersion.update { it + 1L }
        }
    }
}
