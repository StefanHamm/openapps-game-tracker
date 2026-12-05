package com.scoredeck.hub

import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * All-in-One ScoreDeck Hub app.
 *
 * Bundles every reusable `:games:*` module from [GameRegistry]. The overview starts
 * empty; players add the counters they want and can hold one to rearrange or remove them. Hosting
 * and joining local Bluetooth/WLAN games still works with the Hub or a standalone app.
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = GameRegistry.allPlugins

    private val libraryViewModel: HubLibraryViewModel by viewModels()

    override val showHubGamePicker: Boolean = true

    override val appTitleRes: Int = R.string.app_name

    override val appSubtitleRes: Int = R.string.app_tagline

    override val brandIconRes: Int = R.drawable.ic_app_icon

    override val appVersionName: String = BuildConfig.VERSION_NAME

    override val appVersionCode: Int = BuildConfig.VERSION_CODE

    override fun lastPlayedGameId(): String? = libraryViewModel.lastPlayedId.value

    @Composable
    override fun rememberLastPlayedGameId(): String? {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        LaunchedEffect(selectedId) {
            selectedId?.let(libraryViewModel::rememberPlayed)
        }
        val lastPlayedId by libraryViewModel.lastPlayedId.collectAsStateWithLifecycle()
        return lastPlayedId
    }

    @Composable
    override fun HubGamePickerContent(
        plugins: List<GameTrackerPlugin>,
        syncState: LocalSyncUiState,
        onSelectPlugin: (GameTrackerPlugin) -> Unit,
        onOpenLocalSync: () -> Unit
    ) {
        val pinnedIds by libraryViewModel.pinnedIds.collectAsStateWithLifecycle()
        val savedIds = pinnedIds ?: return
        val pinnedPlugins = remember(plugins, savedIds) {
            val byId = plugins.associateBy { it.descriptor.id }
            savedIds.mapNotNull { byId[it] }
        }
        val activeGameRounds = buildMap {
            plugins.forEach { plugin ->
                val controller = sessionViewModel.controllerFor(plugin.descriptor.id)
                if (controller != null) {
                    val running by controller.hasActiveMatch.collectAsStateWithLifecycle()
                    val round by controller.currentRound.collectAsStateWithLifecycle()
                    if (running) {
                        put(plugin.descriptor.id, round)
                    }
                }
            }
        }
        HubGamePickerScreen(
            pinnedPlugins = pinnedPlugins,
            catalog = plugins,
            pinnedIds = savedIds.toSet(),
            activeGameRounds = activeGameRounds,
            onSelectPlugin = onSelectPlugin,
            onAddPlugin = { chosen -> libraryViewModel.add(chosen.descriptor.id) },
            onRemovePlugin = { chosen -> libraryViewModel.remove(chosen.descriptor.id) },
            onReorderPlugins = { orderedIds -> libraryViewModel.reorder(orderedIds) }
        )
    }
}
