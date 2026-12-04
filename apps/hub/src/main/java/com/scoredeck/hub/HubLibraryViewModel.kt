package com.scoredeck.hub

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HubLibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val store = HubShelfStore(application)
    private val catalogIds: Set<String> = GameRegistry.allPlugins
        .map { it.descriptor.id }
        .toSet()

    private val _pinnedIds = MutableStateFlow<List<String>?>(null)
    val pinnedIds: StateFlow<List<String>?> = _pinnedIds.asStateFlow()

    private val _lastPlayedId = MutableStateFlow<String?>(null)
    val lastPlayedId: StateFlow<String?> = _lastPlayedId.asStateFlow()

    /** Bumped once the player opens a game this session, so a late disk read cannot overwrite it. */
    private var rememberGeneration = 0

    init {
        viewModelScope.launch {
            store.ids.collect { saved ->
                _pinnedIds.value = HubShelf.reconcile(saved, catalogIds)
            }
        }
        viewModelScope.launch {
            store.lastPlayedId.collect { saved ->
                if (rememberGeneration == 0) {
                    _lastPlayedId.value = HubShelf.acceptLastPlayed(saved, catalogIds)
                }
            }
        }
    }

    fun add(id: String) {
        viewModelScope.launch {
            store.add(id, catalogIds)
        }
    }

    fun remove(id: String) {
        viewModelScope.launch {
            store.remove(id)
        }
    }

    fun rememberPlayed(id: String) {
        val accepted = HubShelf.acceptLastPlayed(id, catalogIds) ?: return
        if (_lastPlayedId.value == accepted) return
        rememberGeneration++
        _lastPlayedId.value = accepted
        viewModelScope.launch {
            store.setLastPlayed(accepted)
        }
    }
}
