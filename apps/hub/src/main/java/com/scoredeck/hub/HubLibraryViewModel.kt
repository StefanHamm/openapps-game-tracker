package com.scoredeck.hub

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    /** In-flight shelf edits. Disk snapshots must not replace the list the player already sees. */
    private var pendingWrites = 0

    init {
        viewModelScope.launch {
            store.ids.collect { saved ->
                if (pendingWrites > 0) return@collect
                val reconciled = HubShelf.reconcile(saved, catalogIds)
                if (_pinnedIds.value != reconciled) {
                    _pinnedIds.value = reconciled
                }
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
        val current = _pinnedIds.value ?: return
        val next = HubShelf.add(current, id, catalogIds)
        if (next == current) return
        // Show the card on this frame. The preferences write finishes afterwards.
        publish(next) { store.add(id, catalogIds) }
    }

    fun remove(id: String) {
        val current = _pinnedIds.value ?: return
        val next = HubShelf.remove(current, id)
        if (next == current) return
        publish(next) { store.remove(id) }
    }

    fun reorder(orderedIds: List<String>) {
        val current = _pinnedIds.value ?: return
        val next = HubShelf.reorder(current, orderedIds)
        if (next == current) return
        publish(next) { store.reorder(next) }
    }

    private fun publish(next: List<String>, persist: suspend () -> Unit) {
        _pinnedIds.value = next
        pendingWrites++
        viewModelScope.launch(Dispatchers.IO) {
            try {
                persist()
            } finally {
                withContext(Dispatchers.Main) { pendingWrites-- }
            }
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
