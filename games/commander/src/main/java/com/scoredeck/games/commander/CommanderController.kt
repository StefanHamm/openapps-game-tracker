package com.scoredeck.games.commander

import com.scoredeck.core.game.GameController
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CommanderController(
    private val gameTitle: String = "MTG Commander"
) : GameController {

    companion object {
        const val GAME_ID = "commander"
        const val MIN_PLAYERS = CommanderRules.MIN_PLAYERS
        const val MAX_PLAYERS = CommanderRules.MAX_PLAYERS
    }

    override val gameId: String = GAME_ID

    private val _match = MutableStateFlow<CommanderMatch?>(null)
    val match: StateFlow<CommanderMatch?> = _match.asStateFlow()

    private val undoStack = ArrayDeque<CommanderMatch>()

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
            startingLife = CommanderRules.DEFAULT_STARTING_LIFE,
            seatOrderIds = group.players.map { it.id },
            tableLayout = CommanderTableLayout.SIDE_BY_SIDE,
            linkCommanderDamageToLife = true
        )
    }

    fun startMatch(
        group: PlayerGroup,
        startingLife: Int = CommanderRules.DEFAULT_STARTING_LIFE,
        seatOrderIds: List<String> = group.players.map { it.id },
        tableLayout: CommanderTableLayout = CommanderTableLayout.SIDE_BY_SIDE,
        linkCommanderDamageToLife: Boolean = true
    ) {
        if (group.players.size !in MIN_PLAYERS..MAX_PLAYERS) return
        val resolvedLife = startingLife.coerceIn(1, 999)
        val byId = group.players.associateBy { it.id }
        val orderedPlayers = buildList {
            seatOrderIds.distinct().forEach { id ->
                byId[id]?.let { add(it) }
            }
            group.players.forEach { p ->
                if (none { it.id == p.id }) add(p)
            }
        }

        undoStack.clear()
        _match.value = CommanderMatch(
            groupName = group.name,
            startingLife = resolvedLife,
            players = orderedPlayers.map { CommanderSeat.fromCore(it, resolvedLife) },
            tableLayout = tableLayout,
            linkCommanderDamageToLife = linkCommanderDamageToLife,
            turn = 1,
            history = listOf(
                CommanderLifeSnapshot(
                    turn = 1,
                    lifeTotals = orderedPlayers.associate { it.id to resolvedLife }
                )
            )
        )
        refreshMeta(bumpVersion = true)
    }

    fun adjustLife(playerId: String, delta: Int): Boolean =
        mutate(recordUndo = true) { it.withLifeDelta(playerId, delta) }

    fun adjustCommanderDamage(targetPlayerId: String, attackerPlayerId: String, delta: Int): Boolean =
        mutate(recordUndo = true) { it.withCommanderDamageDelta(targetPlayerId, attackerPlayerId, delta) }

    fun adjustPoison(playerId: String, delta: Int): Boolean =
        mutate(recordUndo = true) { it.withPoisonDelta(playerId, delta) }

    fun adjustCommanderCasts(playerId: String, delta: Int): Boolean =
        mutate(recordUndo = true) { it.withCommanderCastsDelta(playerId, delta) }

    fun toggleMonarch(playerId: String): Boolean =
        mutate(recordUndo = true) { it.withMonarchToggled(playerId) }

    fun toggleInitiative(playerId: String): Boolean =
        mutate(recordUndo = true) { it.withInitiativeToggled(playerId) }

    fun toggleConceded(playerId: String): Boolean =
        mutate(recordUndo = true) { it.withConcededToggled(playerId) }

    fun swapSeats(firstPlayerId: String, secondPlayerId: String): Boolean =
        mutate(recordUndo = true) { it.withSwappedSeats(firstPlayerId, secondPlayerId) }

    fun setFirstPlayer(playerId: String?): Boolean =
        mutate(recordUndo = false) { current ->
            val next = current.withFirstPlayer(playerId)
            next.takeIf { it != current }
        }

    fun setTableLayout(layout: CommanderTableLayout): Boolean =
        mutate(recordUndo = false) { current ->
            if (current.tableLayout == layout) null else current.withTableLayout(layout)
        }

    fun setLinkCommanderDamageToLife(linked: Boolean): Boolean =
        mutate(recordUndo = false) { current ->
            if (current.linkCommanderDamageToLife == linked) null else current.withLinkCommanderDamageToLife(linked)
        }

    fun nextTurn(): Boolean =
        mutate(recordUndo = true) { it.withNextTurn() }

    fun undo(): Boolean {
        val previous = undoStack.removeLastOrNull() ?: return false
        _match.value = previous
        refreshMeta(bumpVersion = true)
        return true
    }

    fun rematch(): Boolean {
        val current = _match.value ?: return false
        undoStack.clear()
        val reset = current.resetMatch()
        _match.value = reset.copy(
            history = listOf(
                CommanderLifeSnapshot(
                    turn = 1,
                    lifeTotals = reset.players.associate { it.id to reset.startingLife }
                )
            )
        )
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
        _match.value?.let(CommanderSyncCodec::encodeMatch)

    override fun applySyncSnapshotJson(snapshotJson: String): Boolean {
        val decoded = CommanderSyncCodec.decodeMatch(snapshotJson) ?: return false
        undoStack.clear()
        _match.value = decoded
        refreshMeta(bumpVersion = false)
        return true
    }

    override fun applyRemoteActionJson(actionJson: String): Boolean {
        val action = CommanderSyncCodec.decodeAction(actionJson) ?: return false
        return when (action.type) {
            CommanderActionType.ADJUST_LIFE -> {
                val playerId = action.playerId ?: return false
                val delta = action.delta ?: return false
                adjustLife(playerId, delta)
            }
            CommanderActionType.ADJUST_COMMANDER_DAMAGE -> {
                val targetId = action.playerId ?: return false
                val attackerId = action.sourcePlayerId ?: return false
                val delta = action.delta ?: return false
                adjustCommanderDamage(targetId, attackerId, delta)
            }
            CommanderActionType.ADJUST_POISON -> {
                val playerId = action.playerId ?: return false
                val delta = action.delta ?: return false
                adjustPoison(playerId, delta)
            }
            CommanderActionType.ADJUST_COMMANDER_CASTS -> {
                val playerId = action.playerId ?: return false
                val delta = action.delta ?: return false
                adjustCommanderCasts(playerId, delta)
            }
            CommanderActionType.TOGGLE_MONARCH -> {
                val playerId = action.playerId ?: return false
                toggleMonarch(playerId)
            }
            CommanderActionType.TOGGLE_INITIATIVE -> {
                val playerId = action.playerId ?: return false
                toggleInitiative(playerId)
            }
            CommanderActionType.TOGGLE_CONCEDED -> {
                val playerId = action.playerId ?: return false
                toggleConceded(playerId)
            }
            CommanderActionType.SWAP_SEATS -> {
                val firstId = action.playerId ?: return false
                val secondId = action.sourcePlayerId ?: return false
                swapSeats(firstId, secondId)
            }
            CommanderActionType.SET_FIRST_PLAYER -> setFirstPlayer(action.playerId)
            CommanderActionType.SET_TABLE_LAYOUT -> {
                val layout = action.tableLayout ?: return false
                setTableLayout(layout)
            }
            CommanderActionType.SET_LINK_COMMANDER_LIFE -> {
                val linked = action.flag ?: return false
                setLinkCommanderDamageToLife(linked)
            }
            CommanderActionType.NEXT_TURN -> nextTurn()
            CommanderActionType.UNDO -> undo()
            CommanderActionType.REMATCH -> rematch()
        }
    }

    private fun mutate(
        recordUndo: Boolean,
        transform: (CommanderMatch) -> CommanderMatch?
    ): Boolean {
        val current = _match.value ?: return false
        val updated = transform(current) ?: return false
        if (recordUndo) {
            undoStack.addLast(current)
            while (undoStack.size > CommanderRules.MAX_UNDO_STEPS) {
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
        _currentRound.value = match?.turn
        _activeGroupName.value = match?.groupName
        _castScoreboard.value = match?.toCastScoreboard(gameTitle)
        _canUndo.value = undoStack.isNotEmpty()
        if (bumpVersion) {
            _stateVersion.update { it + 1L }
        }
    }
}
