package com.scoredeck.core.viewmodel

import com.scoredeck.core.model.AppTab

data class TabBackStackState(
    val selectedTab: AppTab = AppTab.GAME,
    val history: List<AppTab> = emptyList()
) {
    val canNavigateBack: Boolean
        get() = history.isNotEmpty() || selectedTab != AppTab.GAME
}

/**
 * Pure tab navigation history for the ScoreDeck shell.
 *
 * [AppTab.GAME] is the root/home tab: moving to another tab records where the user came from
 * without duplicating tabs in the stack, and returning to [AppTab.GAME] clears tab history so
 * subsequent back presses navigate inside the Game tab (or exit at root).
 */
object TabBackStack {

    fun select(state: TabBackStackState, tab: AppTab): TabBackStackState {
        if (tab == state.selectedTab) return state
        return if (tab == AppTab.GAME) {
            TabBackStackState(selectedTab = AppTab.GAME, history = emptyList())
        } else {
            TabBackStackState(
                selectedTab = tab,
                history = state.history.filterNot { it == tab } + state.selectedTab
            )
        }
    }

    fun pop(state: TabBackStackState): TabBackStackState? {
        if (state.history.isNotEmpty()) {
            return TabBackStackState(
                selectedTab = state.history.last(),
                history = state.history.dropLast(1)
            )
        }
        if (state.selectedTab != AppTab.GAME) {
            return TabBackStackState(selectedTab = AppTab.GAME, history = emptyList())
        }
        return null
    }
}
