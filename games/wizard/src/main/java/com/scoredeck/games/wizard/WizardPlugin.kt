package com.scoredeck.games.wizard

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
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
 * Reusable Wizard score tracker plugin mounted by both `:apps:wizard` and `:apps:hub`.
 */
object WizardPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = WizardController.GAME_ID,
        titleRes = R.string.wizard_game_title,
        taglineRes = R.string.wizard_tagline,
        descriptionRes = R.string.wizard_launcher_subtitle,
        icon = Icons.Rounded.AutoFixHigh,
        accentColorHex = 0xFF7C3AED,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = WizardController.MIN_PLAYERS,
        maxPlayers = WizardController.MAX_PLAYERS,
        lowestScoreWins = false,
        playerOrderMatters = true,
        iconDrawableRes = R.drawable.ic_wizard_icon
    )

    override fun createController(): GameController = WizardController()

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
        val wizardController = controller as? WizardController ?: return
        val match by wizardController.match.collectAsStateWithLifecycle()

        fun dispatch(action: WizardRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(WizardSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        WizardScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, totalRounds, bidRule, mode ->
                wizardController.startMatch(
                    group = group,
                    totalRounds = totalRounds,
                    bidRule = bidRule,
                    mode = mode
                )
            },
            onSetBid = { playerId, bid ->
                dispatch(
                    WizardRemoteAction(
                        type = WizardActionType.SET_BID,
                        playerId = playerId,
                        value = bid
                    )
                ) { wizardController.setBid(playerId, bid) }
            },
            onSetTricks = { playerId, tricks ->
                dispatch(
                    WizardRemoteAction(
                        type = WizardActionType.SET_TRICKS,
                        playerId = playerId,
                        value = tricks
                    )
                ) { wizardController.setTricks(playerId, tricks) }
            },
            onSetPhase = { phase ->
                dispatch(
                    WizardRemoteAction(
                        type = WizardActionType.SET_PHASE,
                        phase = phase
                    )
                ) { wizardController.setPhase(phase) }
            },
            onSetBombedTricks = { bombedCount ->
                dispatch(
                    WizardRemoteAction(
                        type = WizardActionType.SET_BOMBED_TRICKS,
                        value = bombedCount
                    )
                ) { wizardController.setBombedTricks(bombedCount) }
            },
            onSetCloudAdjustment = { playerId, adjustment ->
                dispatch(
                    WizardRemoteAction(
                        type = WizardActionType.SET_CLOUD_ADJUSTMENT,
                        playerId = playerId,
                        value = adjustment
                    )
                ) { wizardController.setCloudAdjustment(playerId, adjustment) }
            },
            onSetExtremeSeals = { playerId, colored, black, white ->
                dispatch(
                    WizardRemoteAction(
                        type = WizardActionType.SET_EXTREME_SEALS,
                        playerId = playerId,
                        coloredSeals = colored,
                        blackSeals = black,
                        whiteSeals = white
                    )
                ) { wizardController.setExtremeSeals(playerId, colored, black, white) }
            },
            onToggleBlackMagician = { playerId ->
                dispatch(
                    WizardRemoteAction(
                        type = WizardActionType.TOGGLE_BLACK_MAGICIAN,
                        playerId = playerId
                    )
                ) { wizardController.toggleBlackMagician(playerId) }
            },
            onPreviousRound = {
                dispatch(WizardRemoteAction(type = WizardActionType.PREVIOUS_ROUND)) {
                    wizardController.previousRound()
                }
            },
            onNextRound = {
                dispatch(WizardRemoteAction(type = WizardActionType.NEXT_ROUND)) {
                    wizardController.nextRound()
                }
            },
            onRematch = {
                dispatch(WizardRemoteAction(type = WizardActionType.REMATCH)) {
                    wizardController.rematch()
                }
            },
            onSaveAndEndMatch = {
                wizardController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                wizardController.endMatch()
            },
            onEndMatch = { wizardController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val wizardController = controller as? WizardController ?: return
        val match by wizardController.match.collectAsStateWithLifecycle()
        WizardTvScreen(match)
    }
}
