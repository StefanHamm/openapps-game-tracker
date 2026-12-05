package com.scoredeck.core.game

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.RankedScoreboardTv
import com.scoredeck.core.ui.theme.DefaultDarkColorScheme
import com.scoredeck.core.ui.theme.DefaultLightColorScheme
import kotlinx.coroutines.flow.StateFlow

/**
 * Static metadata describing a reusable ScoreDeck game module.
 * Used by both standalone per-game apps and the All-in-One Hub game picker.
 */
data class GameDescriptor(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val taglineRes: Int,
    @StringRes val descriptionRes: Int,
    val icon: ImageVector,
    val accentColorHex: Long,
    val version: String,
    val defaultTargetScore: Int? = null,
    /** Official minimum. Null when the game has no published floor. */
    val minPlayers: Int? = null,
    /** Official maximum. Null when the game has no published cap. */
    val maxPlayers: Int? = null,
    val lowestScoreWins: Boolean = false,
    /**
     * True when seating, dealer rotation, or turn order depends on the order of players in a group.
     * Order-sensitive games surface the shared player-order rearrangement menu on game start.
     */
    val playerOrderMatters: Boolean = false,
    /**
     * In-app mark, artwork only. Lives in the game module as `ic_<game>_icon`
     * so the hub and the solo app show the same picture.
     */
    @DrawableRes val iconDrawableRes: Int? = null,
    /**
     * Older 108dp launcher foreground. Prefer [iconDrawableRes].
     * The home-screen icon itself lives in the app module.
     */
    @DrawableRes val launcherForegroundRes: Int? = null
)

/**
 * Game-agnostic runtime controller for an active game plugin.
 *
 * Exposes live state for the shared shell (Cast scoreboard, active round badge) and
 * JSON snapshot/action hooks so `:sync` can synchronize any game over Bluetooth/WLAN
 * without knowing the game's internal rules.
 */
interface GameController {
    val gameId: String

    /** Monotonic revision counter bumped on every local or applied state mutation. */
    val stateVersion: StateFlow<Long>

    val hasActiveMatch: StateFlow<Boolean>
    val currentRound: StateFlow<Int?>
    val activeGroupName: StateFlow<String?>
    val castScoreboard: StateFlow<CastScoreboardState?>

    fun startMatch(group: PlayerGroup)
    fun endMatch()

    /** Serializes the current match state for broadcasting from Host -> Guests. */
    fun exportSyncSnapshotJson(): String?

    /** Applies a full authoritative state snapshot received from the Host. */
    fun applySyncSnapshotJson(snapshotJson: String): Boolean

    /** Applies a collaborative player action sent from a Guest -> Host. */
    fun applyRemoteActionJson(actionJson: String): Boolean

    /**
     * Builds a complete, game-agnostic stats record for archiving into `:stats`.
     * Returns null when no active match or no score data exists.
     */
    fun buildCompletedMatchRecord(completedAtEpochMs: Long = System.currentTimeMillis()): CompletedMatchRecord? = null

    /**
     * Builds a live stats snapshot of the active match (including the in-progress round)
     * so `:stats` can render live score progression charts mid-game.
     */
    fun buildLiveMatchSnapshot(): CompletedMatchRecord? = null
}

/**
 * Contract implemented once per game in `:games:<name>` and mounted by both:
 * - its standalone app in `:apps:<name>`, and
 * - the All-in-One hub app in `:apps:hub`.
 */
interface GameTrackerPlugin {
    val descriptor: GameDescriptor

    val lightColorScheme: ColorScheme
        get() = DefaultLightColorScheme

    val darkColorScheme: ColorScheme
        get() = DefaultDarkColorScheme

    fun createController(): GameController

    @Composable
    fun GameContent(
        controller: GameController,
        groups: List<PlayerGroup>,
        syncState: LocalSyncUiState,
        onSendRemoteAction: (String) -> Unit,
        onOpenLocalSync: () -> Unit,
        onGoToGroups: () -> Unit,
        onSwitchGame: (() -> Unit)?,
        onCompleteMatch: (CompletedMatchRecord) -> Unit,
        onOpenLiveStats: (() -> Unit)?,
        onUpdateGroupOrder: (groupId: String, orderedPlayerIds: List<String>) -> Unit = { _, _ -> }
    )

    /**
     * Full-screen scoreboard drawn on a TV or wireless display.
     * Override this to show the information spectators need for this game.
     */
    @Composable
    fun TvContent(controller: GameController) {
        val title = stringResource(descriptor.titleRes)
        val scoreboard by controller.castScoreboard.collectAsStateWithLifecycle()
        RankedScoreboardTv(title = title, scoreboard = scoreboard)
    }
}
