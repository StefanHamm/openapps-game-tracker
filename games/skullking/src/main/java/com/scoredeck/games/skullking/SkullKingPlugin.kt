package com.scoredeck.games.skullking

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sailing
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
 * Reusable Skull King score tracker plugin mounted by both `:apps:skullking` and `:apps:hub`.
 */
object SkullKingPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = SkullKingController.GAME_ID,
        titleRes = R.string.skullking_game_title,
        taglineRes = R.string.skullking_tagline,
        descriptionRes = R.string.skullking_launcher_subtitle,
        icon = Icons.Rounded.Sailing,
        accentColorHex = 0xFFB91C1C,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = SkullKingController.MIN_PLAYERS,
        maxPlayers = SkullKingController.MAX_PLAYERS,
        lowestScoreWins = false,
        playerOrderMatters = true,
        iconDrawableRes = R.drawable.ic_skullking_icon
    )

    override fun createController(): GameController = SkullKingController()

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
        val skController = controller as? SkullKingController ?: return
        val match by skController.match.collectAsStateWithLifecycle()

        fun dispatch(action: SkullKingRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(SkullKingSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        SkullKingScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, scoringMode, schedule, customRounds ->
                skController.startMatch(
                    group = group,
                    scoringMode = scoringMode,
                    schedule = schedule,
                    customStandardRounds = customRounds
                )
            },
            onSetBid = { playerId, bid ->
                dispatch(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_BID,
                        playerId = playerId,
                        value = bid
                    )
                ) { skController.setBid(playerId, bid) }
            },
            onSetTricks = { playerId, tricks ->
                dispatch(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_TRICKS,
                        playerId = playerId,
                        value = tricks
                    )
                ) { skController.setTricks(playerId, tricks) }
            },
            onSetPhase = { phase ->
                dispatch(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_PHASE,
                        phase = phase
                    )
                ) { skController.setPhase(phase) }
            },
            onSetRascalBet = { playerId, bet ->
                dispatch(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_RASCAL_BET,
                        playerId = playerId,
                        rascalBet = bet
                    )
                ) { skController.setRascalBet(playerId, bet) }
            },
            onSetBonusDetails = { playerId, c14, b14, mer, pir, sk, loot, custom, wager ->
                dispatch(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_BONUS,
                        playerId = playerId,
                        colorFourteens = c14,
                        blackFourteens = b14,
                        mermaidCaptures = mer,
                        pirateCaptures = pir,
                        skullKingCaptures = sk,
                        lootAlliances = loot,
                        customBonus = custom,
                        wager = wager
                    )
                ) {
                    skController.setBonusDetails(
                        playerId = playerId,
                        colorFourteens = c14,
                        blackFourteens = b14,
                        mermaidCaptures = mer,
                        pirateCaptures = pir,
                        skullKingCaptures = sk,
                        lootAlliances = loot,
                        customBonus = custom,
                        wager = wager
                    )
                }
            },
            onAdjustCustomBonus = { playerId, delta ->
                dispatch(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.ADJUST_CUSTOM_BONUS,
                        playerId = playerId,
                        value = delta
                    )
                ) { skController.adjustCustomBonus(playerId, delta) }
            },
            onSetVoidedTricks = { voidedCount ->
                dispatch(
                    SkullKingRemoteAction(
                        type = SkullKingActionType.SET_VOIDED_TRICKS,
                        value = voidedCount
                    )
                ) { skController.setVoidedTricks(voidedCount) }
            },
            onPreviousRound = {
                dispatch(SkullKingRemoteAction(type = SkullKingActionType.PREVIOUS_ROUND)) {
                    skController.previousRound()
                }
            },
            onNextRound = {
                dispatch(SkullKingRemoteAction(type = SkullKingActionType.NEXT_ROUND)) {
                    skController.nextRound()
                }
            },
            onRematch = {
                dispatch(SkullKingRemoteAction(type = SkullKingActionType.REMATCH)) {
                    skController.rematch()
                }
            },
            onSaveAndEndMatch = {
                skController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                skController.endMatch()
            },
            onEndMatch = { skController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val skController = controller as? SkullKingController ?: return
        val match by skController.match.collectAsStateWithLifecycle()
        SkullKingTvScreen(match)
    }
}
