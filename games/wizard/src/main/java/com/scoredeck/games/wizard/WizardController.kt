package com.scoredeck.games.wizard

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin state controller for the trick-taking card game Wizard.
 * Implements [GameController] so it plugs directly into `:apps:hub` (and any standalone Wizard app)
 * and syncs seamlessly over Bluetooth/WLAN via `:sync`.
 */
class WizardController(
    private val gameTitle: String = "Wizard"
) : GameController {

    companion object {
        const val GAME_ID = "wizard"
        const val MIN_PLAYERS = 3
        const val MAX_PLAYERS = 6
        const val DECK_CARD_COUNT = 60
        const val MAX_STANDARD_ROUNDS = 20
        const val EXACT_BID_BONUS = 20
        const val POINTS_PER_TRICK = 10
        const val PENALTY_PER_OFF_TRICK = 10

        /**
         * Official Wizard round count: 60 cards divided evenly among players
         * (3p = 20, 4p = 15, 5p = 12, 6p = 10), capped at 20 rounds for 2-player groups.
         */
        fun standardRoundCount(playerCount: Int): Int {
            if (playerCount <= 0) return 10
            return (DECK_CARD_COUNT / playerCount).coerceIn(1, MAX_STANDARD_ROUNDS)
        }

        /** Suggested round-count presets for the match launcher based on group size. */
        fun roundCountPresets(playerCount: Int): List<Int> {
            val full = standardRoundCount(playerCount)
            val shorter = listOf(10, 7, 5).filter { it < full }
            return listOf(full) + shorter
        }
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<WizardMatch?>(null)
    val match: StateFlow<WizardMatch?> = _match.asStateFlow()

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
            totalRounds = standardRoundCount(group.players.size),
            bidRule = WizardBidRule.STANDARD
        )
    }

    fun startMatch(
        group: PlayerGroup,
        totalRounds: Int = standardRoundCount(group.players.size),
        bidRule: WizardBidRule = WizardBidRule.STANDARD
    ) {
        val players = group.players.map(WizardPlayer::fromCore)
        val safeRounds = totalRounds.coerceIn(1, standardRoundCount(players.size))
        updateMatch {
            WizardMatch(
                groupName = group.name,
                totalRounds = safeRounds,
                bidRule = bidRule,
                players = players,
                previousScores = players.associate { it.id to 0 },
                currentEntries = players.associate { it.id to WizardPlayerEntry() },
                round = 1,
                phase = WizardRoundPhase.BIDDING,
                isFinished = false,
                history = emptyList()
            )
        }
    }

    fun setBid(playerId: String, bid: Int?) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            if (bid != null && bid !in 0..current.round) return@updateMatch current

            // Enforce Hook Rule when dealer is selecting against all other completed bids
            if (bid != null && playerId == current.dealerId) {
                val forbidden = current.forbiddenDealerBid()
                if (forbidden != null && bid == forbidden) {
                    return@updateMatch current
                }
            }

            val oldEntry = current.entryOf(playerId)
            if (oldEntry.bid == bid) return@updateMatch current

            val newEntry = oldEntry.copy(bid = bid)
            val updatedEntries = current.currentEntries + (playerId to newEntry)
            current.copy(currentEntries = updatedEntries)
        }
    }

    fun setTricks(playerId: String, tricks: Int?) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            if (tricks != null && tricks !in 0..current.round) return@updateMatch current

            val oldEntry = current.entryOf(playerId)
            if (oldEntry.tricks == tricks) return@updateMatch current

            val newEntry = oldEntry.copy(tricks = tricks)
            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    fun setPhase(phase: WizardRoundPhase) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished) return@updateMatch current
            if (current.phase == phase) return@updateMatch current
            if (phase == WizardRoundPhase.TRICKS && !current.canProceedToTricks) {
                return@updateMatch current
            }
            current.copy(phase = phase)
        }
    }

    fun nextRound() {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (!current.canCommitRound) return@updateMatch current

            val bookedEntries = current.players.associate { it.id to current.entryOf(it.id) }
            val roundDeltas = current.players.associate { it.id to (current.roundScore(it.id) ?: 0) }
            val nextPreviousScores = current.players.associate { it.id to current.totalScore(it.id) }
            val record = WizardRoundRecord(
                roundNumber = current.round,
                dealerId = current.dealerId,
                entries = bookedEntries,
                deltas = roundDeltas
            )
            val updatedHistory = listOf(record) + current.history
            val emptyEntries = current.players.associate { it.id to WizardPlayerEntry() }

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
                    phase = WizardRoundPhase.BIDDING,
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
            val lastDelta = lastRecord.deltas[player.id] ?: 0
            player.id to (currentPrev - lastDelta)
        }
        val restoredEntries = current.players.associate { player ->
            player.id to (lastRecord.entries[player.id] ?: WizardPlayerEntry())
        }
        updateMatch {
            current.copy(
                round = lastRecord.roundNumber,
                phase = WizardRoundPhase.TRICKS,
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
                currentEntries = current.players.associate { it.id to WizardPlayerEntry() },
                round = 1,
                phase = WizardRoundPhase.BIDDING,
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
        _match.value?.let(WizardSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = WizardSyncCodec.decodeMatch(snapshotJson) ?: return false
        setMatch(decoded, bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = WizardSyncCodec.decodeAction(actionJson) ?: return false
        when (action.type) {
            WizardActionType.SET_BID -> {
                val pid = action.playerId ?: return false
                setBid(pid, action.value)
            }

            WizardActionType.SET_TRICKS -> {
                val pid = action.playerId ?: return false
                setTricks(pid, action.value)
            }

            WizardActionType.SET_PHASE -> {
                val phase = action.phase ?: return false
                setPhase(phase)
            }

            WizardActionType.NEXT_ROUND -> nextRound()
            WizardActionType.PREVIOUS_ROUND -> previousRound()
            WizardActionType.REMATCH -> rematch()
        }
        return true
    }

    private fun updateMatch(transform: (WizardMatch?) -> WizardMatch?) {
        val prev = _match.value
        val next = transform(prev)
        if (next === prev) return
        setMatch(next, bumpVersion = true)
    }

    private fun setMatch(next: WizardMatch?, bumpVersion: Boolean) {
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
