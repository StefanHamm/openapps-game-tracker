package com.scoredeck.games.sixnimmt

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Style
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
 * Reusable 6 nimmt! score tracker plugin mounted by both `:apps:sixnimmt` and `:apps:hub`.
 */
object SixNimmtPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = SixNimmtController.GAME_ID,
        titleRes = R.string.sixnimmt_game_title,
        taglineRes = R.string.sixnimmt_tagline,
        descriptionRes = R.string.sixnimmt_launcher_subtitle,
        icon = Icons.Rounded.Style,
        accentColorHex = 0xFFEA580C,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = SixNimmtController.DEFAULT_TARGET_SCORE,
        minPlayers = SixNimmtController.MIN_PLAYERS,
        maxPlayers = SixNimmtController.MAX_PLAYERS,
        lowestScoreWins = true,
        playerOrderMatters = false,
        iconDrawableRes = R.drawable.ic_sixnimmt_icon
    )

    override fun createController(): GameController = SixNimmtController()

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
        val gameController = controller as? SixNimmtController ?: return
        val match by gameController.match.collectAsStateWithLifecycle()

        fun dispatch(action: SixNimmtRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(SixNimmtSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        SixNimmtScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, targetScore, variant ->
                gameController.startMatch(
                    group = group,
                    targetScore = targetScore,
                    variant = variant
                )
            },
            onSetManualScore = { playerId, score ->
                dispatch(
                    SixNimmtRemoteAction(
                        type = SixNimmtActionType.SET_MANUAL_SCORE,
                        playerId = playerId,
                        value = score
                    )
                ) { gameController.setManualScore(playerId, score) }
            },
            onAdjustManualDelta = { playerId, delta ->
                dispatch(
                    SixNimmtRemoteAction(
                        type = SixNimmtActionType.ADJUST_MANUAL_DELTA,
                        playerId = playerId,
                        value = delta
                    )
                ) { gameController.adjustManualDelta(playerId, delta) }
            },
            onAddBullheadCard = { playerId, tier ->
                dispatch(
                    SixNimmtRemoteAction(
                        type = SixNimmtActionType.ADD_BULLHEAD_CARD,
                        playerId = playerId,
                        value = tier
                    )
                ) { gameController.addBullheadCard(playerId, tier) }
            },
            onRemoveLastCard = { playerId ->
                dispatch(
                    SixNimmtRemoteAction(
                        type = SixNimmtActionType.REMOVE_LAST_CARD,
                        playerId = playerId
                    )
                ) { gameController.removeLastCard(playerId) }
            },
            onRemoveCardTier = { playerId, tier ->
                dispatch(
                    SixNimmtRemoteAction(
                        type = SixNimmtActionType.REMOVE_CARD_TIER,
                        playerId = playerId,
                        value = tier
                    )
                ) { gameController.removeCardTier(playerId, tier) }
            },
            onMarkCleanZero = { playerId ->
                dispatch(
                    SixNimmtRemoteAction(
                        type = SixNimmtActionType.MARK_CLEAN_ZERO,
                        playerId = playerId
                    )
                ) { gameController.markCleanZero(playerId) }
            },
            onClearEntry = { playerId ->
                dispatch(
                    SixNimmtRemoteAction(
                        type = SixNimmtActionType.CLEAR_ENTRY,
                        playerId = playerId
                    )
                ) { gameController.clearEntry(playerId) }
            },
            onPreviousRound = {
                dispatch(SixNimmtRemoteAction(type = SixNimmtActionType.PREVIOUS_ROUND)) {
                    gameController.previousRound()
                }
            },
            onNextRound = {
                dispatch(SixNimmtRemoteAction(type = SixNimmtActionType.NEXT_ROUND)) {
                    gameController.nextRound()
                }
            },
            onRematch = {
                dispatch(SixNimmtRemoteAction(type = SixNimmtActionType.REMATCH)) {
                    gameController.rematch()
                }
            },
            onSaveAndEndMatch = {
                gameController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                gameController.endMatch()
            },
            onEndMatch = { gameController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val gameController = controller as? SixNimmtController ?: return
        val match by gameController.match.collectAsStateWithLifecycle()
        SixNimmtTvScreen(match)
    }
}
