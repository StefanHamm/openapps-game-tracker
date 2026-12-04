package com.scoredeck.stats.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.stats.analytics.PlayerSortOption
import com.scoredeck.stats.analytics.StatsAnalyticsEngine
import com.scoredeck.stats.data.StatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StatsSubTab {
    OVERVIEW,
    PLAYERS,
    HISTORY
}

data class StatsUiState(
    val matches: List<CompletedMatchRecord> = emptyList(),
    val isLoaded: Boolean = false,
    val selectedSubTab: StatsSubTab = StatsSubTab.OVERVIEW,
    val selectedGameIdFilter: String? = null,
    val selectedGroupKeyFilter: String? = null,
    val selectedPlayerKeyFilter: String? = null,
    val playerSortOption: PlayerSortOption = PlayerSortOption.MOST_WINS,
    val playerSearchQuery: String = "",
    /** Non-null when a match detail sheet (completed or live) is open over any tab. */
    val inspectingMatch: CompletedMatchRecord? = null,
    /** Non-null when a player profile sheet is open. */
    val inspectingPlayerKey: String? = null
)

class StatsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StatsRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.matchesFlow.collect { stored ->
                _uiState.update { current ->
                    val validGameFilter = current.selectedGameIdFilter?.takeIf { gid ->
                        stored.any { it.gameId == gid }
                    }
                    val validGroupFilter = current.selectedGroupKeyFilter?.takeIf { gkey ->
                        stored.any { StatsAnalyticsEngine.normalizeGroupKey(it.groupName) == gkey }
                    }
                    val validPlayerFilter = validatePlayerFilter(
                        matches = stored,
                        gameId = validGameFilter,
                        groupKey = validGroupFilter,
                        playerKey = current.selectedPlayerKeyFilter
                    )
                    current.copy(
                        matches = stored,
                        isLoaded = true,
                        selectedGameIdFilter = validGameFilter,
                        selectedGroupKeyFilter = validGroupFilter,
                        selectedPlayerKeyFilter = validPlayerFilter
                    )
                }
            }
        }
    }

    fun selectSubTab(subTab: StatsSubTab) {
        _uiState.update { it.copy(selectedSubTab = subTab) }
    }

    fun setGameFilter(gameId: String?) {
        _uiState.update { current ->
            current.copy(
                selectedGameIdFilter = gameId,
                selectedPlayerKeyFilter = validatePlayerFilter(
                    matches = current.matches,
                    gameId = gameId,
                    groupKey = current.selectedGroupKeyFilter,
                    playerKey = current.selectedPlayerKeyFilter
                )
            )
        }
    }

    fun setGroupFilter(groupKey: String?) {
        _uiState.update { current ->
            current.copy(
                selectedGroupKeyFilter = groupKey,
                selectedPlayerKeyFilter = validatePlayerFilter(
                    matches = current.matches,
                    gameId = current.selectedGameIdFilter,
                    groupKey = groupKey,
                    playerKey = current.selectedPlayerKeyFilter
                )
            )
        }
    }

    fun setPlayerFilter(playerKey: String?) {
        _uiState.update { it.copy(selectedPlayerKeyFilter = playerKey) }
    }

    fun setPlayerSort(option: PlayerSortOption) {
        _uiState.update { it.copy(playerSortOption = option) }
    }

    fun setPlayerSearchQuery(query: String) {
        _uiState.update { it.copy(playerSearchQuery = query) }
    }

    fun inspectMatch(match: CompletedMatchRecord?) {
        _uiState.update { it.copy(inspectingMatch = match) }
    }

    fun inspectPlayer(playerKey: String?) {
        _uiState.update { it.copy(inspectingPlayerKey = playerKey) }
    }

    fun recordCompletedMatch(record: CompletedMatchRecord, openSummaryAfterSave: Boolean = true) {
        val archived = record.copy(isLive = false)
        val current = _uiState.value.matches
        // Prevent duplicate insertion if the exact same match id is recorded twice
        if (current.any { it.id == archived.id }) {
            if (openSummaryAfterSave) {
                _uiState.update { it.copy(inspectingMatch = archived) }
            }
            return
        }
        val updated = listOf(archived) + current
        _uiState.update { state ->
            state.copy(
                matches = updated,
                inspectingMatch = if (openSummaryAfterSave) archived else state.inspectingMatch
            )
        }
        viewModelScope.launch { repository.saveMatches(updated) }
    }

    fun deleteMatch(matchId: String) {
        val updated = _uiState.value.matches.filterNot { it.id == matchId }
        _uiState.update { state ->
            val validGameFilter = state.selectedGameIdFilter?.takeIf { gid ->
                updated.any { it.gameId == gid }
            }
            val validGroupFilter = state.selectedGroupKeyFilter?.takeIf { gkey ->
                updated.any { StatsAnalyticsEngine.normalizeGroupKey(it.groupName) == gkey }
            }
            val validPlayerFilter = validatePlayerFilter(
                matches = updated,
                gameId = validGameFilter,
                groupKey = validGroupFilter,
                playerKey = state.selectedPlayerKeyFilter
            )
            state.copy(
                matches = updated,
                selectedGameIdFilter = validGameFilter,
                selectedGroupKeyFilter = validGroupFilter,
                selectedPlayerKeyFilter = validPlayerFilter,
                inspectingMatch = state.inspectingMatch?.takeUnless { it.id == matchId }
            )
        }
        viewModelScope.launch { repository.saveMatches(updated) }
    }

    fun clearAllHistory() {
        _uiState.update {
            it.copy(
                matches = emptyList(),
                selectedGameIdFilter = null,
                selectedGroupKeyFilter = null,
                selectedPlayerKeyFilter = null,
                inspectingMatch = null,
                inspectingPlayerKey = null
            )
        }
        viewModelScope.launch { repository.saveMatches(emptyList()) }
    }

    private fun validatePlayerFilter(
        matches: List<CompletedMatchRecord>,
        gameId: String?,
        groupKey: String?,
        playerKey: String?
    ): String? {
        if (playerKey == null) return null
        val scoped = StatsAnalyticsEngine.filterMatches(
            matches = matches,
            gameId = gameId,
            groupKey = groupKey
        )
        return playerKey.takeIf { key ->
            scoped.any { m -> m.players.any { StatsAnalyticsEngine.normalizePlayerKey(it.name) == key } }
        }
    }
}
