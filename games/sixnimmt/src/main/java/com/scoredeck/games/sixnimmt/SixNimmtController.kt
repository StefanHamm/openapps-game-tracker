package com.scoredeck.games.sixnimmt

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for 6 nimmt! (Classic & Tactics).
 *
 * Implements [GameController] so it plugs directly into both `:apps:sixnimmt` and `:apps:hub`,
 * and syncs seamlessly over Bluetooth/WLAN via `:sync`.
 */
class SixNimmtController(
    private val gameTitle: String = "6 nimmt!"
) : GameController {

    companion object {
        const val GAME_ID = "sixnimmt"
        const val DEFAULT_TARGET_SCORE = SixNimmtRules.OFFICIAL_LIMIT
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 10
        const val MAX_CARDS_PER_ROUND = 60
        const val MAX_MANUAL_SCORE = 999
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<SixNimmtMatch?>(null)
    val match: StateFlow<SixNimmtMatch?> = _match.asStateFlow()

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
        startMatch(
            group = group,
            targetScore = DEFAULT_TARGET_SCORE,
            variant = SixNimmtVariant.CLASSIC
        )
    }

    fun startMatch(
        group: PlayerGroup,
        targetScore: Int? = DEFAULT_TARGET_SCORE,
        variant: SixNimmtVariant = SixNimmtVariant.CLASSIC
    ) {
        val players = group.players.map(SixNimmtPlayer::fromCore)
        updateMatch {
            SixNimmtMatch(
                groupName = group.name,
                targetScore = targetScore,
                variant = variant,
                players = players,
                previousScores = players.associate { it.id to 0 },
                currentEntries = players.associate { it.id to SixNimmtRoundEntry() },
                round = 1,
                history = emptyList()
            )
        }
    }

    /** Sets a direct non-negative bullhead count (from Quick Score keypad). Pass null to clear. */
    fun setManualScore(playerId: String, score: Int?) {
        mutatePlayerEntry(playerId) { entry ->
            if (score == null) {
                SixNimmtRoundEntry()
            } else {
                SixNimmtRoundEntry(manualScore = score.coerceIn(0, MAX_MANUAL_SCORE))
            }
        }
    }

    /** Adds or subtracts bullheads directly in Quick Score mode (clamped at 0..999). */
    fun adjustManualDelta(playerId: String, delta: Int) {
        if (delta == 0) return
        mutatePlayerEntry(playerId) { entry ->
            val base = if (entry.isEntered) entry.bullheads() else 0
            val next = (base + delta).coerceIn(0, MAX_MANUAL_SCORE)
            if (entry.isEntered && next == base && entry.manualScore != null) return@mutatePlayerEntry null
            SixNimmtRoundEntry(manualScore = next)
        }
    }

    /** Appends one captured bullhead card (1, 2, 3, 5, or 7 bullheads) to a player's round tally. */
    fun addBullheadCard(playerId: String, bullheadValue: Int) {
        if (bullheadValue !in SixNimmtRules.BULLHEAD_TIERS) return
        mutatePlayerEntry(playerId) { entry ->
            val baseCards = if (entry.manualScore != null) emptyList() else entry.bullheadCards
            if (baseCards.size >= MAX_CARDS_PER_ROUND) return@mutatePlayerEntry null
            SixNimmtRoundEntry(
                manualScore = null,
                bullheadCards = baseCards + bullheadValue,
                isCleanZero = false
            )
        }
    }

    /** Removes the most recently tapped bullhead card from a player's round tally. */
    fun removeLastCard(playerId: String) {
        mutatePlayerEntry(playerId) { entry ->
            if (entry.manualScore != null || entry.bullheadCards.isEmpty()) return@mutatePlayerEntry null
            entry.copy(bullheadCards = entry.bullheadCards.dropLast(1))
        }
    }

    /** Removes one copy of a specific bullhead tier (1, 2, 3, 5, or 7) from a player's round tally. */
    fun removeCardTier(playerId: String, bullheadValue: Int) {
        mutatePlayerEntry(playerId) { entry ->
            val idx = entry.bullheadCards.lastIndexOf(bullheadValue)
            if (idx < 0) return@mutatePlayerEntry null
            val next = entry.bullheadCards.toMutableList().apply { removeAt(idx) }
            entry.copy(bullheadCards = next)
        }
    }

    /** Explicitly records 0 bullheads for a clean round. */
    fun markCleanZero(playerId: String) {
        mutatePlayerEntry(playerId) { _ ->
            SixNimmtRoundEntry(isCleanZero = true)
        }
    }

    /** Clears all entered bullheads/cards for a player in the current round. */
    fun clearEntry(playerId: String) {
        mutatePlayerEntry(playerId) { entry ->
            if (entry.isEmpty) return@mutatePlayerEntry null
            SixNimmtRoundEntry()
        }
    }

    fun previousRound() {
        val current = _match.value ?: return
        val lastRecord = current.history.firstOrNull() ?: return
        val restoredPreviousScores = current.players.associate { player ->
            val currentPrev = current.previousScores[player.id] ?: 0
            val lastDelta = lastRecord.deltas[player.id] ?: 0
            player.id to (currentPrev - lastDelta).coerceAtLeast(0)
        }
        val restoredEntries = current.players.associate { player ->
            val restored = lastRecord.entries[player.id]
                ?: SixNimmtRoundEntry(manualScore = lastRecord.deltas[player.id] ?: 0)
            player.id to restored
        }
        updateMatch {
            current.copy(
                round = lastRecord.roundNumber,
                previousScores = restoredPreviousScores,
                currentEntries = restoredEntries,
                history = current.history.drop(1)
            )
        }
    }

    fun nextRound() {
        updateMatch { current ->
            current ?: return@updateMatch null
            val bookedEntries = current.players.associate { it.id to current.entryOf(it.id) }
            val roundDeltas = current.players.associate { it.id to current.roundBullheads(it.id) }
            val nextPreviousScores = current.players.associate {
                it.id to ((current.previousScores[it.id] ?: 0) + (roundDeltas[it.id] ?: 0))
            }
            val record = SixNimmtRoundRecord(
                roundNumber = current.round,
                deltas = roundDeltas,
                entries = bookedEntries
            )
            current.copy(
                round = current.round + 1,
                previousScores = nextPreviousScores,
                currentEntries = current.players.associate { it.id to SixNimmtRoundEntry() },
                history = listOf(record) + current.history
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                previousScores = current.players.associate { it.id to 0 },
                currentEntries = current.players.associate { it.id to SixNimmtRoundEntry() },
                round = 1,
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
        _match.value?.let(SixNimmtSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = SixNimmtSyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = SixNimmtSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            SixNimmtActionType.SET_MANUAL_SCORE -> {
                val pid = action.playerId ?: return false
                setManualScore(pid, action.value)
            }

            SixNimmtActionType.ADJUST_MANUAL_DELTA -> {
                val pid = action.playerId ?: return false
                val delta = action.value ?: return false
                adjustManualDelta(pid, delta)
            }

            SixNimmtActionType.ADD_BULLHEAD_CARD -> {
                val pid = action.playerId ?: return false
                val tier = action.value ?: return false
                addBullheadCard(pid, tier)
            }

            SixNimmtActionType.REMOVE_LAST_CARD -> {
                val pid = action.playerId ?: return false
                removeLastCard(pid)
            }

            SixNimmtActionType.REMOVE_CARD_TIER -> {
                val pid = action.playerId ?: return false
                val tier = action.value ?: return false
                removeCardTier(pid, tier)
            }

            SixNimmtActionType.MARK_CLEAN_ZERO -> {
                val pid = action.playerId ?: return false
                markCleanZero(pid)
            }

            SixNimmtActionType.CLEAR_ENTRY -> {
                val pid = action.playerId ?: return false
                clearEntry(pid)
            }

            SixNimmtActionType.PREVIOUS_ROUND -> previousRound()
            SixNimmtActionType.NEXT_ROUND -> nextRound()
            SixNimmtActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun mutatePlayerEntry(
        playerId: String,
        transform: (SixNimmtRoundEntry) -> SixNimmtRoundEntry?
    ) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val oldEntry = current.entryOf(playerId)
            val newEntry = transform(oldEntry) ?: return@updateMatch current
            if (newEntry == oldEntry) return@updateMatch current
            current.copy(
                currentEntries = current.currentEntries + (playerId to newEntry)
            )
        }
    }

    private fun updateMatch(transform: (SixNimmtMatch?) -> SixNimmtMatch?) {
        val prev = _match.value
        val next = transform(prev)
        if (next === prev) return
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: SixNimmtMatch?, bumpVersion: Boolean) {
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
