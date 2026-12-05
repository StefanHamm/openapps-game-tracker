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
        const val EXTENDED_DECK_CARD_COUNT = 66
        const val MIN_ROUNDS = 1
        const val MAX_STANDARD_ROUNDS = 20
        const val MAX_EXTENDED_ROUNDS = 22
        const val MAX_CUSTOM_ROUNDS = 50
        const val MAX_CLOUD_ADJUSTMENT = 2
        const val EXACT_BID_BONUS = 20
        const val POINTS_PER_TRICK = 10
        const val PENALTY_PER_OFF_TRICK = 10

        const val EXTREME_COLORED_SEAL_PENALTY = 2
        const val EXTREME_BLACK_SEAL_PENALTY = 3
        const val EXTREME_WHITE_SEAL_PENALTY = 4
        const val EXTREME_BLACK_MAGICIAN_BASE_PENALTY = 4
        const val MAX_EXTREME_SEALS_PER_TYPE = 20

        /**
         * Official Wizard round count: 60 cards divided evenly among players
         * (3p = 20, 4p = 15, 5p = 12, 6p = 10), capped at 20 rounds for 2-player groups.
         */
        fun standardRoundCount(playerCount: Int): Int {
            if (playerCount <= 0) return 10
            return (DECK_CARD_COUNT / playerCount).coerceIn(MIN_ROUNDS, MAX_STANDARD_ROUNDS)
        }

        /**
         * Wizard Extended (Anniversary / 66-card) default round count
         * (3p = 22, 4p = 16, 5p = 13, 6p = 11).
         */
        fun extendedRoundCount(playerCount: Int): Int {
            if (playerCount <= 0) return 11
            return (EXTENDED_DECK_CARD_COUNT / playerCount).coerceIn(MIN_ROUNDS, MAX_EXTENDED_ROUNDS)
        }

        /**
         * Wizard Extreme default round count: two full dealer rotations
         * (3p = 6, 4p = 8, 5p = 10, 6p = 12).
         */
        fun extremeRoundCount(playerCount: Int): Int {
            if (playerCount <= 0) return 8
            return (playerCount * 2).coerceIn(MIN_ROUNDS, MAX_CUSTOM_ROUNDS)
        }

        fun defaultRoundCount(playerCount: Int, mode: WizardGameMode = WizardGameMode.STANDARD): Int =
            when (mode) {
                WizardGameMode.STANDARD -> standardRoundCount(playerCount)
                WizardGameMode.EXTENDED -> extendedRoundCount(playerCount)
                WizardGameMode.EXTREME -> extremeRoundCount(playerCount)
            }

        /** Suggested round-count presets for the match launcher based on group size and mode. */
        fun roundCountPresets(
            playerCount: Int,
            mode: WizardGameMode = WizardGameMode.STANDARD
        ): List<Int> = when (mode) {
            WizardGameMode.STANDARD -> {
                val full = standardRoundCount(playerCount)
                val shorter = listOf(10, 7, 5).filter { it < full }
                listOf(full) + shorter
            }

            WizardGameMode.EXTENDED -> {
                val extFull = extendedRoundCount(playerCount)
                val stdFull = standardRoundCount(playerCount)
                (listOf(extFull, stdFull) + listOf(10, 7, 5).filter { it < stdFull })
                    .distinct()
            }

            WizardGameMode.EXTREME -> {
                val twoCycles = extremeRoundCount(playerCount)
                val oneCycle = playerCount.coerceIn(MIN_ROUNDS, MAX_CUSTOM_ROUNDS)
                val threeCycles = (playerCount * 3).coerceIn(MIN_ROUNDS, MAX_CUSTOM_ROUNDS)
                listOf(twoCycles, oneCycle, threeCycles, 10)
                    .distinct()
                    .filter { it in MIN_ROUNDS..MAX_CUSTOM_ROUNDS }
            }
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
            bidRule = WizardBidRule.STANDARD,
            mode = WizardGameMode.STANDARD
        )
    }

    fun startMatch(
        group: PlayerGroup,
        totalRounds: Int? = null,
        bidRule: WizardBidRule = WizardBidRule.STANDARD,
        mode: WizardGameMode = WizardGameMode.STANDARD
    ) {
        val players = group.players.map(WizardPlayer::fromCore)
        val requestedRounds = totalRounds ?: defaultRoundCount(players.size, mode)
        val safeRounds = requestedRounds.coerceIn(MIN_ROUNDS, MAX_CUSTOM_ROUNDS)
        val safeBidRule = if (mode == WizardGameMode.EXTREME) WizardBidRule.STANDARD else bidRule
        updateMatch {
            WizardMatch(
                groupName = group.name,
                totalRounds = safeRounds,
                mode = mode,
                bidRule = safeBidRule,
                players = players,
                previousScores = players.associate { it.id to 0 },
                currentEntries = players.associate { it.id to WizardPlayerEntry() },
                round = 1,
                phase = WizardRoundPhase.BIDDING,
                bombedTricks = 0,
                isFinished = false,
                history = emptyList()
            )
        }
    }

    fun setBid(playerId: String, bid: Int?) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || current.isExtremeMode) return@updateMatch current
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

            val newEntry = oldEntry.copy(bid = bid, cloudAdjustment = 0)
            val updatedEntries = current.currentEntries + (playerId to newEntry)
            current.copy(currentEntries = updatedEntries)
        }
    }

    fun setTricks(playerId: String, tricks: Int?) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || current.isExtremeMode) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            if (tricks != null && tricks !in 0..current.effectiveRoundTricks) return@updateMatch current

            val oldEntry = current.entryOf(playerId)
            if (oldEntry.tricks == tricks) return@updateMatch current

            val newEntry = oldEntry.copy(tricks = tricks)
            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    fun setPhase(phase: WizardRoundPhase) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || current.isExtremeMode) return@updateMatch current
            if (current.phase == phase) return@updateMatch current
            if (phase == WizardRoundPhase.TRICKS && !current.canProceedToTricks) {
                return@updateMatch current
            }
            current.copy(phase = phase)
        }
    }

    /**
     * Wizard Extended (Bomb): sets how many tricks in the current round were destroyed by a Bomb.
     * Any player's entered tricks exceeding the reduced round trick count are clamped down.
     */
    fun setBombedTricks(bombedCount: Int) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || !current.isExtendedMode) return@updateMatch current
            val clamped = bombedCount.coerceIn(0, current.round)
            if (clamped == current.bombedTricks) return@updateMatch current
            val newMaxTricks = (current.round - clamped).coerceAtLeast(0)
            val adjustedEntries = current.currentEntries.mapValues { (_, entry) ->
                val t = entry.tricks
                if (t != null && t > newMaxTricks) entry.copy(tricks = newMaxTricks) else entry
            }
            current.copy(
                bombedTricks = clamped,
                currentEntries = adjustedEntries
            )
        }
    }

    /**
     * Wizard Extended (Cloud): sets a player's mid-round Cloud bid adjustment (-2..+2),
     * ensuring the effective bid remains within 0..round.
     */
    fun setCloudAdjustment(playerId: String, adjustment: Int) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || !current.isExtendedMode) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val oldEntry = current.entryOf(playerId)
            val baseBid = oldEntry.bid ?: return@updateMatch current
            val clampedAdj = adjustment.coerceIn(-MAX_CLOUD_ADJUSTMENT, MAX_CLOUD_ADJUSTMENT)
            if ((baseBid + clampedAdj) !in 0..current.round) return@updateMatch current
            if (oldEntry.cloudAdjustment == clampedAdj) return@updateMatch current
            current.copy(
                currentEntries = current.currentEntries + (
                    playerId to oldEntry.copy(cloudAdjustment = clampedAdj)
                )
            )
        }
    }

    /** Wizard Extended (Cloud): shifts a player's Cloud bid adjustment by [delta] (+1 or -1). */
    fun adjustCloudBid(playerId: String, delta: Int) {
        val current = _match.value ?: return
        val nextAdj = current.cloudAdjustmentOf(playerId) + delta
        setCloudAdjustment(playerId, nextAdj)
    }

    /**
     * Wizard Extreme: sets remaining seals for a player in the current round.
     * Setting any seal count > 0 clears the Black Magician role on that player.
     */
    fun setExtremeSeals(
        playerId: String,
        coloredSeals: Int,
        blackSeals: Int,
        whiteSeals: Int
    ) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || !current.isExtremeMode) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val c = coloredSeals.coerceIn(0, MAX_EXTREME_SEALS_PER_TYPE)
            val b = blackSeals.coerceIn(0, MAX_EXTREME_SEALS_PER_TYPE)
            val w = whiteSeals.coerceIn(0, MAX_EXTREME_SEALS_PER_TYPE)
            val oldEntry = current.entryOf(playerId)
            val nextBlackMagician = if (c > 0 || b > 0 || w > 0) false else oldEntry.isBlackMagician
            val newEntry = oldEntry.copy(
                coloredSeals = c,
                blackSeals = b,
                whiteSeals = w,
                isBlackMagician = nextBlackMagician
            )
            if (newEntry == oldEntry) return@updateMatch current
            current.copy(currentEntries = current.currentEntries + (playerId to newEntry))
        }
    }

    /**
     * Wizard Extreme: toggles the exclusive Black Magician role for a player in the current round.
     * Assigning it to one player clears it from any other player and zeroes the assignee's seals.
     */
    fun toggleBlackMagician(playerId: String) {
        updateMatch { current ->
            current ?: return@updateMatch null
            if (current.isFinished || !current.isExtremeMode) return@updateMatch current
            if (current.players.none { it.id == playerId }) return@updateMatch current
            val currentlyAssigned = current.entryOf(playerId).isBlackMagician
            val updatedEntries = current.players.associate { player ->
                val entry = current.entryOf(player.id)
                val updated = when {
                    player.id == playerId && currentlyAssigned -> entry.copy(isBlackMagician = false)
                    player.id == playerId -> entry.copy(
                        coloredSeals = 0,
                        blackSeals = 0,
                        whiteSeals = 0,
                        isBlackMagician = true
                    )
                    entry.isBlackMagician -> entry.copy(isBlackMagician = false)
                    else -> entry
                }
                player.id to updated
            }
            current.copy(currentEntries = updatedEntries)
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
                bombedTricks = if (current.isExtendedMode) current.bombedTricks else 0,
                entries = bookedEntries,
                deltas = roundDeltas
            )
            val updatedHistory = listOf(record) + current.history
            val emptyEntries = current.players.associate { it.id to WizardPlayerEntry() }

            if (current.isFinalRound) {
                current.copy(
                    previousScores = nextPreviousScores,
                    currentEntries = emptyEntries,
                    bombedTricks = 0,
                    isFinished = true,
                    history = updatedHistory
                )
            } else {
                current.copy(
                    round = current.round + 1,
                    phase = WizardRoundPhase.BIDDING,
                    previousScores = nextPreviousScores,
                    currentEntries = emptyEntries,
                    bombedTricks = 0,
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
                phase = if (current.isExtremeMode) WizardRoundPhase.BIDDING else WizardRoundPhase.TRICKS,
                bombedTricks = lastRecord.bombedTricks,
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
                bombedTricks = 0,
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

            WizardActionType.SET_BOMBED_TRICKS -> {
                val count = action.value ?: return false
                setBombedTricks(count)
            }

            WizardActionType.SET_CLOUD_ADJUSTMENT -> {
                val pid = action.playerId ?: return false
                val adj = action.value ?: return false
                setCloudAdjustment(pid, adj)
            }

            WizardActionType.SET_EXTREME_SEALS -> {
                val pid = action.playerId ?: return false
                val current = _match.value?.entryOf(pid) ?: WizardPlayerEntry()
                setExtremeSeals(
                    playerId = pid,
                    coloredSeals = action.coloredSeals ?: current.coloredSeals,
                    blackSeals = action.blackSeals ?: current.blackSeals,
                    whiteSeals = action.whiteSeals ?: current.whiteSeals
                )
            }

            WizardActionType.TOGGLE_BLACK_MAGICIAN -> {
                val pid = action.playerId ?: return false
                toggleBlackMagician(pid)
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
