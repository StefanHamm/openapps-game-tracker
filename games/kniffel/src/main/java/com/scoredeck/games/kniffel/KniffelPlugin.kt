package com.scoredeck.games.kniffel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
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
 * Reusable Kniffel score pad plugin mounted by both `:apps:kniffel` and `:apps:hub`.
 */
object KniffelPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = KniffelController.GAME_ID,
        titleRes = R.string.kniffel_game_title,
        taglineRes = R.string.kniffel_tagline,
        descriptionRes = R.string.kniffel_launcher_subtitle,
        icon = Icons.Rounded.Casino,
        accentColorHex = 0xFF2563EB,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = KniffelController.MIN_PLAYERS,
        maxPlayers = null,
        lowestScoreWins = false,
        playerOrderMatters = true,
        iconDrawableRes = R.drawable.ic_kniffel_icon
    )

    override fun createController(): GameController = KniffelController()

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
        val kniffelController = controller as? KniffelController ?: return
        val match by kniffelController.match.collectAsStateWithLifecycle()

        fun dispatch(action: KniffelRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(KniffelSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        KniffelScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group -> kniffelController.startMatch(group) },
            onSetScore = { playerId, category, points ->
                dispatch(
                    KniffelRemoteAction(
                        type = KniffelActionType.SET_SCORE,
                        playerId = playerId,
                        category = category,
                        value = points
                    )
                ) { kniffelController.setScore(playerId, category, points) }
            },
            onClearScore = { playerId, category ->
                dispatch(
                    KniffelRemoteAction(
                        type = KniffelActionType.CLEAR_SCORE,
                        playerId = playerId,
                        category = category
                    )
                ) { kniffelController.clearScore(playerId, category) }
            },
            onSetExtraKniffels = { playerId, count ->
                dispatch(
                    KniffelRemoteAction(
                        type = KniffelActionType.SET_EXTRA_KNIFFELS,
                        playerId = playerId,
                        value = count
                    )
                ) { kniffelController.setExtraKniffels(playerId, count) }
            },
            onUndo = {
                dispatch(KniffelRemoteAction(type = KniffelActionType.UNDO)) {
                    kniffelController.undo()
                }
            },
            onRematch = {
                dispatch(KniffelRemoteAction(type = KniffelActionType.REMATCH)) {
                    kniffelController.rematch()
                }
            },
            onSaveAndEndMatch = {
                kniffelController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                kniffelController.endMatch()
            },
            onEndMatch = { kniffelController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val kniffelController = controller as? KniffelController ?: return
        val match by kniffelController.match.collectAsStateWithLifecycle()
        KniffelTvScreen(match)
    }
}
