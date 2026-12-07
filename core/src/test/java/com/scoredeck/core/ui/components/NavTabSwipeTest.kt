package com.scoredeck.core.ui.components

import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.CoreSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavTabSwipeTest {

    @Test
    fun defaults_enableScreenAndBubbleSwipe() {
        val defaults = CoreSettings()
        assertTrue(defaults.swipeTabsBetweenScreens)
        assertTrue(defaults.swipeNavBubble)
    }

    @Test
    fun orderedTabs_matchesNavBarWithAndWithoutStats() {
        assertEquals(
            listOf(AppTab.GROUPS, AppTab.GAME, AppTab.STATS, AppTab.SETTINGS),
            NavTabSwipe.orderedTabs(showStatsTab = true)
        )
        assertEquals(
            listOf(AppTab.GROUPS, AppTab.GAME, AppTab.SETTINGS),
            NavTabSwipe.orderedTabs(showStatsTab = false)
        )
        assertEquals(2, NavTabSwipe.pageIndexFor(AppTab.SETTINGS, showStatsTab = false))
        assertEquals(3, NavTabSwipe.pageIndexFor(AppTab.SETTINGS, showStatsTab = true))
        assertEquals(0, NavTabSwipe.pageIndexFor(AppTab.STATS, showStatsTab = false))
    }

    @Test
    fun canSwipeScreen_blocksDuringActiveGameOnGameTabOrWhenLockedOrDisabled() {
        assertTrue(
            NavTabSwipe.canSwipeScreen(
                swipeTabsEnabled = true,
                selectedTab = AppTab.GAME,
                hasActiveGame = false,
                isSwipeLocked = false
            )
        )
        assertFalse(
            NavTabSwipe.canSwipeScreen(
                swipeTabsEnabled = true,
                selectedTab = AppTab.GAME,
                hasActiveGame = true,
                isSwipeLocked = false
            )
        )
        // A running game in the background still allows swiping among menu tabs.
        assertTrue(
            NavTabSwipe.canSwipeScreen(
                swipeTabsEnabled = true,
                selectedTab = AppTab.STATS,
                hasActiveGame = true,
                isSwipeLocked = false
            )
        )
        assertTrue(
            NavTabSwipe.canSwipeScreen(
                swipeTabsEnabled = true,
                selectedTab = AppTab.GROUPS,
                hasActiveGame = true,
                isSwipeLocked = false
            )
        )
        assertFalse(
            NavTabSwipe.canSwipeScreen(
                swipeTabsEnabled = false,
                selectedTab = AppTab.GROUPS,
                hasActiveGame = false,
                isSwipeLocked = false
            )
        )
        assertFalse(
            NavTabSwipe.canSwipeScreen(
                swipeTabsEnabled = true,
                selectedTab = AppTab.GROUPS,
                hasActiveGame = false,
                isSwipeLocked = true
            )
        )
    }

    @Test
    fun adjacentTabForBubbleDrag_stepsRightwardAndLeftwardRespectingEdgesAndRtl() {
        val tabs = NavTabSwipe.orderedTabs(showStatsTab = true)

        assertEquals(AppTab.STATS, NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.GAME, dragPx = 40f))
        assertEquals(AppTab.GROUPS, NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.GAME, dragPx = -40f))
        assertNull(NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.GROUPS, dragPx = -40f))
        assertNull(NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.SETTINGS, dragPx = 40f))
        assertNull(NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.GAME, dragPx = 0f))

        // In RTL visual order is mirrored: dragging right moves toward lower index, left toward higher.
        assertEquals(
            AppTab.GROUPS,
            NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.GAME, dragPx = 40f, isRtl = true)
        )
        assertEquals(
            AppTab.STATS,
            NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.GAME, dragPx = -40f, isRtl = true)
        )
        assertNull(NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.GROUPS, dragPx = 40f, isRtl = true))
        assertNull(NavTabSwipe.adjacentTabForBubbleDrag(tabs, AppTab.SETTINGS, dragPx = -40f, isRtl = true))
    }

    @Test
    fun resolveBubbleSwipeTarget_honorsDistanceAndFlickVelocityThresholds() {
        val tabs = NavTabSwipe.orderedTabs(showStatsTab = true)

        // Past trigger distance -> switches even at zero release velocity.
        assertEquals(
            AppTab.STATS,
            NavTabSwipe.resolveBubbleSwipeTarget(
                tabs = tabs,
                currentTab = AppTab.GAME,
                totalDragPx = 80f,
                velocityPxPerSec = 0f,
                triggerDistancePx = 78f,
                minFlickDistancePx = 36f,
                flickVelocityPxPerSec = 1000f
            )
        )

        // Short fast flick in same direction -> switches.
        assertEquals(
            AppTab.GROUPS,
            NavTabSwipe.resolveBubbleSwipeTarget(
                tabs = tabs,
                currentTab = AppTab.GAME,
                totalDragPx = -40f,
                velocityPxPerSec = -1200f,
                triggerDistancePx = 78f,
                minFlickDistancePx = 36f,
                flickVelocityPxPerSec = 1000f
            )
        )

        // Fast flick in opposite direction (user reversed back) -> cancelled.
        assertNull(
            NavTabSwipe.resolveBubbleSwipeTarget(
                tabs = tabs,
                currentTab = AppTab.GAME,
                totalDragPx = 45f,
                velocityPxPerSec = -1500f,
                triggerDistancePx = 78f,
                minFlickDistancePx = 36f,
                flickVelocityPxPerSec = 1000f
            )
        )

        // Short slow drag -> does not switch.
        assertNull(
            NavTabSwipe.resolveBubbleSwipeTarget(
                tabs = tabs,
                currentTab = AppTab.GAME,
                totalDragPx = 30f,
                velocityPxPerSec = 200f,
                triggerDistancePx = 78f,
                minFlickDistancePx = 36f,
                flickVelocityPxPerSec = 1000f
            )
        )
    }

    @Test
    fun bubbleRubberBandOffset_resistsMoreAtEdgesAndStaysWithinBounds() {
        val activeSmall = NavTabSwipe.bubbleRubberBandOffsetPx(
            rawDragPx = 30f,
            hasTargetInDirection = true,
            maxActiveOffsetPx = 60f,
            maxEdgeOffsetPx = 18f
        )
        val activeLarge = NavTabSwipe.bubbleRubberBandOffsetPx(
            rawDragPx = 300f,
            hasTargetInDirection = true,
            maxActiveOffsetPx = 60f,
            maxEdgeOffsetPx = 18f
        )
        val edgeLarge = NavTabSwipe.bubbleRubberBandOffsetPx(
            rawDragPx = -300f,
            hasTargetInDirection = false,
            maxActiveOffsetPx = 60f,
            maxEdgeOffsetPx = 18f
        )

        assertTrue(activeSmall > 0f && activeSmall < activeLarge)
        assertTrue(activeLarge < 60f)
        assertTrue(edgeLarge < 0f && edgeLarge > -18f)
        assertEquals(
            0f,
            NavTabSwipe.bubbleRubberBandOffsetPx(0f, true, 60f, 18f),
            0.0001f
        )
    }

    @Test
    fun tabSwipeLockController_tracksMultipleTokensIndependently() {
        val controller = TabSwipeLockController()
        val tokenA = Any()
        val tokenB = Any()

        assertFalse(controller.isLocked)
        controller.lock(tokenA)
        controller.lock(tokenA)
        assertTrue(controller.isLocked)

        controller.lock(tokenB)
        controller.unlock(tokenA)
        assertTrue(controller.isLocked)

        controller.unlock(tokenB)
        assertFalse(controller.isLocked)
    }
}
