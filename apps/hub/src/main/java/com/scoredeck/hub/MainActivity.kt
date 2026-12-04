package com.scoredeck.hub

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.sync.SyncedScoreDeckActivity

/**
 * All-in-One ScoreDeck Hub app.
 *
 * Bundles every reusable `:games:*` module from [GameRegistry] so players can pick
 * any supported game from one app — and still host or join local Bluetooth/WLAN games
 * with friends using either the Hub or standalone per-game apps.
 */
class MainActivity : SyncedScoreDeckActivity() {

    override val gamePlugins: List<GameTrackerPlugin> = GameRegistry.allPlugins

    override val showHubGamePicker: Boolean = true

    override val appTitle: String
        get() = getString(R.string.app_name)

    override val appSubtitle: String
        get() = getString(R.string.app_tagline)

    override val versionLabel: String
        get() = getString(R.string.hub_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

    @Composable
    override fun rememberAppSubtitle(): String {
        val selectedId by sessionViewModel.selectedGameId.collectAsStateWithLifecycle()
        val plugin = currentPlugin(selectedId)
        return if (plugin != null) {
            stringResource(plugin.descriptor.titleRes)
        } else {
            appSubtitle
        }
    }

    @Composable
    override fun HubGamePickerContent(
        plugins: List<GameTrackerPlugin>,
        syncState: LocalSyncUiState,
        onSelectPlugin: (GameTrackerPlugin) -> Unit,
        onOpenLocalSync: () -> Unit
    ) {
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
            plugins = plugins,
            activeGameRounds = activeGameRounds,
            onSelectPlugin = onSelectPlugin
        )
    }
}
