package com.scoredeck.hub

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hubShelfDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scoredeck_hub_shelf"
)

class HubShelfStore(context: Context) {

    private val dataStore = context.applicationContext.hubShelfDataStore

    val ids: Flow<List<String>> = dataStore.data.map { prefs ->
        HubShelf.decode(prefs[Keys.IDS])
    }

    val lastPlayedId: Flow<String?> = dataStore.data.map { prefs ->
        prefs[Keys.LAST_PLAYED]
    }

    suspend fun add(id: String, catalogIds: Set<String>) {
        dataStore.edit { prefs ->
            val next = HubShelf.add(HubShelf.decode(prefs[Keys.IDS]), id, catalogIds)
            prefs[Keys.IDS] = HubShelf.encode(next)
        }
    }

    suspend fun remove(id: String) {
        dataStore.edit { prefs ->
            val next = HubShelf.remove(HubShelf.decode(prefs[Keys.IDS]), id)
            prefs[Keys.IDS] = HubShelf.encode(next)
        }
    }

    suspend fun reorder(orderedIds: List<String>) {
        dataStore.edit { prefs ->
            val current = HubShelf.decode(prefs[Keys.IDS])
            val next = HubShelf.reorder(current, orderedIds)
            prefs[Keys.IDS] = HubShelf.encode(next)
        }
    }

    suspend fun setLastPlayed(id: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_PLAYED] = id
        }
    }

    private object Keys {
        val IDS = stringPreferencesKey("pinned_game_ids")
        val LAST_PLAYED = stringPreferencesKey("last_played_game_id")
    }
}
