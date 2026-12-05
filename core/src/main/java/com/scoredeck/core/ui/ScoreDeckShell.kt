package com.scoredeck.core.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.model.ActiveGroupPlayMatch
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.ComponentVersion
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.ui.components.FloatingPillNavBar
import com.scoredeck.core.ui.components.ScoreDeckTopBar
import com.scoredeck.core.ui.screens.GroupsScreen
import com.scoredeck.core.ui.screens.SettingsScreen
import com.scoredeck.core.viewmodel.CoreUiState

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
    onPlayWithGroup: (PlayerGroup) -> Unit,
    activeGroupPlayMatch: ActiveGroupPlayMatch? = null,
    onReplaceGameWithGroup: (PlayerGroup, Boolean) -> Unit = { group, _ -> onPlayWithGroup(group) },
    onResumeGroupPlayGame: () -> Unit = {},
    playGame: GameDescriptor? = null,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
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
            Crossfade(
                targetState = coreState.selectedTab,
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "mainTabTransition",
                modifier = Modifier.fillMaxSize()
            ) { tab ->
                when (tab) {
                    AppTab.GROUPS -> {
                        GroupsScreen(
                            groups = coreState.groups,
                            deletedGroups = coreState.deletedGroups,
                            onUpsertGroup = onUpsertGroup,
                            onDeleteGroup = onDeleteGroup,
                            onRestoreGroup = onRestoreGroup,
                            onForgetDeletedGroup = onForgetDeletedGroup,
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
                            playGame = playGame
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
                            onSelectLanguage = onSelectLanguage,
                            onToggleKeepScreenOn = onToggleKeepScreenOn,
                            onOpenCastSheet = if (showCast) onOpenCast else null,
                            onSendFeedback = onSendFeedback,
                            extraGameplaySettings = extraGameplaySettings
                        )
                    }
                }
            }

            FloatingPillNavBar(
                selectedTab = coreState.selectedTab,
                hasActiveGame = hasActiveGame,
                activeGroupName = activeGroupName,
                gameIcon = brandIcon,
                gameIconDrawableRes = brandLauncherForegroundRes,
                showStatsTab = statsContent != null,
                onSelectTab = onSelectTab,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
