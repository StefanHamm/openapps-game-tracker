package com.scoredeck.games.spynet

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.core.game.GameController
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.sync.LocalSyncUiState

object SpyNetPlugin : GameTrackerPlugin {

    override val descriptor: GameDescriptor = GameDescriptor(
        id = SpyNetController.GAME_ID,
        titleRes = R.string.spynet_game_title,
        taglineRes = R.string.spynet_tagline,
        descriptionRes = R.string.spynet_launcher_subtitle,
        icon = Icons.Rounded.Visibility,
        accentColorHex = 0xFF0EA5E9,
        version = BuildConfig.TRACKER_VERSION,
        defaultTargetScore = null,
        minPlayers = SpyNetController.MIN_PLAYERS,
        maxPlayers = SpyNetController.MAX_PLAYERS,
        lowestScoreWins = false,
        iconDrawableRes = R.drawable.ic_spynet_icon
    )

    override fun createController(): GameController = SpyNetController()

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
        val spynetController = controller as? SpyNetController ?: return
        val match by spynetController.match.collectAsStateWithLifecycle()

        fun dispatch(action: SpyNetRemoteAction, localBlock: () -> Unit) {
            if (syncState.isGuest) {
                if (syncState.allowGuestEdits) {
                    onSendRemoteAction(SpyNetSyncCodec.encodeAction(action))
                }
            } else {
                localBlock()
            }
        }

        SpyNetScreen(
            match = match,
            groups = groups,
            syncState = syncState,
            onStartMatch = { group, partnerId ->
                spynetController.startMatch(group = group, partnerId = partnerId)
            },
            onAddMission = { playerId, stars, conditional ->
                dispatch(
                    SpyNetRemoteAction(
                        type = SpyNetActionType.ADD_MISSION,
                        playerId = playerId,
                        stars = stars,
                        conditional = conditional
                    )
                ) { spynetController.addMission(playerId, stars, conditional) }
            },
            onRemoveMission = { playerId, missionId ->
                dispatch(
                    SpyNetRemoteAction(
                        type = SpyNetActionType.REMOVE_MISSION,
                        playerId = playerId,
                        missionId = missionId
                    )
                ) { spynetController.removeMission(playerId, missionId) }
            },
            onToggleCondition = { playerId, missionId ->
                dispatch(
                    SpyNetRemoteAction(
                        type = SpyNetActionType.TOGGLE_CONDITION,
                        playerId = playerId,
                        missionId = missionId
                    )
                ) { spynetController.toggleCondition(playerId, missionId) }
            },
            onAddFunding = { playerId, delta ->
                dispatch(
                    SpyNetRemoteAction(
                        type = SpyNetActionType.ADD_FUNDING,
                        playerId = playerId,
                        fundingDelta = delta
                    )
                ) { spynetController.addFunding(playerId, delta) }
            },
            onRematch = {
                dispatch(SpyNetRemoteAction(type = SpyNetActionType.REMATCH)) {
                    spynetController.rematch()
                }
            },
            onSaveAndEndMatch = {
                spynetController.buildCompletedMatchRecord()?.let { record ->
                    onCompleteMatch(record)
                }
                spynetController.endMatch()
            },
            onEndMatch = { spynetController.endMatch() },
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    }

    @Composable
    override fun TvContent(controller: GameController) {
        val spynetController = controller as? SpyNetController ?: return
        val match by spynetController.match.collectAsStateWithLifecycle()
        SpyNetTvScreen(match)
    }
}
