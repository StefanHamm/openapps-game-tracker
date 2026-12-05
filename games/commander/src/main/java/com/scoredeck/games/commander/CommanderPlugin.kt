package com.scoredeck.games.commander

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.core.game.GameController
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.sync.LocalSyncUiState

/**
 * Reusable MTG Commander tabletop life & commander-damage tracker plugin
 * mounted by both `:apps:commander` and `:apps:hub`.
 */
object CommanderPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = CommanderController.GAME_ID,
        titleRes = R.string.commander_game_title,
        taglineRes = R.string.commander_tagline,
        descriptionRes = R.string.commander_launcher_subtitle,
        icon = Icons.Rounded.Shield,
        accentColorHex = 0xFFD97706,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = CommanderController.MIN_PLAYERS,
        maxPlayers = CommanderController.MAX_PLAYERS,
        lowestScoreWins = false,
        playerOrderMatters = true,
        iconDrawableRes = R.drawable.ic_commander_icon
    )

    override fun createController(): GameController = CommanderController()

    @Composable
    override fun GameContent(
        controller: GameController,
        groups: List<PlayerGroup>,
        syncState: LocalSyncUiState,
        onSendRemoteAction: (String) -> Unit,
        onOpenLocalSync: () -> Unit,
        onGoToGroups: () -> Unit,
        onSwitchGame: (() -> Unit)?,
        onCompleteMatch: (CompletedMatchRecord) -> Unit,
        onOpenLiveStats: (() -> Unit)?,
        onUpdateGroupOrder: (String, List<String>) -> Unit
    ) {
        val commanderController = controller as? CommanderController ?: return
        val match by commanderController.match.collectAsStateWithLifecycle()
        val canUndo by commanderController.canUndo.collectAsStateWithLifecycle()

        fun dispatch(action: CommanderRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(CommanderSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        CommanderScreen(
            match = match,
            canUndo = canUndo,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, startingLife, seatOrderIds, layout, linkCommanderLife ->
                onUpdateGroupOrder(group.id, seatOrderIds)
                commanderController.startMatch(
                    group = group,
                    startingLife = startingLife,
                    seatOrderIds = seatOrderIds,
                    tableLayout = layout,
                    linkCommanderDamageToLife = linkCommanderLife
                )
            },
            onAdjustLife = { playerId, delta ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.ADJUST_LIFE,
                        playerId = playerId,
                        delta = delta
                    )
                ) { commanderController.adjustLife(playerId, delta) }
            },
            onAdjustCommanderDamage = { targetId, attackerId, delta ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.ADJUST_COMMANDER_DAMAGE,
                        playerId = targetId,
                        sourcePlayerId = attackerId,
                        delta = delta
                    )
                ) { commanderController.adjustCommanderDamage(targetId, attackerId, delta) }
            },
            onAdjustPoison = { playerId, delta ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.ADJUST_POISON,
                        playerId = playerId,
                        delta = delta
                    )
                ) { commanderController.adjustPoison(playerId, delta) }
            },
            onAdjustCommanderCasts = { playerId, delta ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.ADJUST_COMMANDER_CASTS,
                        playerId = playerId,
                        delta = delta
                    )
                ) { commanderController.adjustCommanderCasts(playerId, delta) }
            },
            onToggleMonarch = { playerId ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.TOGGLE_MONARCH,
                        playerId = playerId
                    )
                ) { commanderController.toggleMonarch(playerId) }
            },
            onToggleInitiative = { playerId ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.TOGGLE_INITIATIVE,
                        playerId = playerId
                    )
                ) { commanderController.toggleInitiative(playerId) }
            },
            onToggleConceded = { playerId ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.TOGGLE_CONCEDED,
                        playerId = playerId
                    )
                ) { commanderController.toggleConceded(playerId) }
            },
            onSwapSeats = { firstId, secondId ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.SWAP_SEATS,
                        playerId = firstId,
                        sourcePlayerId = secondId
                    )
                ) { commanderController.swapSeats(firstId, secondId) }
            },
            onSetFirstPlayer = { playerId ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.SET_FIRST_PLAYER,
                        playerId = playerId
                    )
                ) { commanderController.setFirstPlayer(playerId) }
            },
            onSetTableLayout = { layout ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.SET_TABLE_LAYOUT,
                        tableLayout = layout
                    )
                ) { commanderController.setTableLayout(layout) }
            },
            onSetLinkCommanderDamageToLife = { linked ->
                dispatch(
                    CommanderRemoteAction(
                        type = CommanderActionType.SET_LINK_COMMANDER_LIFE,
                        flag = linked
                    )
                ) { commanderController.setLinkCommanderDamageToLife(linked) }
            },
            onNextTurn = {
                dispatch(CommanderRemoteAction(type = CommanderActionType.NEXT_TURN)) {
                    commanderController.nextTurn()
                }
            },
            onUndo = {
                dispatch(CommanderRemoteAction(type = CommanderActionType.UNDO)) {
                    commanderController.undo()
                }
            },
            onRematch = {
                dispatch(CommanderRemoteAction(type = CommanderActionType.REMATCH)) {
                    commanderController.rematch()
                }
            },
            onSaveAndEndMatch = {
                commanderController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                commanderController.endMatch()
            },
            onEndMatch = { commanderController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val commanderController = controller as? CommanderController ?: return
        val match by commanderController.match.collectAsStateWithLifecycle()
        CommanderTvScreen(match)
    }
}
