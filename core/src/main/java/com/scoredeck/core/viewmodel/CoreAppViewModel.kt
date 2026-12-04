package com.scoredeck.core.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scoredeck.core.data.CoreRepository
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.CoreSettings
import com.scoredeck.core.model.ExternalDisplayInfo
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CoreUiState(
    val selectedTab: AppTab = AppTab.GAME,
    val settings: CoreSettings = CoreSettings(),
    val groups: List<PlayerGroup> = emptyList(),
    val isLoaded: Boolean = false,
    val externalDisplays: List<ExternalDisplayInfo> = emptyList(),
    val activeCastDisplayId: Int? = null,
    val isBigScreenPreviewOpen: Boolean = false
) {
    val isCasting: Boolean
        get() = activeCastDisplayId != null || isBigScreenPreviewOpen
}

class CoreAppViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CoreRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(CoreUiState())
    val uiState: StateFlow<CoreUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.coreDataFlow.collect { data ->
                _uiState.update { current ->
                    current.copy(
                        settings = data.settings,
                        groups = data.groups,
                        isLoaded = true
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    // --- Groups CRUD ---

    fun upsertGroup(group: PlayerGroup) {
        val currentGroups = _uiState.value.groups
        val updated = if (currentGroups.any { it.id == group.id }) {
            currentGroups.map { if (it.id == group.id) group else it }
        } else {
            listOf(group) + currentGroups
        }
        _uiState.update { it.copy(groups = updated) }
        viewModelScope.launch { repository.saveGroups(updated) }
    }

    fun deleteGroup(groupId: String) {
        val updated = _uiState.value.groups.filterNot { it.id == groupId }
        _uiState.update { it.copy(groups = updated) }
        viewModelScope.launch { repository.saveGroups(updated) }
    }

    // --- Settings ---

    fun setThemeMode(mode: ThemeMode) {
        updateSettings { it.copy(themeMode = mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        updateSettings { it.copy(dynamicColor = enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        updateSettings { it.copy(language = language) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        updateSettings { it.copy(keepScreenOn = enabled) }
    }

    private fun updateSettings(transform: (CoreSettings) -> CoreSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { repository.saveSettings(updated) }
    }

    // --- Cast State ---

    fun updateExternalDisplays(displays: List<ExternalDisplayInfo>) {
        _uiState.update { state ->
            val validActive = state.activeCastDisplayId?.takeIf { id ->
                displays.any { it.displayId == id }
            }
            state.copy(
                externalDisplays = displays,
                activeCastDisplayId = validActive
            )
        }
    }

    fun setActiveCastDisplay(displayId: Int?) {
        _uiState.update { it.copy(activeCastDisplayId = displayId) }
    }

    fun setBigScreenPreview(open: Boolean) {
        _uiState.update { it.copy(isBigScreenPreviewOpen = open) }
    }
}
