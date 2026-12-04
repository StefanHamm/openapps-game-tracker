package com.scoredeck.core.viewmodel

import com.scoredeck.core.model.AppTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabBackStackTest {

    @Test
    fun initialState_isGameTabWithNoBackHistory() {
        val state = TabBackStackState()
        assertEquals(AppTab.GAME, state.selectedTab)
        assertTrue(state.history.isEmpty())
        assertFalse(state.canNavigateBack)
        assertNull(TabBackStack.pop(state))
    }

    @Test
    fun selectNonHomeTab_pushesPreviousTabAndPopsBackToGame() {
        val start = TabBackStackState()
        val onGroups = TabBackStack.select(start, AppTab.GROUPS)
        assertEquals(AppTab.GROUPS, onGroups.selectedTab)
        assertEquals(listOf(AppTab.GAME), onGroups.history)
        assertTrue(onGroups.canNavigateBack)

        val onSettings = TabBackStack.select(onGroups, AppTab.SETTINGS)
        assertEquals(AppTab.SETTINGS, onSettings.selectedTab)
        assertEquals(listOf(AppTab.GAME, AppTab.GROUPS), onSettings.history)

        val backToGroups = TabBackStack.pop(onSettings)!!
        assertEquals(AppTab.GROUPS, backToGroups.selectedTab)
        assertEquals(listOf(AppTab.GAME), backToGroups.history)

        val backToGame = TabBackStack.pop(backToGroups)!!
        assertEquals(AppTab.GAME, backToGame.selectedTab)
        assertTrue(backToGame.history.isEmpty())
        assertFalse(backToGame.canNavigateBack)
    }

    @Test
    fun selectHomeTab_clearsHistory() {
        var state = TabBackStackState()
        state = TabBackStack.select(state, AppTab.GROUPS)
        state = TabBackStack.select(state, AppTab.STATS)
        state = TabBackStack.select(state, AppTab.GAME)

        assertEquals(AppTab.GAME, state.selectedTab)
        assertTrue(state.history.isEmpty())
        assertFalse(state.canNavigateBack)
    }

    @Test
    fun revisitTab_deduplicatesHistoryToAvoidLoops() {
        var state = TabBackStackState()
        state = TabBackStack.select(state, AppTab.GROUPS)
        state = TabBackStack.select(state, AppTab.STATS)
        state = TabBackStack.select(state, AppTab.GROUPS)

        assertEquals(AppTab.GROUPS, state.selectedTab)
        assertEquals(listOf(AppTab.GAME, AppTab.STATS), state.history)

        val backToStats = TabBackStack.pop(state)!!
        assertEquals(AppTab.STATS, backToStats.selectedTab)

        val backToGame = TabBackStack.pop(backToStats)!!
        assertEquals(AppTab.GAME, backToGame.selectedTab)
        assertNull(TabBackStack.pop(backToGame))
    }

    @Test
    fun selectSameTab_isNoOp() {
        val onGroups = TabBackStack.select(TabBackStackState(), AppTab.GROUPS)
        assertEquals(onGroups, TabBackStack.select(onGroups, AppTab.GROUPS))
    }

    @Test
    fun popNonHomeTabWithEmptyHistory_returnsToGameTab() {
        val orphan = TabBackStackState(selectedTab = AppTab.SETTINGS, history = emptyList())
        assertTrue(orphan.canNavigateBack)

        val back = TabBackStack.pop(orphan)!!
        assertEquals(AppTab.GAME, back.selectedTab)
        assertTrue(back.history.isEmpty())
        assertFalse(back.canNavigateBack)
    }
}
