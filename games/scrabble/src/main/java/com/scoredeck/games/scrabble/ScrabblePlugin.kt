package com.scoredeck.games.scrabble

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Abc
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
 * Reusable Scrabble score tracker plugin mounted by `:apps:hub` (and any future standalone app).
 */
object ScrabblePlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = ScrabbleController.GAME_ID,
        titleRes = R.string.scrabble_game_title,
        taglineRes = R.string.scrabble_tagline,
        descriptionRes = R.string.scrabble_launcher_subtitle,
        icon = Icons.Rounded.Abc,
        accentColorHex = 0xFFD97706,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = ScrabbleController.MIN_PLAYERS,
        maxPlayers = ScrabbleController.MAX_PLAYERS,
        lowestScoreWins = false,
        playerOrderMatters = true,
        iconDrawableRes = R.drawable.ic_scrabble_icon
    )

    override fun createController(): GameController = ScrabbleController()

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
        val scrabbleController = controller as? ScrabbleController ?: return
        val match by scrabbleController.match.collectAsStateWithLifecycle()

        fun dispatch(action: ScrabbleRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(ScrabbleSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        ScrabbleScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, tileSet ->
                scrabbleController.startMatch(group = group, tileSet = tileSet)
            },
            onSelectActivePlayer = { playerId ->
                dispatch(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.SELECT_ACTIVE_PLAYER,
                        playerId = playerId
                    )
                ) { scrabbleController.selectActivePlayer(playerId) }
            },
            onRecordPlay = { playerId, points, word, isBingo ->
                dispatch(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.RECORD_PLAY,
                        playerId = playerId,
                        points = points,
                        word = word,
                        isBingo = isBingo
                    )
                ) { scrabbleController.recordPlay(playerId, points, word, isBingo) }
            },
            onPassTurn = { playerId ->
                dispatch(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.PASS_TURN,
                        playerId = playerId
                    )
                ) { scrabbleController.passTurn(playerId) }
            },
            onSwapTiles = { playerId ->
                dispatch(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.SWAP_TILES,
                        playerId = playerId
                    )
                ) { scrabbleController.swapTiles(playerId) }
            },
            onUndoLastTurn = {
                dispatch(ScrabbleRemoteAction(type = ScrabbleActionType.UNDO_LAST_TURN)) {
                    scrabbleController.undoLastTurn()
                }
            },
            onOpenEndGameRacks = {
                dispatch(ScrabbleRemoteAction(type = ScrabbleActionType.OPEN_END_GAME)) {
                    scrabbleController.openEndGameRacks()
                }
            },
            onCancelEndGameRacks = {
                dispatch(ScrabbleRemoteAction(type = ScrabbleActionType.CANCEL_END_GAME)) {
                    scrabbleController.cancelEndGameRacks()
                }
            },
            onSetWentOutPlayer = { playerId ->
                dispatch(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.SET_WENT_OUT_PLAYER,
                        playerId = playerId
                    )
                ) { scrabbleController.setWentOutPlayer(playerId) }
            },
            onSetRemainingRackPoints = { playerId, points ->
                dispatch(
                    ScrabbleRemoteAction(
                        type = ScrabbleActionType.SET_REMAINING_RACK,
                        playerId = playerId,
                        points = points
                    )
                ) { scrabbleController.setRemainingRackPoints(playerId, points) }
            },
            onFinalizeMatch = {
                dispatch(ScrabbleRemoteAction(type = ScrabbleActionType.FINALIZE_GAME)) {
                    scrabbleController.finalizeMatch()
                }
            },
            onRematch = {
                dispatch(ScrabbleRemoteAction(type = ScrabbleActionType.REMATCH)) {
                    scrabbleController.rematch()
                }
            },
            onSaveAndEndMatch = {
                scrabbleController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                scrabbleController.endMatch()
            },
            onEndMatch = { scrabbleController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val scrabbleController = controller as? ScrabbleController ?: return
        val match by scrabbleController.match.collectAsStateWithLifecycle()
        ScrabbleTvScreen(match)
    }
}
