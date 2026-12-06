package com.scoredeck.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scoredeck.core.game.GameController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.activeMatchesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scoredeck_active_matches"
)

@Serializable
data class PersistedActiveMatches(
    val snapshots: Map<String, String> = emptyMap(),
    val selectedGameId: String? = null
)

object ActiveMatchCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: PersistedActiveMatches): String = json.encodeToString(state)

    fun decode(rawJson: String?): PersistedActiveMatches {
        if (rawJson.isNullOrBlank()) return PersistedActiveMatches()
        return runCatching {
            json.decodeFromString<PersistedActiveMatches>(rawJson)
        }.getOrElse { PersistedActiveMatches() }
    }
}

/**
 * Pure state-transition helpers for persisting and restoring running [GameController] sessions.
 */
object ActiveMatchPersistence {

    fun withUpdatedSnapshot(
        current: PersistedActiveMatches,
        gameId: String,
        snapshotJson: String?
    ): PersistedActiveMatches {
        val nextSnapshots = if (snapshotJson != null) {
            current.snapshots + (gameId to snapshotJson)
        } else {
            current.snapshots - gameId
        }
        val nextSelected = if (snapshotJson == null && current.selectedGameId == gameId) {
            null
        } else {
            current.selectedGameId
        }
        return current.copy(
            snapshots = nextSnapshots,
            selectedGameId = nextSelected
        )
    }

    fun withSelectedGameId(
        current: PersistedActiveMatches,
        selectedGameId: String?
    ): PersistedActiveMatches = current.copy(selectedGameId = selectedGameId)

    /**
     * Restores persisted snapshots into idle [controllers] and returns the game ID that should be
     * selected on startup (or null to stay on the Hub game picker).
     */
    fun restore(
        persisted: PersistedActiveMatches,
        controllers: Map<String, GameController>,
        currentSelectedGameId: String?,
        autoSelectSingle: Boolean
    ): String? {
        persisted.snapshots.forEach { (gameId, snapshotJson) ->
            val controller = controllers[gameId] ?: return@forEach
            if (controller.stateVersion.value > 0L || controller.hasActiveMatch.value) {
                return@forEach
            }
            controller.applySyncSnapshotJson(snapshotJson)
        }

        if (currentSelectedGameId != null) return currentSelectedGameId

        val persistedSelected = persisted.selectedGameId
        if (persistedSelected != null && controllers[persistedSelected]?.hasActiveMatch?.value == true) {
            return persistedSelected
        }

        if (autoSelectSingle && controllers.size == 1) {
            return controllers.keys.first()
        }

        return null
    }
}

/**
 * Persists active game snapshots in DataStore so running matches survive process death and
 * swiping the app away from Recents.
 *
 * Writes run on a dedicated application-scoped IO [CoroutineScope] so an in-flight save is not
 * cancelled if the ViewModel is cleared right after the user taps a score and closes the app.
 */
class ActiveMatchStore(context: Context) {

    private val dataStore = context.applicationContext.activeMatchesDataStore

    suspend fun load(): PersistedActiveMatches {
        val prefs = dataStore.data.first()
        return ActiveMatchCodec.decode(prefs[Keys.STATE_JSON])
    }

    fun saveSnapshotAsync(gameId: String, snapshotJson: String?) {
        writeScope.launch {
            runCatching {
                dataStore.edit { prefs ->
                    val current = ActiveMatchCodec.decode(prefs[Keys.STATE_JSON])
                    val next = ActiveMatchPersistence.withUpdatedSnapshot(current, gameId, snapshotJson)
                    prefs[Keys.STATE_JSON] = ActiveMatchCodec.encode(next)
                }
            }
        }
    }

    fun saveSelectedGameIdAsync(gameId: String?) {
        writeScope.launch {
            runCatching {
                dataStore.edit { prefs ->
                    val current = ActiveMatchCodec.decode(prefs[Keys.STATE_JSON])
                    if (current.selectedGameId == gameId) return@edit
                    val next = ActiveMatchPersistence.withSelectedGameId(current, gameId)
                    prefs[Keys.STATE_JSON] = ActiveMatchCodec.encode(next)
                }
            }
        }
    }

    private object Keys {
        val STATE_JSON = stringPreferencesKey("active_matches_json")
    }

    companion object {
        private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
