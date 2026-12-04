package com.scoredeck.games.scrabble

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for tabletop Scrabble.
 * Implements [GameController] so it plugs directly into `:apps:hub` (and any future standalone app)
 * and syncs seamlessly over Bluetooth/WLAN via `:sync`.
 */
class ScrabbleController(
    private val gameTitle: String = "Scrabble"
) : GameController {

    companion object {
        const val GAME_ID = "scrabble"
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 4
        const val BINGO_BONUS = 50
        const val STALEMATE_SCORELESS_TURNS = 6
        const val MAX_WORD_LENGTH = 15
        const val MAX_SINGLE_TURN_POINTS = 2000
        const val MAX_RACK_POINTS = 100
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<ScrabbleMatch?>(null)
    val match: StateFlow<ScrabbleMatch?> = _match.asStateFlow()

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
        startMatch(group = group, tileSet = ScrabbleTileSet.ENGLISH)
    }

    fun startMatch(
        group: PlayerGroup,
        tileSet: ScrabbleTileSet = ScrabbleTileSet.ENGLISH
    ) {
        val players = group.players.map(ScrabblePlayer::fromCore)
        updateMatch {
            ScrabbleMatch(
                groupName = group.name,
                tileSet = tileSet,
                players = players,
                activePlayerIndex = 0,
                turns = emptyList(),
                phase = ScrabbleMatchPhase.PLAYING,
                rackDraftWentOutPlayerId = null,
                rackDraftPoints = players.associate { it.id to 0 },
                finalRackAdjustment = null
            )
        }
    }

    fun selectActivePlayer(playerId: String) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.PLAYING) return@updateMatch current
            val idx = current.players.indexOfFirst { it.id == playerId }
            if (idx < 0 || idx == current.activePlayerIndex) return@updateMatch current
            current.copy(activePlayerIndex = idx)
        }
    }

    fun recordPlay(
        playerId: String,
        points: Int,
        word: String = "",
        isBingo: Boolean = false
    ) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.PLAYING) return@updateMatch current
            val playerIndex = current.players.indexOfFirst { it.id == playerId }
            if (playerIndex < 0) return@updateMatch current

            val safePoints = points.coerceIn(0, MAX_SINGLE_TURN_POINTS)
            val cleanedWord = ScrabbleWordCalculator.sanitizeWordInput(word)
            if (safePoints == 0 && cleanedWord.isEmpty()) return@updateMatch current

            val nextTurnNumber = current.turns.size + 1
            val roundNumber = if (current.players.isEmpty()) 1 else (current.turns.size / current.players.size) + 1
            val record = ScrabbleTurnRecord(
                turnNumber = nextTurnNumber,
                roundNumber = roundNumber,
                playerId = playerId,
                kind = ScrabbleTurnKind.WORD,
                word = cleanedWord,
                points = safePoints,
                isBingo = isBingo
            )
            val nextIndex = if (current.players.isEmpty()) 0 else (playerIndex + 1) % current.players.size
            current.copy(
                turns = current.turns + record,
                activePlayerIndex = nextIndex
            )
        }
    }

    fun passTurn(playerId: String) {
        recordScorelessTurn(playerId, ScrabbleTurnKind.PASS)
    }

    fun swapTiles(playerId: String) {
        recordScorelessTurn(playerId, ScrabbleTurnKind.SWAP)
    }

    private fun recordScorelessTurn(playerId: String, kind: ScrabbleTurnKind) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.PLAYING) return@updateMatch current
            val playerIndex = current.players.indexOfFirst { it.id == playerId }
            if (playerIndex < 0) return@updateMatch current

            val nextTurnNumber = current.turns.size + 1
            val roundNumber = if (current.players.isEmpty()) 1 else (current.turns.size / current.players.size) + 1
            val record = ScrabbleTurnRecord(
                turnNumber = nextTurnNumber,
                roundNumber = roundNumber,
                playerId = playerId,
                kind = kind,
                word = "",
                points = 0,
                isBingo = false
            )
            val nextIndex = if (current.players.isEmpty()) 0 else (playerIndex + 1) % current.players.size
            current.copy(
                turns = current.turns + record,
                activePlayerIndex = nextIndex
            )
        }
    }

    fun undoLastTurn() {
        updateMatch { current ->
            current ?: return@updateMatch null
            when (current.phase) {
                ScrabbleMatchPhase.FINISHED -> {
                    current.copy(
                        phase = ScrabbleMatchPhase.END_GAME_RACKS,
                        finalRackAdjustment = null
                    )
                }

                ScrabbleMatchPhase.END_GAME_RACKS -> {
                    current.copy(phase = ScrabbleMatchPhase.PLAYING)
                }

                ScrabbleMatchPhase.PLAYING -> {
                    val lastTurn = current.turns.lastOrNull() ?: return@updateMatch current
                    val restoredIndex = current.players.indexOfFirst { it.id == lastTurn.playerId }
                        .takeIf { it >= 0 } ?: 0
                    current.copy(
                        turns = current.turns.dropLast(1),
                        activePlayerIndex = restoredIndex
                    )
                }
            }
        }
    }

    fun openEndGameRacks() {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.PLAYING) return@updateMatch current
            val lastTurn = current.turns.lastOrNull()
            val suggestedWinner = if (!current.isStalemateReached && lastTurn?.kind == ScrabbleTurnKind.WORD) {
                lastTurn.playerId
            } else {
                null
            }
            val cleanedDraft = current.players.associate { p ->
                p.id to if (p.id == suggestedWinner) 0 else (current.rackDraftPoints[p.id] ?: 0)
            }
            current.copy(
                phase = ScrabbleMatchPhase.END_GAME_RACKS,
                rackDraftWentOutPlayerId = suggestedWinner,
                rackDraftPoints = cleanedDraft
            )
        }
    }

    fun cancelEndGameRacks() {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.END_GAME_RACKS) return@updateMatch current
            current.copy(phase = ScrabbleMatchPhase.PLAYING)
        }
    }

    fun setWentOutPlayer(playerId: String?) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.END_GAME_RACKS) return@updateMatch current
            val validId = playerId?.takeIf { id -> current.players.any { it.id == id } }
            val updatedDraft = if (validId != null) {
                current.rackDraftPoints + (validId to 0)
            } else {
                current.rackDraftPoints
            }
            if (current.rackDraftWentOutPlayerId == validId && updatedDraft == current.rackDraftPoints) {
                return@updateMatch current
            }
            current.copy(
                rackDraftWentOutPlayerId = validId,
                rackDraftPoints = updatedDraft
            )
        }
    }

    fun setRemainingRackPoints(playerId: String, points: Int) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.END_GAME_RACKS) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val safePoints = points.coerceIn(0, MAX_RACK_POINTS)
            if (current.rackDraftWentOutPlayerId == playerId && safePoints > 0) {
                return@updateMatch current
            }
            if (current.rackDraftPoints[playerId] == safePoints) return@updateMatch current
            current.copy(rackDraftPoints = current.rackDraftPoints + (playerId to safePoints))
        }
    }

    fun finalizeMatch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.phase != ScrabbleMatchPhase.END_GAME_RACKS) return@updateMatch current
            val wentOut = current.rackDraftWentOutPlayerId?.takeIf { id ->
                current.players.any { it.id == id }
            }
            val normalizedRacks = current.players.associate { p ->
                p.id to if (p.id == wentOut) 0 else (current.rackDraftPoints[p.id] ?: 0).coerceIn(0, MAX_RACK_POINTS)
            }
            val deltas = current.copy(
                rackDraftWentOutPlayerId = wentOut,
                rackDraftPoints = normalizedRacks
            ).previewRackDeltas()

            current.copy(
                phase = ScrabbleMatchPhase.FINISHED,
                rackDraftWentOutPlayerId = wentOut,
                rackDraftPoints = normalizedRacks,
                finalRackAdjustment = ScrabbleRackAdjustment(
                    wentOutPlayerId = wentOut,
                    remainingRackPoints = normalizedRacks,
                    appliedDeltas = deltas
                )
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                activePlayerIndex = 0,
                turns = emptyList(),
                phase = ScrabbleMatchPhase.PLAYING,
                rackDraftWentOutPlayerId = null,
                rackDraftPoints = current.players.associate { it.id to 0 },
                finalRackAdjustment = null
            )
        }
    }

    override fun endMatch() {
        updateMatch { null }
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
        _match.value?.let(ScrabbleSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = ScrabbleSyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = ScrabbleSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            ScrabbleActionType.RECORD_PLAY -> {
                val pid = action.playerId ?: return false
                val pts = action.points ?: return false
                recordPlay(
                    playerId = pid,
                    points = pts,
                    word = action.word.orEmpty(),
                    isBingo = action.isBingo
                )
            }

            ScrabbleActionType.PASS_TURN -> {
                val pid = action.playerId ?: return false
                passTurn(pid)
            }

            ScrabbleActionType.SWAP_TILES -> {
                val pid = action.playerId ?: return false
                swapTiles(pid)
            }

            ScrabbleActionType.SELECT_ACTIVE_PLAYER -> {
                val pid = action.playerId ?: return false
                selectActivePlayer(pid)
            }

            ScrabbleActionType.UNDO_LAST_TURN -> undoLastTurn()
            ScrabbleActionType.OPEN_END_GAME -> openEndGameRacks()
            ScrabbleActionType.CANCEL_END_GAME -> cancelEndGameRacks()
            ScrabbleActionType.SET_WENT_OUT_PLAYER -> setWentOutPlayer(action.playerId)
            ScrabbleActionType.SET_REMAINING_RACK -> {
                val pid = action.playerId ?: return false
                val pts = action.points ?: return false
                setRemainingRackPoints(pid, pts)
            }

            ScrabbleActionType.FINALIZE_GAME -> finalizeMatch()
            ScrabbleActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun updateMatch(transform: (ScrabbleMatch?) -> ScrabbleMatch?) {
        val prev = _match.value
        val next = transform(prev)
        if (next === prev) return
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: ScrabbleMatch?, bumpVersion: Boolean) {
        _match.value = next
        _hasActiveMatch.value = next != null
        _currentRound.value = next?.currentRoundNumber
        _activeGroupName.value = next?.groupName
        _castScoreboard.value = next?.toCastScoreboard(gameTitle)
        if (bumpVersion) {
            _stateVersion.update { it + 1L }
        }
    }
}
