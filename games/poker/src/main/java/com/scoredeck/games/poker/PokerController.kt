package com.scoredeck.games.poker

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class PokerController(
    private val gameTitle: String = "Poker"
) : GameController {

    companion object {
        const val GAME_ID = "poker"
        const val MIN_PLAYERS = PokerRules.MIN_PLAYERS
        const val MAX_PLAYERS = PokerRules.MAX_PLAYERS
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<PokerMatch?>(null)
    val match: StateFlow<PokerMatch?> = _match.asStateFlow()

    private val undoStack = ArrayDeque<PokerMatch>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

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
            startingStack = PokerRules.DEFAULT_STARTING_STACK,
            smallBlind = PokerRules.DEFAULT_SMALL_BLIND,
            bigBlind = PokerRules.DEFAULT_BIG_BLIND,
            chipUnit = PokerRules.DEFAULT_CHIP_UNIT
        )
    }

    fun startMatch(
        group: PlayerGroup,
        startingStack: Int = PokerRules.DEFAULT_STARTING_STACK,
        smallBlind: Int = PokerRules.DEFAULT_SMALL_BLIND,
        bigBlind: Int = PokerRules.DEFAULT_BIG_BLIND,
        chipUnit: Int = PokerRules.DEFAULT_CHIP_UNIT
    ) {
        if (group.players.size !in MIN_PLAYERS..MAX_PLAYERS) return
        val resolvedStack = startingStack.coerceAtLeast(0)
        val resolvedSmall = smallBlind.coerceAtLeast(0)
        val resolvedBig = bigBlind.coerceAtLeast(1)
        val resolvedUnit = chipUnit.coerceAtLeast(1)

        undoStack.clear()
        _match.value = PokerMatch(
            groupName = group.name,
            startingStack = resolvedStack,
            smallBlind = resolvedSmall,
            bigBlind = resolvedBig,
            ante = 0,
            chipUnit = resolvedUnit,
            dealerIndex = 0,
            players = group.players.map { PokerSeat.fromCore(it, resolvedStack) }
        )
        refreshMeta(bumpVersion = true)
    }

    fun adjustChips(playerId: String, delta: Int): Boolean =
        mutate(recordUndo = true) { it.withChipDelta(playerId, delta) }

    fun setExactChips(playerId: String, exactChips: Int): Boolean =
        mutate(recordUndo = true) { it.withExactChips(playerId, exactChips) }

    fun rebuy(playerId: String, amount: Int? = null): Boolean =
        mutate(recordUndo = true) { match ->
            match.withRebuy(playerId, amount ?: match.startingStack.coerceAtLeast(1))
        }

    fun adjustBuyIn(playerId: String, delta: Int): Boolean =
        mutate(recordUndo = true) { it.withBuyInAdjustment(playerId, delta) }

    fun adjustHandsWon(playerId: String, delta: Int): Boolean =
        mutate(recordUndo = true) { it.withHandsWonDelta(playerId, delta) }

    fun toggleSittingOut(playerId: String): Boolean =
        mutate(recordUndo = true) { it.withToggleSittingOut(playerId) }

    fun nextDealer(): Boolean =
        mutate(recordUndo = true) { it.withNextDealer() }

    fun setDealer(playerId: String): Boolean =
        mutate(recordUndo = true) { it.withSetDealer(playerId) }

    fun setBlinds(smallBlind: Int, bigBlind: Int, ante: Int = 0): Boolean =
        mutate(recordUndo = false) { it.withBlinds(smallBlind, bigBlind, ante) }

    fun setChipUnit(chipUnit: Int): Boolean =
        mutate(recordUndo = false) { it.withChipUnit(chipUnit) }

    fun applySidePot(
        contributions: List<PotContributionInput>,
        winnersByPot: Map<Int, List<String>>,
        deadChips: Int = 0,
        rotateDealer: Boolean = true
    ): Boolean = mutate(recordUndo = true) {
        it.withAppliedSidePot(
            inputs = contributions,
            winnersByPot = winnersByPot,
            deadChips = deadChips,
            rotateDealer = rotateDealer
        )
    }

    fun applyQuickSplit(
        totalPot: Int,
        winnerIds: List<String>,
        rotateDealer: Boolean = true
    ): Boolean = mutate(recordUndo = true) {
        it.withAppliedQuickSplit(
            totalPot = totalPot,
            winnerIds = winnerIds,
            rotateDealer = rotateDealer
        )
    }

    fun undo(): Boolean {
        val previous = undoStack.removeLastOrNull() ?: return false
        _match.value = previous
        refreshMeta(bumpVersion = true)
        return true
    }

    fun rematch(): Boolean {
        val current = _match.value ?: return false
        undoStack.clear()
        _match.value = current.resetMatch()
        refreshMeta(bumpVersion = true)
        return true
    }

    override fun endMatch() {
        undoStack.clear()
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
        _match.value?.let(PokerSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = PokerSyncCodec.decodeMatch(snapshotJson) ?: return false
        undoStack.clear()
        _match.value = decoded
        refreshMeta(bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = PokerSyncCodec.decodeAction(actionJson) ?: return false
        return when (action.type) {
            PokerActionType.ADJUST_CHIPS -> {
                val playerId = action.playerId ?: return false
                val delta = action.delta ?: return false
                adjustChips(playerId, delta)
            }
            PokerActionType.SET_EXACT_CHIPS -> {
                val playerId = action.playerId ?: return false
                val value = action.value ?: return false
                setExactChips(playerId, value)
            }
            PokerActionType.REBUY -> {
                val playerId = action.playerId ?: return false
                rebuy(playerId, action.value)
            }
            PokerActionType.ADJUST_BUY_IN -> {
                val playerId = action.playerId ?: return false
                val delta = action.delta ?: return false
                adjustBuyIn(playerId, delta)
            }
            PokerActionType.ADJUST_HANDS_WON -> {
                val playerId = action.playerId ?: return false
                val delta = action.delta ?: return false
                adjustHandsWon(playerId, delta)
            }
            PokerActionType.TOGGLE_SITTING_OUT -> {
                val playerId = action.playerId ?: return false
                toggleSittingOut(playerId)
            }
            PokerActionType.NEXT_DEALER -> nextDealer()
            PokerActionType.SET_DEALER -> {
                val playerId = action.playerId ?: return false
                setDealer(playerId)
            }
            PokerActionType.SET_BLINDS -> {
                val sb = action.smallBlind ?: return false
                val bb = action.bigBlind ?: return false
                setBlinds(sb, bb, action.ante ?: 0)
            }
            PokerActionType.SET_CHIP_UNIT -> {
                val unit = action.value ?: return false
                setChipUnit(unit)
            }
            PokerActionType.APPLY_SIDE_POT -> {
                val contributions = action.contributions ?: return false
                val winners = action.winnersByPot ?: return false
                applySidePot(
                    contributions = contributions,
                    winnersByPot = winners,
                    deadChips = action.deadChips ?: 0,
                    rotateDealer = action.rotateDealer ?: true
                )
            }
            PokerActionType.APPLY_QUICK_SPLIT -> {
                val totalPot = action.value ?: return false
                val winners = action.winnerIds ?: return false
                applyQuickSplit(
                    totalPot = totalPot,
                    winnerIds = winners,
                    rotateDealer = action.rotateDealer ?: true
                )
            }
            PokerActionType.UNDO -> undo()
            PokerActionType.REMATCH -> rematch()
        }
    }

    private fun mutate(
        recordUndo: Boolean,
        transform: (PokerMatch) -> PokerMatch?
    ): Boolean {
        val current = _match.value ?: return false
        val updated = transform(current) ?: return false
        if (recordUndo) {
            undoStack.addLast(current)
            while (undoStack.size > PokerRules.MAX_UNDO_STEPS) {
                undoStack.removeFirst()
            }
        }
        _match.value = updated
        refreshMeta(bumpVersion = true)
        return true
    }

    private fun refreshMeta(bumpVersion: Boolean) {
        val match = _match.value
        _hasActiveMatch.value = match != null
        _currentRound.value = match?.recordedPotsCount?.takeIf { it > 0 }
        _activeGroupName.value = match?.groupName
        _castScoreboard.value = match?.toCastScoreboard(gameTitle)
        _canUndo.value = undoStack.isNotEmpty()
        if (bumpVersion) {
            _stateVersion.update { it + 1L }
        }
    }
}
