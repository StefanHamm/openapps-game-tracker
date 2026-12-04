package com.scoredeck.stats.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.scoredeck.stats.analytics.StatsAnalyticsEngine
import com.scoredeck.stats.viewmodel.StatsUiState

/**
 * Shared overlay host for `:stats` bottom sheets (Match Detail & Player Profile).
 * Drop into `StatsOverlay()` in any `BaseScoreDeckActivity` subclass so match summaries
 * and live charts can open from any tab (including mid-game from the Game tab).
 */
@Composable
fun StatsOverlaySheets(
    uiState: StatsUiState,
    onInspectMatch: (com.scoredeck.core.stats.CompletedMatchRecord?) -> Unit,
    onInspectPlayer: (String?) -> Unit,
    onDeleteMatch: (String) -> Unit
) {
    val inspectedPlayerKey = uiState.inspectingPlayerKey
    if (inspectedPlayerKey != null && uiState.inspectingMatch == null) {
        val playerSummary = remember(
            uiState.matches,
            uiState.selectedGameIdFilter,
            uiState.selectedGroupKeyFilter,
            inspectedPlayerKey
        ) {
            val filtered = StatsAnalyticsEngine.filterMatches(
                matches = uiState.matches,
                gameId = uiState.selectedGameIdFilter,
                groupKey = uiState.selectedGroupKeyFilter
            )
            StatsAnalyticsEngine.computePlayerSummaries(filtered)
                .firstOrNull { it.playerKey == inspectedPlayerKey }
        }
        if (playerSummary != null) {
            PlayerProfileSheet(
                summary = playerSummary,
                onOpenMatch = { match ->
                    onInspectMatch(match)
                },
                onDismiss = { onInspectPlayer(null) }
            )
        }
    }

    val inspectedMatch = uiState.inspectingMatch
    if (inspectedMatch != null) {
        MatchDetailSheet(
            match = inspectedMatch,
            onDeleteMatch = if (inspectedMatch.isLive) null else onDeleteMatch,
            onDismiss = { onInspectMatch(null) }
        )
    }
}
