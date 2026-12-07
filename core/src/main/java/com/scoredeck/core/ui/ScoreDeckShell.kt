package com.scoredeck.core.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.model.ActiveGroupPlayMatch
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.ComponentVersion
import com.scoredeck.core.model.NavBarPosition
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.ui.components.FloatingPillNavBar
import com.scoredeck.core.ui.components.LocalTabSwipeLock
import com.scoredeck.core.ui.components.NavTabSwipe
import com.scoredeck.core.ui.components.ScoreDeckTopBar
import com.scoredeck.core.ui.components.TabSwipeLockController
import com.scoredeck.core.ui.screens.GroupsScreen
import com.scoredeck.core.ui.screens.SettingsScreen
import com.scoredeck.core.viewmodel.CoreUiState
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Reusable ScoreDeck application shell shared by every sub-app.
 *
 * Updating this shell (or any pill component, theme token, Groups screen, or Settings screen)
 * updates the look and feel of every sub-app built on top of `:core`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScoreDeckShell(
    appTitle: String,
    appSubtitle: String,
    versionLabel: String,
    coreState: CoreUiState,
    hasActiveGame: Boolean,
    activeGroupName: String?,
    onSelectTab: (AppTab) -> Unit,
    onUpsertGroup: (PlayerGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onRestoreGroup: (String) -> Unit = {},
    onForgetDeletedGroup: (String) -> Unit = {},
    onReorderGroups: (List<String>) -> Unit = {},
    onPlayWithGroup: (PlayerGroup) -> Unit,
    activeGroupPlayMatch: ActiveGroupPlayMatch? = null,
    onReplaceGameWithGroup: (PlayerGroup, Boolean) -> Unit = { group, _ -> onPlayWithGroup(group) },
    onResumeGroupPlayGame: () -> Unit = {},
    playGame: GameDescriptor? = null,
    playableGames: List<GameDescriptor> = emptyList(),
    activeMatchesByGameId: Map<String, ActiveGroupPlayMatch> = emptyMap(),
    onPlayGroupWithGame: (PlayerGroup, GameDescriptor) -> Unit = { group, _ -> onPlayWithGroup(group) },
    onReplaceGroupWithGame: (PlayerGroup, GameDescriptor, Boolean) -> Unit = { group, _, savePrevious ->
        onReplaceGameWithGroup(group, savePrevious)
    },
    onResumeGroupGame: (GameDescriptor) -> Unit = { onResumeGroupPlayGame() },
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleCollapseNavBar: (Boolean) -> Unit,
    onSelectNavBarPosition: (NavBarPosition) -> Unit = {},
    onSelectNavBarAutoHideSeconds: (Int) -> Unit = {},
    onToggleSwipeTabsBetweenScreens: (Boolean) -> Unit = {},
    onToggleSwipeNavBubble: (Boolean) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onSendFeedback: () -> Unit = {},
    brandIcon: ImageVector = Icons.Rounded.Style,
    @DrawableRes brandLauncherForegroundRes: Int? = null,
    showCast: Boolean = false,
    isCasting: Boolean = false,
    onOpenCast: (() -> Unit)? = null,
    showLocalSync: Boolean = false,
    isLocalSyncActive: Boolean = false,
    localSyncPeerCount: Int = 0,
    onOpenLocalSync: (() -> Unit)? = null,
    componentVersions: List<ComponentVersion> = emptyList(),
    extraGameplaySettings: (@Composable ColumnScope.() -> Unit)? = null,
    statsContent: (@Composable () -> Unit)? = null,
    onNavigateBackTab: (() -> Unit)? = null,
    gameContent: @Composable (groups: List<PlayerGroup>, onGoToGroups: () -> Unit) -> Unit
) {
    BackHandler(enabled = onNavigateBackTab != null && coreState.canNavigateBackTab) {
        onNavigateBackTab?.invoke()
    }

    val showStatsTab = statsContent != null
    val tabs = remember(showStatsTab) { NavTabSwipe.orderedTabs(showStatsTab = showStatsTab) }
    val selectedIndex = NavTabSwipe.pageIndexFor(coreState.selectedTab, showStatsTab = showStatsTab)
    val pagerState = rememberPagerState(initialPage = selectedIndex) { tabs.size }
    val swipeLockController = remember { TabSwipeLockController() }
    val latestSelectedTab by rememberUpdatedState(coreState.selectedTab)
    val latestTabs by rememberUpdatedState(tabs)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    val pagerAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var programmaticTargetPage by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(selectedIndex, tabs) {
        if (pagerState.currentPage != selectedIndex ||
            pagerState.targetPage != selectedIndex ||
            abs(pagerState.currentPageOffsetFraction) > 0.001f
        ) {
            programmaticTargetPage = selectedIndex
            try {
                pagerState.animateScrollToPage(
                    page = selectedIndex,
                    animationSpec = pagerAnimationSpec
                )
            } finally {
                if (programmaticTargetPage == selectedIndex) {
                    programmaticTargetPage = null
                }
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { (settled, scrolling) ->
                if (!scrolling && programmaticTargetPage == null) {
                    val settledTab = latestTabs.getOrNull(settled) ?: return@collect
                    if (settledTab != latestSelectedTab) {
                        latestOnSelectTab(settledTab)
                    }
                }
            }
    }

    val canSwipeScreens = NavTabSwipe.canSwipeScreen(
        swipeTabsEnabled = coreState.settings.swipeTabsBetweenScreens,
        selectedTab = coreState.selectedTab,
        hasActiveGame = hasActiveGame,
        isSwipeLocked = swipeLockController.isLocked
    )
    val displayedNavTab = if (programmaticTargetPage != null) {
        coreState.selectedTab
    } else {
        tabs.getOrElse(pagerState.currentPage) { coreState.selectedTab }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ScoreDeckTopBar(
                appTitle = appTitle,
                appSubtitle = appSubtitle,
                brandIcon = brandIcon,
                brandLauncherForegroundRes = brandLauncherForegroundRes,
                showCast = showCast,
                isCasting = isCasting,
                onCastClick = onOpenCast,
                showLocalSync = showLocalSync,
                isLocalSyncActive = isLocalSyncActive,
                localSyncPeerCount = localSyncPeerCount,
                onLocalSyncClick = onOpenLocalSync
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = canSwipeScreens,
                key = { index -> tabs[index].name },
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val tab = tabs[pageIndex]
                val pageSwipeLock = if (tab == coreState.selectedTab) swipeLockController else null
                CompositionLocalProvider(LocalTabSwipeLock provides pageSwipeLock) {
                    when (tab) {
                        AppTab.GROUPS -> {
                            GroupsScreen(
                                groups = coreState.groups,
                                deletedGroups = coreState.deletedGroups,
                                onUpsertGroup = onUpsertGroup,
                                onDeleteGroup = onDeleteGroup,
                                onRestoreGroup = onRestoreGroup,
                                onForgetDeletedGroup = onForgetDeletedGroup,
                                onReorderGroups = onReorderGroups,
                                onPlayWithGroup = { group ->
                                    onPlayWithGroup(group)
                                    onSelectTab(AppTab.GAME)
                                },
                                activePlayMatch = activeGroupPlayMatch,
                                onReplaceActiveMatch = { group, savePrevious ->
                                    onReplaceGameWithGroup(group, savePrevious)
                                    onSelectTab(AppTab.GAME)
                                },
                                onResumeActiveMatch = {
                                    onResumeGroupPlayGame()
                                    onSelectTab(AppTab.GAME)
                                },
                                playGame = playGame,
                                playableGames = playableGames,
                                activeMatchesByGameId = activeMatchesByGameId,
                                onPlayGroupWithGame = { group, game ->
                                    onPlayGroupWithGame(group, game)
                                    onSelectTab(AppTab.GAME)
                                },
                                onReplaceGroupWithGame = { group, game, savePrevious ->
                                    onReplaceGroupWithGame(group, game, savePrevious)
                                    onSelectTab(AppTab.GAME)
                                },
                                onResumeGroupGame = { game ->
                                    onResumeGroupGame(game)
                                    onSelectTab(AppTab.GAME)
                                },
                            )
                        }

                        AppTab.GAME -> {
                            gameContent(coreState.groups) {
                                onSelectTab(AppTab.GROUPS)
                            }
                        }

                        AppTab.STATS -> {
                            statsContent?.invoke()
                        }

                        AppTab.SETTINGS -> {
                            SettingsScreen(
                                settings = coreState.settings,
                                versionLabel = versionLabel,
                                componentVersions = componentVersions,
                                onSelectThemeMode = onSelectThemeMode,
                                onToggleDynamicColor = onToggleDynamicColor,
                                onToggleCollapseNavBar = onToggleCollapseNavBar,
                                onSelectNavBarPosition = onSelectNavBarPosition,
                                onSelectNavBarAutoHideSeconds = onSelectNavBarAutoHideSeconds,
                                onToggleSwipeTabsBetweenScreens = onToggleSwipeTabsBetweenScreens,
                                onToggleSwipeNavBubble = onToggleSwipeNavBubble,
                                onSelectLanguage = onSelectLanguage,
                                onToggleKeepScreenOn = onToggleKeepScreenOn,
                                onOpenCastSheet = if (showCast) onOpenCast else null,
                                onSendFeedback = onSendFeedback,
                                extraGameplaySettings = extraGameplaySettings
                            )
                        }
                    }
                }
            }

            FloatingPillNavBar(
                selectedTab = displayedNavTab,
                hasActiveGame = hasActiveGame,
                activeGroupName = activeGroupName,
                gameIcon = brandIcon,
                gameIconDrawableRes = brandLauncherForegroundRes,
                showStatsTab = showStatsTab,
                collapseWhenIdle = coreState.settings.collapseNavBarWhenIdle,
                position = coreState.settings.navBarPosition,
                autoHideDelayMillis = coreState.settings.navBarAutoHideSeconds * 1_000L,
                swipeBubbleEnabled = coreState.settings.swipeNavBubble,
                onSelectTab = onSelectTab,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
