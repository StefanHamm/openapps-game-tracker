package com.scoredeck.games.skyjo

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for Skyjo (Classic & Action).
 *
 * Implements [GameController] so it plugs directly into both `:apps:skyjo` and `:apps:hub`,
 * and syncs seamlessly over Bluetooth/WLAN via `:sync`.
 */
class SkyjoController(
    private val gameTitle: String = "Skyjo"
) : GameController {

    companion object {
        const val GAME_ID = "skyjo"
        const val DEFAULT_TARGET_SCORE = 100
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 8
        const val MIN_CARD_VALUE = -2
        const val MAX_CARD_VALUE = 12
        const val MAX_GRID_CARDS = 12
        const val STAR_LINE_3_BONUS = 10
        const val STAR_LINE_4_BONUS = 15
        const val MAX_STAR_LINES_3 = 4
        const val MAX_STAR_LINES_4 = 3
        const val MIN_MANUAL_SCORE = -999
        const val MAX_MANUAL_SCORE = 999
        val CARD_VALUES: List<Int> = (MIN_CARD_VALUE..MAX_CARD_VALUE).toList()
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<SkyjoMatch?>(null)
    val match: StateFlow<SkyjoMatch?> = _match.asStateFlow()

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
            variant = SkyjoVariant.CLASSIC,
            doubleOnTie = true
        )
    }

    fun startMatch(
        group: PlayerGroup,
        targetScore: Int? = DEFAULT_TARGET_SCORE,
        variant: SkyjoVariant = SkyjoVariant.CLASSIC,
        doubleOnTie: Boolean = true
    ) {
        val players = group.players.map(SkyjoPlayer::fromCore)
        updateMatch {
            SkyjoMatch(
                groupName = group.name,
                targetScore = targetScore,
                variant = variant,
                doubleOnTie = doubleOnTie,
                players = players,
                previousScores = players.associate { it.id to 0 },
                currentEntries = players.associate { it.id to SkyjoRoundEntry() },
                currentFinisherId = null,
                round = 1
            )
        }
    }

    /** Sets a direct numeric round score (from Quick Score keypad). Pass null to clear. */
    fun setManualScore(playerId: String, score: Int?) {
        mutatePlayerEntry(playerId) { _, _ ->
            if (score == null) {
                SkyjoRoundEntry()
            } else {
                SkyjoRoundEntry(manualScore = score.coerceIn(MIN_MANUAL_SCORE, MAX_MANUAL_SCORE))
            }
        }
    }

    /** Appends one card from the Skyjo deck (-2..12) to a player's round tally. */
    fun addCard(playerId: String, cardValue: Int) {
        if (cardValue !in MIN_CARD_VALUE..MAX_CARD_VALUE) return
        mutatePlayerEntry(playerId) { _, entry ->
            val baseCards = if (entry.manualScore != null) emptyList() else entry.cards
            if (baseCards.size >= MAX_GRID_CARDS) return@mutatePlayerEntry null
            entry.copy(
                manualScore = null,
                cards = baseCards + cardValue,
                isClearedZero = false
            )
        }
    }

    /** Removes the most recently added card from a player's card tally. */
    fun removeLastCard(playerId: String) {
        mutatePlayerEntry(playerId) { _, entry ->
            if (entry.manualScore != null || entry.cards.isEmpty()) return@mutatePlayerEntry null
            entry.copy(cards = entry.cards.dropLast(1))
        }
    }

    /** Removes one copy of [cardValue] from a player's card tally. */
    fun removeCardValue(playerId: String, cardValue: Int) {
        mutatePlayerEntry(playerId) { _, entry ->
            val idx = entry.cards.lastIndexOf(cardValue)
            if (idx < 0) return@mutatePlayerEntry null
            val next = entry.cards.toMutableList().apply { removeAt(idx) }
            entry.copy(cards = next)
        }
    }

    /** Adjusts the count of completed 3-star lines (-10 each) in Skyjo Action mode. */
    fun adjustStarLine3(playerId: String, delta: Int) {
        if (delta == 0) return
        mutatePlayerEntry(playerId) { match, entry ->
            if (!match.variant.hasActionBonuses) return@mutatePlayerEntry null
            val baseCount = if (entry.manualScore != null) 0 else entry.starLines3
            val nextCount = (baseCount + delta).coerceIn(0, MAX_STAR_LINES_3)
            if (nextCount == entry.starLines3 && entry.manualScore == null) return@mutatePlayerEntry null
            entry.copy(
                manualScore = null,
                starLines3 = nextCount,
                isClearedZero = false
            )
        }
    }

    /** Adjusts the count of completed 4-star lines (-15 each) in Skyjo Action mode. */
    fun adjustStarLine4(playerId: String, delta: Int) {
        if (delta == 0) return
        mutatePlayerEntry(playerId) { match, entry ->
            if (!match.variant.hasActionBonuses) return@mutatePlayerEntry null
            val baseCount = if (entry.manualScore != null) 0 else entry.starLines4
            val nextCount = (baseCount + delta).coerceIn(0, MAX_STAR_LINES_4)
            if (nextCount == entry.starLines4 && entry.manualScore == null) return@mutatePlayerEntry null
            entry.copy(
                manualScore = null,
                starLines4 = nextCount,
                isClearedZero = false
            )
        }
    }

    /** Explicitly records 0 points for a player who cleared their entire grid. */
    fun markClearedZero(playerId: String) {
        mutatePlayerEntry(playerId) { _, _ ->
            SkyjoRoundEntry(isClearedZero = true)
        }
    }

    /** Clears all entered round score/cards for a player. */
    fun clearEntry(playerId: String) {
        mutatePlayerEntry(playerId) { _, entry ->
            if (entry.isEmpty) return@mutatePlayerEntry null
            SkyjoRoundEntry()
        }
    }

    /** Marks or unmarks the player who ended the current round (triggered final turns). */
    fun toggleFinisher(playerId: String) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val nextFinisher = if (current.currentFinisherId == playerId) null else playerId
            current.copy(currentFinisherId = nextFinisher)
        }
    }

    fun previousRound() {
        val current = _match.value ?: return
        val lastRecord = current.history.firstOrNull() ?: return
        val restoredPreviousScores = current.players.associate { player ->
            val currentPrev = current.previousScores[player.id] ?: 0
            val lastDelta = lastRecord.deltas[player.id] ?: 0
            player.id to (currentPrev - lastDelta)
        }
        val restoredEntries = current.players.associate { player ->
            val restored = lastRecord.entries[player.id]
                ?: SkyjoRoundEntry(manualScore = lastRecord.rawScores[player.id] ?: 0)
            player.id to restored
        }
        updateMatch {
            current.copy(
                round = lastRecord.roundNumber,
                previousScores = restoredPreviousScores,
                currentEntries = restoredEntries,
                currentFinisherId = lastRecord.finisherId,
                history = current.history.drop(1)
            )
        }
    }

    fun nextRound() {
        updateMatch { current ->
            current ?: return@updateMatch null
            val bookedEntries = current.players.associate { it.id to current.entryOf(it.id) }
            val rawScores = current.players.associate { it.id to current.rawRoundScore(it.id) }
            val roundDeltas = current.players.associate {
                it.id to current.roundScore(it.id, treatUnenteredAsZero = true)
            }
            val doubledId = current.currentFinisherId?.takeIf {
                current.isDoubledInCurrentRound(it, treatUnenteredAsZero = true)
            }
            val nextPreviousScores = current.players.associate {
                it.id to ((current.previousScores[it.id] ?: 0) + (roundDeltas[it.id] ?: 0))
            }
            val record = SkyjoRoundRecord(
                roundNumber = current.round,
                rawScores = rawScores,
                deltas = roundDeltas,
                finisherId = current.currentFinisherId,
                doubledPlayerId = doubledId,
                entries = bookedEntries
            )
            current.copy(
                round = current.round + 1,
                previousScores = nextPreviousScores,
                currentEntries = current.players.associate { it.id to SkyjoRoundEntry() },
                currentFinisherId = null,
                history = listOf(record) + current.history
            )
        }
    }

    fun rematch() {
        updateMatch { current ->
            current ?: return@updateMatch null
            current.copy(
                previousScores = current.players.associate { it.id to 0 },
                currentEntries = current.players.associate { it.id to SkyjoRoundEntry() },
                currentFinisherId = null,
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
        _match.value?.let(SkyjoSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = SkyjoSyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = SkyjoSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            SkyjoActionType.SET_MANUAL_SCORE -> {
                val pid = action.playerId ?: return false
                setManualScore(pid, action.value)
            }

            SkyjoActionType.ADD_CARD -> {
                val pid = action.playerId ?: return false
                val card = action.value ?: return false
                addCard(pid, card)
            }

            SkyjoActionType.REMOVE_LAST_CARD -> {
                val pid = action.playerId ?: return false
                removeLastCard(pid)
            }

            SkyjoActionType.REMOVE_CARD_VALUE -> {
                val pid = action.playerId ?: return false
                val card = action.value ?: return false
                removeCardValue(pid, card)
            }

            SkyjoActionType.ADJUST_STAR_LINE_3 -> {
                val pid = action.playerId ?: return false
                val delta = action.value ?: return false
                adjustStarLine3(pid, delta)
            }

            SkyjoActionType.ADJUST_STAR_LINE_4 -> {
                val pid = action.playerId ?: return false
                val delta = action.value ?: return false
                adjustStarLine4(pid, delta)
            }

            SkyjoActionType.MARK_CLEARED_ZERO -> {
                val pid = action.playerId ?: return false
                markClearedZero(pid)
            }

            SkyjoActionType.CLEAR_ENTRY -> {
                val pid = action.playerId ?: return false
                clearEntry(pid)
            }

            SkyjoActionType.TOGGLE_FINISHER -> {
                val pid = action.playerId ?: return false
                toggleFinisher(pid)
            }

            SkyjoActionType.PREVIOUS_ROUND -> previousRound()
            SkyjoActionType.NEXT_ROUND -> nextRound()
            SkyjoActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun mutatePlayerEntry(
        playerId: String,
        transform: (SkyjoMatch, SkyjoRoundEntry) -> SkyjoRoundEntry?
    ) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val oldEntry = current.entryOf(playerId)
            val newEntry = transform(current, oldEntry) ?: return@updateMatch current
            if (newEntry == oldEntry) return@updateMatch current
            current.copy(
                currentEntries = current.currentEntries + (playerId to newEntry)
            )
        }
    }

    private fun updateMatch(transform: (SkyjoMatch?) -> SkyjoMatch?) {
        val next = transform(_match.value)
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: SkyjoMatch?, bumpVersion: Boolean) {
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
