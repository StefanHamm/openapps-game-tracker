package com.scoredeck.games.flipseven

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Filter7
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
 * Reusable Flip 7 plugin mounted by both `:apps:flipseven` (standalone) and `:apps:hub` (All-in-One).
 */
object Flip7Plugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = Flip7Controller.GAME_ID,
        titleRes = R.string.flip7_game_title,
        taglineRes = R.string.flip7_tagline,
        descriptionRes = R.string.flip7_launcher_subtitle,
        icon = Icons.Rounded.Filter7,
        accentColorHex = 0xFF059669,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = Flip7Controller.DEFAULT_TARGET_SCORE,
        minPlayers = Flip7Controller.MIN_PLAYERS,
        maxPlayers = Flip7Controller.MAX_PLAYERS,
        lowestScoreWins = false,
        iconDrawableRes = R.drawable.ic_flip7_icon
    )

    override fun createController(): GameController = Flip7Controller()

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
        val flip7Controller = controller as? Flip7Controller ?: return
        val match by flip7Controller.match.collectAsStateWithLifecycle()

        fun dispatch(action: Flip7RemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(Flip7SyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        Flip7Screen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, target, deckMode, brutalMode ->
                flip7Controller.startMatch(
                    group = group,
                    targetScore = target,
                    deckMode = deckMode,
                    brutalMode = brutalMode
                )
            },
            onToggleNumberCard = { playerId, cardValue ->
                dispatch(
                    Flip7RemoteAction(
                        type = Flip7ActionType.TOGGLE_NUMBER_CARD,
                        playerId = playerId,
                        cardValue = cardValue
                    )
                ) { flip7Controller.toggleNumberCard(playerId, cardValue) }
            },
            onToggleLucky13 = { playerId ->
                dispatch(
                    Flip7RemoteAction(
                        type = Flip7ActionType.TOGGLE_LUCKY_13,
                        playerId = playerId
                    )
                ) { flip7Controller.toggleLucky13(playerId) }
            },
            onApplyUnlucky7 = { playerId ->
                dispatch(
                    Flip7RemoteAction(
                        type = Flip7ActionType.APPLY_UNLUCKY_7,
                        playerId = playerId
                    )
                ) { flip7Controller.applyUnlucky7(playerId) }
            },
            onToggleModifierCard = { playerId, modifier ->
                dispatch(
                    Flip7RemoteAction(
                        type = Flip7ActionType.TOGGLE_MODIFIER_CARD,
                        playerId = playerId,
                        modifier = modifier
                    )
                ) { flip7Controller.toggleModifierCard(playerId, modifier) }
            },
            onSetFlip7AttackTarget = { playerId, targetPlayerId ->
                dispatch(
                    Flip7RemoteAction(
                        type = Flip7ActionType.SET_FLIP7_ATTACK_TARGET,
                        playerId = playerId,
                        targetPlayerId = targetPlayerId
                    )
                ) { flip7Controller.setFlip7AttackTarget(playerId, targetPlayerId) }
            },
            onToggleBust = { playerId ->
                dispatch(
                    Flip7RemoteAction(
                        type = Flip7ActionType.TOGGLE_BUST,
                        playerId = playerId
                    )
                ) { flip7Controller.toggleBust(playerId) }
            },
            onClearHand = { playerId ->
                dispatch(
                    Flip7RemoteAction(
                        type = Flip7ActionType.CLEAR_HAND,
                        playerId = playerId
                    )
                ) { flip7Controller.clearHand(playerId) }
            },
            onPreviousRound = {
                dispatch(Flip7RemoteAction(type = Flip7ActionType.PREVIOUS_ROUND)) {
                    flip7Controller.previousRound()
                }
            },
            onNextRound = {
                dispatch(Flip7RemoteAction(type = Flip7ActionType.NEXT_ROUND)) {
                    flip7Controller.nextRound()
                }
            },
            onRematch = {
                dispatch(Flip7RemoteAction(type = Flip7ActionType.REMATCH)) {
                    flip7Controller.rematch()
                }
            },
            onSaveAndEndMatch = {
                flip7Controller.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                flip7Controller.endMatch()
            },
            onEndMatch = { flip7Controller.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val flip7Controller = controller as? Flip7Controller ?: return
        val match by flip7Controller.match.collectAsStateWithLifecycle()
        Flip7TvScreen(match)
    }
}
