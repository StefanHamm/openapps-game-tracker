package com.scoredeck.games.skyjo

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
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
 * Reusable Skyjo plugin mounted by both `:apps:skyjo` (standalone) and `:apps:hub` (All-in-One).
 */
object SkyjoPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = SkyjoController.GAME_ID,
        titleRes = R.string.skyjo_game_title,
        taglineRes = R.string.skyjo_tagline,
        descriptionRes = R.string.skyjo_launcher_subtitle,
        icon = Icons.Rounded.GridView,
        accentColorHex = 0xFF0284C7,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = SkyjoController.DEFAULT_TARGET_SCORE,
        minPlayers = SkyjoController.MIN_PLAYERS,
        maxPlayers = SkyjoController.MAX_PLAYERS,
        lowestScoreWins = true,
        iconDrawableRes = R.drawable.ic_skyjo_icon
    )

    override fun createController(): GameController = SkyjoController()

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
        val skyjoController = controller as? SkyjoController ?: return
        val match by skyjoController.match.collectAsStateWithLifecycle()

        fun dispatch(action: SkyjoRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(SkyjoSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        SkyjoScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, targetScore, variant, doubleOnTie ->
                skyjoController.startMatch(
                    group = group,
                    targetScore = targetScore,
                    variant = variant,
                    doubleOnTie = doubleOnTie
                )
            },
            onSetManualScore = { playerId, score ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.SET_MANUAL_SCORE,
                        playerId = playerId,
                        value = score
                    )
                ) { skyjoController.setManualScore(playerId, score) }
            },
            onAddCard = { playerId, cardValue ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.ADD_CARD,
                        playerId = playerId,
                        value = cardValue
                    )
                ) { skyjoController.addCard(playerId, cardValue) }
            },
            onRemoveLastCard = { playerId ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.REMOVE_LAST_CARD,
                        playerId = playerId
                    )
                ) { skyjoController.removeLastCard(playerId) }
            },
            onRemoveCardValue = { playerId, cardValue ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.REMOVE_CARD_VALUE,
                        playerId = playerId,
                        value = cardValue
                    )
                ) { skyjoController.removeCardValue(playerId, cardValue) }
            },
            onAdjustStarLine3 = { playerId, delta ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.ADJUST_STAR_LINE_3,
                        playerId = playerId,
                        value = delta
                    )
                ) { skyjoController.adjustStarLine3(playerId, delta) }
            },
            onAdjustStarLine4 = { playerId, delta ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.ADJUST_STAR_LINE_4,
                        playerId = playerId,
                        value = delta
                    )
                ) { skyjoController.adjustStarLine4(playerId, delta) }
            },
            onMarkClearedZero = { playerId ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.MARK_CLEARED_ZERO,
                        playerId = playerId
                    )
                ) { skyjoController.markClearedZero(playerId) }
            },
            onClearEntry = { playerId ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.CLEAR_ENTRY,
                        playerId = playerId
                    )
                ) { skyjoController.clearEntry(playerId) }
            },
            onToggleFinisher = { playerId ->
                dispatch(
                    SkyjoRemoteAction(
                        type = SkyjoActionType.TOGGLE_FINISHER,
                        playerId = playerId
                    )
                ) { skyjoController.toggleFinisher(playerId) }
            },
            onPreviousRound = {
                dispatch(SkyjoRemoteAction(type = SkyjoActionType.PREVIOUS_ROUND)) {
                    skyjoController.previousRound()
                }
            },
            onNextRound = {
                dispatch(SkyjoRemoteAction(type = SkyjoActionType.NEXT_ROUND)) {
                    skyjoController.nextRound()
                }
            },
            onRematch = {
                dispatch(SkyjoRemoteAction(type = SkyjoActionType.REMATCH)) {
                    skyjoController.rematch()
                }
            },
            onSaveAndEndMatch = {
                skyjoController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                skyjoController.endMatch()
            },
            onEndMatch = { skyjoController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val skyjoController = controller as? SkyjoController ?: return
        val match by skyjoController.match.collectAsStateWithLifecycle()
        SkyjoTvScreen(match)
    }
}
