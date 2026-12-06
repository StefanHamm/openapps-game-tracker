package com.scoredeck.games.poker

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
 * Reusable Poker chip tracker & split/side-pot calculator plugin
 * mounted by both `:apps:poker` and `:apps:hub`.
 */
object PokerPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = PokerController.GAME_ID,
        titleRes = R.string.poker_game_title,
        taglineRes = R.string.poker_tagline,
        descriptionRes = R.string.poker_launcher_subtitle,
        icon = Icons.Rounded.Style,
        accentColorHex = 0xFF0F766E,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = PokerController.MIN_PLAYERS,
        maxPlayers = PokerController.MAX_PLAYERS,
        lowestScoreWins = false,
        playerOrderMatters = true,
        iconDrawableRes = R.drawable.ic_poker_icon
    )

    override fun createController(): GameController = PokerController()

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
        val pokerController = controller as? PokerController ?: return
        val match by pokerController.match.collectAsStateWithLifecycle()
        val canUndo by pokerController.canUndo.collectAsStateWithLifecycle()

        fun dispatch(action: PokerRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(PokerSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        PokerScreen(
            match = match,
            canUndo = canUndo,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, startingStack, smallBlind, bigBlind, chipUnit ->
                pokerController.startMatch(
                    group = group,
                    startingStack = startingStack,
                    smallBlind = smallBlind,
                    bigBlind = bigBlind,
                    chipUnit = chipUnit
                )
            },
            onAdjustChips = { playerId, delta ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.ADJUST_CHIPS,
                        playerId = playerId,
                        delta = delta
                    )
                ) { pokerController.adjustChips(playerId, delta) }
            },
            onSetExactChips = { playerId, exact ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.SET_EXACT_CHIPS,
                        playerId = playerId,
                        value = exact
                    )
                ) { pokerController.setExactChips(playerId, exact) }
            },
            onRebuy = { playerId, amount ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.REBUY,
                        playerId = playerId,
                        value = amount
                    )
                ) { pokerController.rebuy(playerId, amount) }
            },
            onAdjustBuyIn = { playerId, delta ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.ADJUST_BUY_IN,
                        playerId = playerId,
                        delta = delta
                    )
                ) { pokerController.adjustBuyIn(playerId, delta) }
            },
            onAdjustHandsWon = { playerId, delta ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.ADJUST_HANDS_WON,
                        playerId = playerId,
                        delta = delta
                    )
                ) { pokerController.adjustHandsWon(playerId, delta) }
            },
            onToggleSittingOut = { playerId ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.TOGGLE_SITTING_OUT,
                        playerId = playerId
                    )
                ) { pokerController.toggleSittingOut(playerId) }
            },
            onNextDealer = {
                dispatch(PokerRemoteAction(type = PokerActionType.NEXT_DEALER)) {
                    pokerController.nextDealer()
                }
            },
            onSetDealer = { playerId ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.SET_DEALER,
                        playerId = playerId
                    )
                ) { pokerController.setDealer(playerId) }
            },
            onSetBlinds = { sb, bb, ante ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.SET_BLINDS,
                        smallBlind = sb,
                        bigBlind = bb,
                        ante = ante
                    )
                ) { pokerController.setBlinds(sb, bb, ante) }
            },
            onSetChipUnit = { unit ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.SET_CHIP_UNIT,
                        value = unit
                    )
                ) { pokerController.setChipUnit(unit) }
            },
            onApplySidePot = { contributions, winnersByPot, deadChips, rotateDealer ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.APPLY_SIDE_POT,
                        contributions = contributions,
                        winnersByPot = winnersByPot,
                        deadChips = deadChips,
                        rotateDealer = rotateDealer
                    )
                ) {
                    pokerController.applySidePot(
                        contributions = contributions,
                        winnersByPot = winnersByPot,
                        deadChips = deadChips,
                        rotateDealer = rotateDealer
                    )
                }
            },
            onApplyQuickSplit = { totalPot, winnerIds, rotateDealer ->
                dispatch(
                    PokerRemoteAction(
                        type = PokerActionType.APPLY_QUICK_SPLIT,
                        value = totalPot,
                        winnerIds = winnerIds,
                        rotateDealer = rotateDealer
                    )
                ) {
                    pokerController.applyQuickSplit(
                        totalPot = totalPot,
                        winnerIds = winnerIds,
                        rotateDealer = rotateDealer
                    )
                }
            },
            onUndo = {
                dispatch(PokerRemoteAction(type = PokerActionType.UNDO)) {
                    pokerController.undo()
                }
            },
            onRematch = {
                dispatch(PokerRemoteAction(type = PokerActionType.REMATCH)) {
                    pokerController.rematch()
                }
            },
            onSaveAndEndMatch = {
                pokerController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                pokerController.endMatch()
            },
            onEndMatch = { pokerController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val pokerController = controller as? PokerController ?: return
        val match by pokerController.match.collectAsStateWithLifecycle()
        PokerTvScreen(match)
    }
}
