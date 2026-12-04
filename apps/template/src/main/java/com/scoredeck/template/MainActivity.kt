package com.scoredeck.template

import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.core.BaseScoreDeckActivity
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.ComponentKind
import com.scoredeck.core.model.ComponentVersion
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ScoreDeckCoreVersion
import com.scoredeck.stats.ScoreDeckStatsVersion
import com.scoredeck.stats.analytics.StatsAnalyticsEngine
import com.scoredeck.stats.ui.StatsOverlaySheets
import com.scoredeck.stats.ui.StatsScreen
import com.scoredeck.stats.viewmodel.StatsViewModel

/**
 * Minimal Starter Template App.
 * Copy this module to spin up any new card/board game app with the shared `:core` look & feel
 * and the cross-app `:stats` module.
 */
class MainActivity : BaseScoreDeckActivity() {

    private val gameViewModel: TemplateGameViewModel by viewModels()
    private val statsViewModel: StatsViewModel by viewModels()

    override val hasStatsTab: Boolean = true

    override val appTitle: String
        get() = getString(R.string.app_name)

    override val appSubtitle: String
        get() = getString(R.string.app_tagline)

    override val versionLabel: String
        get() = getString(R.string.template_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

    @Composable
    override fun rememberComponentVersions(): List<ComponentVersion> = listOf(
        ComponentVersion(
            id = "core",
            displayName = stringResource(CoreR.string.settings_module_core),
            versionName = ScoreDeckCoreVersion.VERSION_NAME,
            kind = ComponentKind.MODULE
        ),
        ComponentVersion(
            id = "stats",
            displayName = stringResource(CoreR.string.settings_module_stats),
            versionName = ScoreDeckStatsVersion.VERSION_NAME,
            kind = ComponentKind.MODULE
        )
    )

    @Composable
    override fun TvScreen() {
        val match by gameViewModel.match.collectAsStateWithLifecycle()
        TemplateTvScreen(
            match = match,
            gameTitle = stringResource(R.string.template_game_name)
        )
    }

    @Composable
    override fun rememberCastScoreboard(): CastScoreboardState? {
        val match by gameViewModel.match.collectAsStateWithLifecycle()
        return match?.toCastScoreboard(stringResource(R.string.template_game_name))
    }

    @Composable
    override fun isGameRunning(): Boolean {
        val match by gameViewModel.match.collectAsStateWithLifecycle()
        return match != null
    }

    override fun onPlayWithGroup(group: PlayerGroup) {
        gameViewModel.startMatch(group = group, targetScore = 100)
    }

    @Composable
    override fun GameTabContent(
        groups: List<PlayerGroup>,
        onGoToGroups: () -> Unit
    ) {
        val match by gameViewModel.match.collectAsStateWithLifecycle()
        val gameName = stringResource(R.string.template_game_name)
        TemplateGameScreen(
            match = match,
            groups = groups,
            onStartMatch = gameViewModel::startMatch,
            onAddPoints = gameViewModel::addPoints,
            onPreviousRound = gameViewModel::previousRound,
            onNextRound = gameViewModel::nextRound,
            onRematch = gameViewModel::rematch,
            onSaveAndEndMatch = {
                match?.toMatchRecord(
                    gameTitle = gameName,
                    completedAtEpochMs = System.currentTimeMillis(),
                    isLive = false
                )?.let { record ->
                    statsViewModel.recordCompletedMatch(record, openSummaryAfterSave = true)
                }
                gameViewModel.endMatch()
            },
            onEndMatch = gameViewModel::endMatch,
            onOpenLiveStats = {
                match?.toMatchRecord(
                    gameTitle = gameName,
                    completedAtEpochMs = System.currentTimeMillis(),
                    isLive = true
                )?.let { live ->
                    statsViewModel.inspectMatch(live)
                }
            },
            onGoToGroups = onGoToGroups
        )
    }

    @Composable
    override fun StatsTabContent() {
        val coreState by coreViewModel.uiState.collectAsStateWithLifecycle()
        val statsState by statsViewModel.uiState.collectAsStateWithLifecycle()
        val match by gameViewModel.match.collectAsStateWithLifecycle()
        val gameName = stringResource(R.string.template_game_name)
        val liveSnapshot = remember(match, gameName) {
            match?.toMatchRecord(
                gameTitle = gameName,
                completedAtEpochMs = System.currentTimeMillis(),
                isLive = true
            )
        }
        val groupAccentColors = remember(coreState.groups, coreState.deletedGroups) {
            buildMap {
                coreState.deletedGroups.forEach { group ->
                    put(StatsAnalyticsEngine.normalizeGroupKey(group.name), group.accentColorHex)
                }
                coreState.groups.forEach { group ->
                    put(StatsAnalyticsEngine.normalizeGroupKey(group.name), group.accentColorHex)
                }
            }
        }

        StatsScreen(
            uiState = statsState,
            liveMatchSnapshot = liveSnapshot,
            onSelectSubTab = statsViewModel::selectSubTab,
            onSelectGameFilter = statsViewModel::setGameFilter,
            onSelectGroupFilter = statsViewModel::setGroupFilter,
            onSelectPlayerFilter = statsViewModel::setPlayerFilter,
            onSelectPlayerSort = statsViewModel::setPlayerSort,
            onPlayerSearchChange = statsViewModel::setPlayerSearchQuery,
            onInspectMatch = statsViewModel::inspectMatch,
            onInspectPlayer = statsViewModel::inspectPlayer,
            onDeleteMatch = statsViewModel::deleteMatch,
            onClearAllHistory = statsViewModel::clearAllHistory,
            onGoToGame = { coreViewModel.selectTab(AppTab.GAME) },
            groupAccentColors = groupAccentColors
        )
    }

    @Composable
    override fun StatsOverlay() {
        val statsState by statsViewModel.uiState.collectAsStateWithLifecycle()
        StatsOverlaySheets(
            uiState = statsState,
            onInspectMatch = statsViewModel::inspectMatch,
            onInspectPlayer = statsViewModel::inspectPlayer,
            onDeleteMatch = statsViewModel::deleteMatch
        )
    }
}
