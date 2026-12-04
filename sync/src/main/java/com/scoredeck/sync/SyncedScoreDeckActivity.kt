package com.scoredeck.sync

import android.app.Application
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.viewModels
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.scoredeck.core.BaseScoreDeckActivity
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.game.GameController
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.ComponentKind
import com.scoredeck.core.model.ComponentVersion
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ScoreDeckCoreVersion
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.sync.DiscoveredHost
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.sync.SyncRole
import com.scoredeck.stats.ScoreDeckStatsVersion
import com.scoredeck.stats.analytics.StatsAnalyticsEngine
import com.scoredeck.stats.ui.StatsOverlaySheets
import com.scoredeck.stats.ui.StatsScreen
import com.scoredeck.stats.viewmodel.StatsViewModel
import com.scoredeck.sync.ui.LocalSyncSheet
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Holds active [GameController] instances and the [NearbyLocalSyncManager] across
 * configuration changes (rotations, theme/language switches).
 */
class SyncedGameSessionViewModel(application: Application) : AndroidViewModel(application) {

    private val controllers = mutableMapOf<String, GameController>()
    private val _selectedGameId = MutableStateFlow<String?>(null)
    val selectedGameId: StateFlow<String?> = _selectedGameId.asStateFlow()

    private var hostBroadcastJob: Job? = null

    val syncManager: NearbyLocalSyncManager = NearbyLocalSyncManager(
        context = application.applicationContext,
        onSnapshotReceived = { gameId, snapshotJson ->
            val controller = controllers[gameId] ?: return@NearbyLocalSyncManager
            _selectedGameId.value = gameId
            controller.applySyncSnapshotJson(snapshotJson)
        },
        onRemoteActionReceived = { gameId, actionJson, _ ->
            val controller = controllers[gameId] ?: return@NearbyLocalSyncManager
            controller.applyRemoteActionJson(actionJson)
        },
        onHostEndedMatch = { gameId ->
            controllers[gameId]?.endMatch()
        }
    )

    val syncState: StateFlow<LocalSyncUiState> = syncManager.state

    fun registerPlugins(plugins: List<GameTrackerPlugin>, autoSelectSingle: Boolean) {
        plugins.forEach { plugin ->
            controllers.getOrPut(plugin.descriptor.id) { plugin.createController() }
        }
        if (autoSelectSingle && _selectedGameId.value == null && plugins.size == 1) {
            _selectedGameId.value = plugins.first().descriptor.id
        }
    }

    fun controllerFor(gameId: String): GameController? = controllers[gameId]

    fun selectGame(gameId: String?) {
        _selectedGameId.value = gameId
    }

    fun startHosting(gameId: String, gameTitle: String) {
        val controller = controllers[gameId] ?: return
        val groupName = controller.activeGroupName.value.orEmpty()
        val initialSnapshot = controller.exportSyncSnapshotJson()
        syncManager.startHosting(
            gameId = gameId,
            gameTitle = gameTitle,
            groupName = groupName,
            initialSnapshotJson = initialSnapshot
        )
        observeHostChanges(controller)
    }

    fun startDiscovering(filterGameId: String?) {
        syncManager.startDiscovering(filterGameId)
    }

    fun stopDiscovering() {
        syncManager.stopDiscovering()
    }

    fun joinHost(host: DiscoveredHost) {
        if (controllers.containsKey(host.gameId)) {
            _selectedGameId.value = host.gameId
        }
        syncManager.joinHost(host)
    }

    fun setAllowGuestEdits(allow: Boolean) {
        syncManager.setAllowGuestEdits(allow)
    }

    fun sendGuestAction(gameId: String, actionJson: String) {
        syncManager.sendGuestAction(gameId, actionJson)
    }

    fun disconnectSync() {
        hostBroadcastJob?.cancel()
        hostBroadcastJob = null
        syncManager.disconnectAll()
    }

    private fun observeHostChanges(controller: GameController) {
        hostBroadcastJob?.cancel()
        hostBroadcastJob = viewModelScope.launch {
            controller.stateVersion.collectLatest {
                if (syncManager.state.value.role != SyncRole.HOST) return@collectLatest
                val snapshot = controller.exportSyncSnapshotJson()
                if (snapshot != null) {
                    syncManager.broadcastSnapshot(controller.gameId, snapshot)
                } else {
                    syncManager.broadcastMatchEnded(controller.gameId)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        hostBroadcastJob?.cancel()
        syncManager.disconnectAll()
    }
}

/**
 * Shared base Activity for any ScoreDeck app (both standalone per-game apps and the All-in-One Hub)
 * that mounts one or more [GameTrackerPlugin] modules with automatic Bluetooth + WLAN local sync.
 */
abstract class SyncedScoreDeckActivity : BaseScoreDeckActivity() {

    protected val sessionViewModel: SyncedGameSessionViewModel by viewModels()
    protected val statsViewModel: StatsViewModel by viewModels()

    /** Game plugins bundled in this app (1 for a standalone app, N for the All-in-One Hub). */
    abstract val gamePlugins: List<GameTrackerPlugin>

    /** When true (All-in-One Hub), shows the game selector when no game is selected. */
    open val showHubGamePicker: Boolean = false

    override val supportsLocalSync: Boolean = true
    override val hasStatsTab: Boolean = true

    private var showLocalSyncSheet by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        sessionViewModel.registerPlugins(
            plugins = gamePlugins,
            autoSelectSingle = !showHubGamePicker
        )
        super.onCreate(savedInstanceState)
    }

    protected fun currentPlugin(selectedGameId: String?): GameTrackerPlugin? {
        return when {
            selectedGameId != null -> gamePlugins.firstOrNull { it.descriptor.id == selectedGameId }
            !showHubGamePicker -> gamePlugins.firstOrNull()
            else -> null
        }
    }

    /** Last game this app should offer from Groups when none is open. Hub overrides this. */
    protected open fun lastPlayedGameId(): String? = null

    @Composable
    protected open fun rememberLastPlayedGameId(): String? = null

    @Composable
    override fun rememberGroupPlayGame(): GameDescriptor? {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val lastPlayedId = rememberLastPlayedGameId()
        val gameId = GroupPlayTarget.resolve(
            selectedGameId = selectedId,
            lastPlayedGameId = lastPlayedId,
            pluginIds = gamePlugins.map { it.descriptor.id }
        )
        return gamePlugins.firstOrNull { it.descriptor.id == gameId }?.descriptor
    }

    @Composable
    override fun rememberBrandIcon(): ImageVector {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        return currentPlugin(selectedId)?.descriptor?.icon ?: brandIcon
    }

    @Composable
    override fun rememberBrandLauncherForegroundRes(): Int? {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        return currentPlugin(selectedId)?.descriptor?.launcherForegroundRes
    }

    @Composable
    override fun rememberLightColorScheme(): ColorScheme {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        return currentPlugin(selectedId)?.lightColorScheme ?: lightColorScheme
    }

    @Composable
    override fun rememberDarkColorScheme(): ColorScheme {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        return currentPlugin(selectedId)?.darkColorScheme ?: darkColorScheme
    }

    @Composable
    override fun rememberComponentVersions(): List<ComponentVersion> {
        val trackerVersions = gamePlugins.map { plugin ->
            ComponentVersion(
                id = "tracker:${plugin.descriptor.id}",
                displayName = stringResource(plugin.descriptor.titleRes),
                versionName = plugin.descriptor.version,
                kind = ComponentKind.TRACKER
            )
        }
        val moduleVersions = listOf(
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
            ),
            ComponentVersion(
                id = "sync",
                displayName = stringResource(CoreR.string.settings_module_sync),
                versionName = ScoreDeckSyncVersion.VERSION_NAME,
                kind = ComponentKind.MODULE
            )
        )
        return trackerVersions + moduleVersions
    }

    @Composable
    override fun TvScreen() {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId)
        val controller = plugin?.let { sessionViewModel.controllerFor(it.descriptor.id) }
        if (plugin != null && controller != null) {
            plugin.TvContent(controller)
        } else {
            CastTvWaiting(title = appTitle)
        }
    }

    @Composable
    override fun rememberCastScoreboard(): CastScoreboardState? {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId) ?: return null
        val controller = sessionViewModel.controllerFor(plugin.descriptor.id) ?: return null
        val scoreboard by controller.castScoreboard.collectAsStateWithLifecycle()
        return scoreboard
    }

    @Composable
    override fun isGameRunning(): Boolean {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId) ?: return false
        val controller = sessionViewModel.controllerFor(plugin.descriptor.id) ?: return false
        val running by controller.hasActiveMatch.collectAsStateWithLifecycle()
        return running
    }

    @Composable
    override fun currentGameRound(): Int? {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId) ?: return null
        val controller = sessionViewModel.controllerFor(plugin.descriptor.id) ?: return null
        val round by controller.currentRound.collectAsStateWithLifecycle()
        return round
    }

    @Composable
    override fun isLocalSyncActive(): Boolean {
        val syncState by sessionViewModel.syncState.collectAsStateWithLifecycle()
        return syncState.isActive
    }

    @Composable
    override fun localSyncPeerCount(): Int {
        val syncState by sessionViewModel.syncState.collectAsStateWithLifecycle()
        return syncState.connectedPeers.size
    }

    override fun onOpenLocalSync() {
        showLocalSyncSheet = true
    }

    override fun onPlayWithGroup(group: PlayerGroup) {
        val gameId = GroupPlayTarget.resolve(
            selectedGameId = sessionViewModel.selectedGameId.value,
            lastPlayedGameId = lastPlayedGameId(),
            pluginIds = gamePlugins.map { it.descriptor.id }
        ) ?: return
        sessionViewModel.selectGame(gameId)
        sessionViewModel.controllerFor(gameId)?.startMatch(group)
    }

    /**
     * Optional override for Hub apps to render a game library/picker when no game is selected.
     */
    @Composable
    open fun HubGamePickerContent(
        plugins: List<GameTrackerPlugin>,
        syncState: LocalSyncUiState,
        onSelectPlugin: (GameTrackerPlugin) -> Unit,
        onOpenLocalSync: () -> Unit
    ) = Unit

    @Composable
    override fun GameTabContent(
        groups: List<PlayerGroup>,
        onGoToGroups: () -> Unit
    ) {
        val coreState by coreViewModel.uiState.collectAsStateWithLifecycle()
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val syncState by sessionViewModel.syncState.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId)

        BackHandler(
            enabled = showHubGamePicker &&
                selectedId != null &&
                coreState.selectedTab == AppTab.GAME
        ) {
            sessionViewModel.selectGame(null)
        }

        // When a guest connects and receives a match, keep them focused on the Game tab
        LaunchedEffect(syncState.role, syncState.activeGameId) {
            if (syncState.isGuest && syncState.activeGameId != null) {
                coreViewModel.selectTab(AppTab.GAME)
            }
        }

        if (plugin == null) {
            HubGamePickerContent(
                plugins = gamePlugins,
                syncState = syncState,
                onSelectPlugin = { chosen -> sessionViewModel.selectGame(chosen.descriptor.id) },
                onOpenLocalSync = { showLocalSyncSheet = true }
            )
            return
        }

        val controller = sessionViewModel.controllerFor(plugin.descriptor.id) ?: return
        plugin.GameContent(
            controller = controller,
            groups = groups,
            syncState = syncState,
            onSendRemoteAction = { actionJson ->
                sessionViewModel.sendGuestAction(plugin.descriptor.id, actionJson)
            },
            onOpenLocalSync = { showLocalSyncSheet = true },
            onGoToGroups = onGoToGroups,
            onSwitchGame = if (showHubGamePicker) {
                { sessionViewModel.selectGame(null) }
            } else {
                null
            },
            onCompleteMatch = { completedRecord ->
                statsViewModel.recordCompletedMatch(completedRecord, openSummaryAfterSave = true)
            },
            onOpenLiveStats = {
                controller.buildLiveMatchSnapshot()?.let { live ->
                    statsViewModel.inspectMatch(live)
                }
            }
        )
    }

    @Composable
    override fun StatsTabContent() {
        val coreState by coreViewModel.uiState.collectAsStateWithLifecycle()
        val statsState by statsViewModel.uiState.collectAsStateWithLifecycle()
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId)
        val controller = plugin?.let { sessionViewModel.controllerFor(it.descriptor.id) }
        val stateVer = controller?.stateVersion?.collectAsStateWithLifecycle()?.value ?: 0L
        val liveSnapshot = androidx.compose.runtime.remember(controller, stateVer) {
            controller?.buildLiveMatchSnapshot()
        }
        val groupAccentColors = androidx.compose.runtime.remember(
            coreState.groups,
            coreState.deletedGroups
        ) {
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
            onInspectMatch = { match -> statsViewModel.inspectMatch(match) },
            onInspectPlayer = { key -> statsViewModel.inspectPlayer(key) },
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

    @Composable
    override fun LocalSyncOverlay() {
        if (!showLocalSyncSheet) return

        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val syncState by sessionViewModel.syncState.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId)
        val controller = plugin?.let { sessionViewModel.controllerFor(it.descriptor.id) }
        val hasActiveMatch = controller?.hasActiveMatch?.collectAsStateWithLifecycle()?.value ?: false
        val currentGameTitle = plugin?.let { getString(it.descriptor.titleRes) }
        val supportedIds = gamePlugins.map { it.descriptor.id }.toSet()
        val filterGameId = if (gamePlugins.size == 1) gamePlugins.first().descriptor.id else null

        LocalSyncSheet(
            syncState = syncState,
            canHostCurrentGame = plugin != null && hasActiveMatch,
            currentGameTitle = currentGameTitle,
            supportedGameIds = supportedIds,
            onHostGame = {
                if (plugin != null && currentGameTitle != null) {
                    sessionViewModel.startHosting(plugin.descriptor.id, currentGameTitle)
                }
            },
            onStartScan = { sessionViewModel.startDiscovering(filterGameId) },
            onStopScan = { sessionViewModel.stopDiscovering() },
            onJoinHost = { host ->
                sessionViewModel.joinHost(host)
                showLocalSyncSheet = false
            },
            onToggleAllowGuestEdits = sessionViewModel::setAllowGuestEdits,
            onDisconnect = sessionViewModel::disconnectSync,
            onDismiss = {
                sessionViewModel.stopDiscovering()
                showLocalSyncSheet = false
            }
        )
    }
}
