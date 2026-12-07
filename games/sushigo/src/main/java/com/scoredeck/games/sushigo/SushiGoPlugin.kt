package com.scoredeck.games.sushigo

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SetMeal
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
 * Reusable Sushi Go! score tracker plugin mounted by both `:apps:sushigo` and `:apps:hub`.
 */
object SushiGoPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = SushiGoController.GAME_ID,
        titleRes = R.string.sushigo_game_title,
        taglineRes = R.string.sushigo_tagline,
        descriptionRes = R.string.sushigo_launcher_subtitle,
        icon = Icons.Rounded.SetMeal,
        accentColorHex = 0xFFE11D48,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = SushiGoController.MIN_PLAYERS,
        maxPlayers = SushiGoController.PARTY_MAX_PLAYERS,
        lowestScoreWins = false,
        iconDrawableRes = R.drawable.ic_sushigo_icon
    )

    override fun createController(): GameController = SushiGoController()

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
        val sushiController = controller as? SushiGoController ?: return
        val match by sushiController.match.collectAsStateWithLifecycle()

        fun dispatch(action: SushiGoRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(SushiGoSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        SushiGoScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, mode, menu ->
                sushiController.startMatch(group = group, mode = mode, menu = menu)
            },
            onAdjustCard = { playerId, cardType, delta ->
                dispatch(
                    SushiGoRemoteAction(
                        type = SushiGoActionType.ADJUST_CARD,
                        playerId = playerId,
                        cardType = cardType,
                        value = delta
                    )
                ) { sushiController.adjustCard(playerId, cardType, delta) }
            },
            onSetCardCount = { playerId, cardType, count ->
                dispatch(
                    SushiGoRemoteAction(
                        type = SushiGoActionType.SET_CARD_COUNT,
                        playerId = playerId,
                        cardType = cardType,
                        value = count
                    )
                ) { sushiController.setCardCount(playerId, cardType, count) }
            },
            onClearPlayerRound = { playerId ->
                dispatch(
                    SushiGoRemoteAction(
                        type = SushiGoActionType.CLEAR_PLAYER_ROUND,
                        playerId = playerId
                    )
                ) { sushiController.clearPlayerRound(playerId) }
            },
            onPreviousRound = {
                dispatch(SushiGoRemoteAction(type = SushiGoActionType.PREVIOUS_ROUND)) {
                    sushiController.previousRound()
                }
            },
            onNextRound = {
                dispatch(SushiGoRemoteAction(type = SushiGoActionType.NEXT_ROUND)) {
                    sushiController.nextRound()
                }
            },
            onRematch = {
                dispatch(SushiGoRemoteAction(type = SushiGoActionType.REMATCH)) {
                    sushiController.rematch()
                }
            },
            onSaveAndEndMatch = {
                sushiController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                sushiController.endMatch()
            },
            onEndMatch = { sushiController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val sushiController = controller as? SushiGoController ?: return
        val match by sushiController.match.collectAsStateWithLifecycle()
        SushiGoTvScreen(match)
    }
}
