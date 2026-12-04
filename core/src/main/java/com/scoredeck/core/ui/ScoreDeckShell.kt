package com.scoredeck.core.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.ComponentVersion
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.ui.components.CastControlSheet
import com.scoredeck.core.ui.components.FloatingPillNavBar
import com.scoredeck.core.ui.components.ScoreDeckTopBar
import com.scoredeck.core.ui.components.TvPreviewDialog
import com.scoredeck.core.ui.screens.GroupsScreen
import com.scoredeck.core.ui.screens.SettingsScreen
import com.scoredeck.core.viewmodel.CoreUiState

/**
 * Reusable ScoreDeck application shell shared by every sub-app.
 *
 * Updating this shell (or any pill component, theme token, Cast dialog, Groups screen, or Settings screen)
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
    activeGameRound: Int?,
    onSelectTab: (AppTab) -> Unit,
    onUpsertGroup: (PlayerGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onRestoreGroup: (String) -> Unit = {},
    onForgetDeletedGroup: (String) -> Unit = {},
    onPlayWithGroup: (PlayerGroup) -> Unit,
    playGame: GameDescriptor? = null,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onConnectCastDisplay: (String) -> Unit,
    onDisconnectCast: () -> Unit,
    onCastSheetVisible: (Boolean) -> Unit,
    onSendFeedback: () -> Unit = {},
    onSetBigScreenPreview: (Boolean) -> Unit,
    tvContent: @Composable () -> Unit,
    brandIcon: ImageVector = Icons.Rounded.Style,
    @DrawableRes brandLauncherForegroundRes: Int? = null,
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
    var showCastSheet by remember { mutableStateOf(false) }
    var awaitingCastConnect by remember { mutableStateOf(false) }

    BackHandler(enabled = onNavigateBackTab != null && coreState.canNavigateBackTab) {
        onNavigateBackTab?.invoke()
    }

    LaunchedEffect(showCastSheet) {
        onCastSheetVisible(showCastSheet)
    }

    LaunchedEffect(coreState.externalDisplays, awaitingCastConnect) {
        if (awaitingCastConnect && coreState.externalDisplays.any { it.isConnected }) {
            awaitingCastConnect = false
            showCastSheet = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ScoreDeckTopBar(
                appTitle = appTitle,
                appSubtitle = appSubtitle,
                isCasting = coreState.isCasting,
                onCastClick = { showCastSheet = true },
                brandIcon = brandIcon,
                brandLauncherForegroundRes = brandLauncherForegroundRes,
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
                            onOpenCastSheet = { showCastSheet = true },
                            onSendFeedback = onSendFeedback,
                            extraGameplaySettings = extraGameplaySettings
                        )
                    }
                }
            }

            FloatingPillNavBar(
                selectedTab = coreState.selectedTab,
                hasActiveGame = hasActiveGame,
                activeGameRound = activeGameRound,
                showStatsTab = statsContent != null,
                onSelectTab = onSelectTab,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showCastSheet) {
        CastControlSheet(
            externalDisplays = coreState.externalDisplays,
            onConnectDisplay = { screenId ->
                awaitingCastConnect = true
                onConnectCastDisplay(screenId)
            },
            onDisconnect = {
                awaitingCastConnect = false
                onDisconnectCast()
            },
            onOpenBigScreenPreview = { onSetBigScreenPreview(true) },
            onDismiss = { showCastSheet = false }
        )
    }

    if (coreState.isBigScreenPreviewOpen) {
        TvPreviewDialog(onDismiss = { onSetBigScreenPreview(false) }) {
            tvContent()
        }
    }
}
