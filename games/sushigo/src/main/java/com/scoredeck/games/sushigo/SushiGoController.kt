package com.scoredeck.games.sushigo

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for Sushi Go! and Sushi Go Party!.
 * Implements [GameController] so it plugs directly into both `:apps:sushigo` and `:apps:hub`,
 * and syncs seamlessly over Bluetooth/WLAN via `:sync`.
 */
class SushiGoController(
    private val gameTitle: String = "Sushi Go!"
) : GameController {

    companion object {
        const val GAME_ID = "sushigo"
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 5
        const val PARTY_MAX_PLAYERS = 8
        const val TOTAL_ROUNDS = 3
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<SushiGoMatch?>(null)
    val match: StateFlow<SushiGoMatch?> = _match.asStateFlow()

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
        startMatch(group = group, mode = SushiGoGameMode.CLASSIC, menu = SushiGoPartyMenu.CLASSIC)
    }

    fun startMatch(
        group: PlayerGroup,
        mode: SushiGoGameMode,
        menu: SushiGoPartyMenu = if (mode == SushiGoGameMode.PARTY) {
            SushiGoPartyMenu.DEFAULT_PARTY
        } else {
            SushiGoPartyMenu.CLASSIC
        }
    ) {
        val players = group.players.map(SushiGoPlayer::fromCore)
        val resolvedMenu = when (mode) {
            SushiGoGameMode.CLASSIC -> SushiGoPartyMenu.CLASSIC
            SushiGoGameMode.PARTY -> {
                val normalized = menu.normalized()
                if (normalized.isValid) normalized else SushiGoPartyMenu.DEFAULT_PARTY
            }
        }
        updateMatch {
            SushiGoMatch(
                groupName = group.name,
                totalRounds = TOTAL_ROUNDS,
                players = players,
                previousScores = players.associate { it.id to 0 },
                currentEntries = players.associate { it.id to SushiGoRoundEntry() },
                round = 1,
                isFinished = false,
                history = emptyList(),
                mode = mode,
                menu = resolvedMenu
            )
        }
    }

    fun adjustCard(playerId: String, cardType: SushiGoCardType, delta: Int) {
        if (delta == 0) return
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current

            val oldEntry = current.entryOf(playerId)
            val newEntry = oldEntry.adjusted(cardType, delta)
            if (newEntry == oldEntry) return@updateMatch current

            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    fun setCardCount(playerId: String, cardType: SushiGoCardType, count: Int) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current

            val oldEntry = current.entryOf(playerId)
            val newEntry = oldEntry.withCount(cardType, count)
            if (newEntry == oldEntry) return@updateMatch current

            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    fun clearPlayerRound(playerId: String) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current

            val oldEntry = current.entryOf(playerId)
            if (oldEntry.isEmpty) return@updateMatch current

            current.copy(currentEntries = current.currentEntries + (playerId to SushiGoRoundEntry()))
        }
    }

    fun nextRound() {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current

            val bookedEntries = current.players.associate { it.id to current.entryOf(it.id) }
            val rollBonuses = current.currentRollBonuses()
            val makiBonuses = if (current.activeRoll == SushiGoRollType.MAKI) {
                rollBonuses
            } else {
                emptyMap()
            }
            val edamameBonuses = current.currentEdamameBonuses()
            val roundDeltas = current.players.associate { p ->
                p.id to (
                    bookedEntries.getValue(p.id).individualPoints +
                        (rollBonuses[p.id] ?: 0) +
                        (edamameBonuses[p.id] ?: 0)
                    )
            }
            val nextPreviousScores = current.players.associate { p ->
                p.id to ((current.previousScores[p.id] ?: 0) + (roundDeltas[p.id] ?: 0))
            }
            val record = SushiGoRoundRecord(
                roundNumber = current.round,
                entries = bookedEntries,
                makiBonuses = makiBonuses,
                roundDeltas = roundDeltas,
                rollBonuses = rollBonuses,
                edamameBonuses = edamameBonuses
            )
            val updatedHistory = listOf(record) + current.history
            val emptyEntries = current.players.associate { it.id to SushiGoRoundEntry() }

            if (current.isFinalRound) {
                current.copy(
                    previousScores = nextPreviousScores,
                    currentEntries = emptyEntries,
                    isFinished = true,
                    history = updatedHistory
                )
            } else {
                current.copy(
                    round = current.round + 1,
                    previousScores = nextPreviousScores,
                    currentEntries = emptyEntries,
                    isFinished = false,
                    history = updatedHistory
                )
            }
        }
    }

    fun previousRound() {
        val current = _match.value ?: return
        val lastRecord = current.history.firstOrNull() ?: return
        val restoredPreviousScores = current.players.associate { player ->
            val currentPrev = current.previousScores[player.id] ?: 0
            val lastDelta = lastRecord.roundDeltas[player.id] ?: 0
            player.id to (currentPrev - lastDelta)
        }
        val restoredEntries = current.players.associate { player ->
            player.id to (lastRecord.entries[player.id] ?: SushiGoRoundEntry())
        }
        updateMatch {
            current.copy(
                round = lastRecord.roundNumber,
                isFinished = false,
                previousScores = restoredPreviousScores,
                currentEntries = restoredEntries,
                history = current.history.drop(1)
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                previousScores = current.players.associate { it.id to 0 },
                currentEntries = current.players.associate { it.id to SushiGoRoundEntry() },
                round = 1,
                isFinished = false,
                history = emptyList()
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
        _match.value?.let(SushiGoSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = SushiGoSyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = SushiGoSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            SushiGoActionType.ADJUST_CARD -> {
                val pid = action.playerId ?: return false
                val cardType = action.cardType ?: return false
                adjustCard(pid, cardType, action.value)
            }

            SushiGoActionType.SET_CARD_COUNT -> {
                val pid = action.playerId ?: return false
                val cardType = action.cardType ?: return false
                setCardCount(pid, cardType, action.value)
            }

            SushiGoActionType.CLEAR_PLAYER_ROUND -> {
                val pid = action.playerId ?: return false
                clearPlayerRound(pid)
            }

            SushiGoActionType.NEXT_ROUND -> nextRound()
            SushiGoActionType.PREVIOUS_ROUND -> previousRound()
            SushiGoActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun updateMatch(transform: (SushiGoMatch?) -> SushiGoMatch?) {
        val prev = _match.value
        val next = transform(prev)
        if (next === prev) return
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: SushiGoMatch?, bumpVersion: Boolean) {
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
