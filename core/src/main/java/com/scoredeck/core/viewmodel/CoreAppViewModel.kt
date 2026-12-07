package com.scoredeck.core.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scoredeck.core.data.CoreRepository
import com.scoredeck.core.data.DeletedGroupList
import com.scoredeck.core.data.GroupLists
import com.scoredeck.core.data.GroupOrder
import com.scoredeck.core.model.AppLanguage
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.CoreSettings
import com.scoredeck.core.model.NavBarPosition
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.PlayerOrder
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.model.sanitizeNavBarAutoHideSeconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CoreUiState(
    val selectedTab: AppTab = AppTab.GAME,
    val tabBackStack: List<AppTab> = emptyList(),
    val settings: CoreSettings = CoreSettings(),
    val groups: List<PlayerGroup> = emptyList(),
    val deletedGroups: List<PlayerGroup> = emptyList(),
    val isLoaded: Boolean = false
) {
    val canNavigateBackTab: Boolean
        get() = tabBackStack.isNotEmpty() || selectedTab != AppTab.GAME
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
                        deletedGroups = data.deletedGroups,
                        isLoaded = true
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { current ->
            val next = TabBackStack.select(
                TabBackStackState(current.selectedTab, current.tabBackStack),
                tab
            )
            current.copy(selectedTab = next.selectedTab, tabBackStack = next.history)
        }
    }

    fun navigateBackTab(): Boolean {
        val current = _uiState.value
        val next = TabBackStack.pop(
            TabBackStackState(current.selectedTab, current.tabBackStack)
        ) ?: return false
        _uiState.update { it.copy(selectedTab = next.selectedTab, tabBackStack = next.history) }
        return true
    }

    // --- Groups CRUD ---

    fun upsertGroup(group: PlayerGroup) {
        publish(
            DeletedGroupList.upsert(
                groups = _uiState.value.groups,
                deletedGroups = _uiState.value.deletedGroups,
                group = group
            )
        )
    }

    fun reorderGroupPlayers(groupId: String, orderedPlayerIds: List<String>) {
        val currentGroup = _uiState.value.groups.firstOrNull { it.id == groupId } ?: return
        val updated = PlayerOrder.applyToGroup(currentGroup, orderedPlayerIds)
        if (updated != currentGroup) {
            upsertGroup(updated)
        }
    }

    fun reorderGroups(orderedIds: List<String>) {
        val current = _uiState.value
        val nextGroups = GroupOrder.reorder(current.groups, orderedIds)
        if (nextGroups == current.groups) return
        publish(GroupLists(nextGroups, current.deletedGroups))
    }

    fun deleteGroup(groupId: String) {
        publish(
            DeletedGroupList.delete(
                groups = _uiState.value.groups,
                deletedGroups = _uiState.value.deletedGroups,
                groupId = groupId
            )
        )
    }

    fun restoreGroup(groupId: String) {
        publish(
            DeletedGroupList.restore(
                groups = _uiState.value.groups,
                deletedGroups = _uiState.value.deletedGroups,
                groupId = groupId
            )
        )
    }

    fun forgetDeletedGroup(groupId: String) {
        publish(
            DeletedGroupList.forget(
                groups = _uiState.value.groups,
                deletedGroups = _uiState.value.deletedGroups,
                groupId = groupId
            )
        )
    }

    private fun publish(next: GroupLists) {
        val current = _uiState.value
        if (current.groups == next.groups && current.deletedGroups == next.deletedGroups) return
        _uiState.update { it.copy(groups = next.groups, deletedGroups = next.deletedGroups) }
        viewModelScope.launch { repository.saveGroupLists(next.groups, next.deletedGroups) }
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

    fun setCollapseNavBarWhenIdle(enabled: Boolean) {
        updateSettings { it.copy(collapseNavBarWhenIdle = enabled) }
    }

    fun setNavBarPosition(position: NavBarPosition) {
        updateSettings { it.copy(navBarPosition = position) }
    }

    fun setNavBarAutoHideSeconds(seconds: Int) {
        updateSettings { it.copy(navBarAutoHideSeconds = sanitizeNavBarAutoHideSeconds(seconds)) }
    }

    fun setSwipeTabsBetweenScreens(enabled: Boolean) {
        updateSettings { it.copy(swipeTabsBetweenScreens = enabled) }
    }

    fun setSwipeNavBubble(enabled: Boolean) {
        updateSettings { it.copy(swipeNavBubble = enabled) }
    }

    private fun updateSettings(transform: (CoreSettings) -> CoreSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { repository.saveSettings(updated) }
    }
}
