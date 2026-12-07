package com.scoredeck.core.ui.components

import com.scoredeck.core.model.CoreSettings
import com.scoredeck.core.model.DEFAULT_NAV_BAR_AUTO_HIDE_SECONDS
import com.scoredeck.core.model.NAV_BAR_AUTO_HIDE_OPTIONS_SECONDS
import com.scoredeck.core.model.NavBarPosition
import com.scoredeck.core.model.sanitizeNavBarAutoHideSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavBarMotionTest {

    @Test
    fun defaults_centerPositionAndTenSecondAutoHide() {
        val defaults = CoreSettings()
        assertEquals(NavBarPosition.CENTER, defaults.navBarPosition)
        assertEquals(10, defaults.navBarAutoHideSeconds)
        assertEquals(10, DEFAULT_NAV_BAR_AUTO_HIDE_SECONDS)
        assertTrue(DEFAULT_NAV_BAR_AUTO_HIDE_SECONDS in NAV_BAR_AUTO_HIDE_OPTIONS_SECONDS)
    }

    @Test
    fun sanitizeAutoHideSeconds_clampsToBounds() {
        assertEquals(3, sanitizeNavBarAutoHideSeconds(0))
        assertEquals(3, sanitizeNavBarAutoHideSeconds(-5))
        assertEquals(10, sanitizeNavBarAutoHideSeconds(10))
        assertEquals(60, sanitizeNavBarAutoHideSeconds(120))
    }

    @Test
    fun anchorHorizontalBias_matchesAllThreePositions() {
        assertEquals(-1f, NavBarMotion.anchorHorizontalBias(NavBarPosition.LEFT), 0.0001f)
        assertEquals(0f, NavBarMotion.anchorHorizontalBias(NavBarPosition.CENTER), 0.0001f)
        assertEquals(1f, NavBarMotion.anchorHorizontalBias(NavBarPosition.RIGHT), 0.0001f)
    }

    @Test
    fun leftPosition_cascadesLeftToRightAndGlidesRightward() {
        val midProgress = 0.55f
        val leftPos = NavBarMotion.itemNormalizedPosition(0, 3)
        val centerPos = NavBarMotion.itemNormalizedPosition(1, 3)
        val rightPos = NavBarMotion.itemNormalizedPosition(2, 3)

        val leftReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.LEFT, leftPos)
        )
        val centerReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.LEFT, centerPos)
        )
        val rightReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.LEFT, rightPos)
        )

        assertTrue(leftReveal > centerReveal)
        assertTrue(centerReveal > rightReveal)
        assertTrue(NavBarMotion.itemTranslationFactor(NavBarPosition.LEFT, centerPos, centerReveal) < 0f)
        assertTrue(NavBarMotion.gripTranslationFactor(NavBarPosition.LEFT, 0.5f) > 0f)
    }

    @Test
    fun centerPosition_bloomsSymmetricallyOutwardFromMiddle() {
        val midProgress = 0.55f
        val leftPos = NavBarMotion.itemNormalizedPosition(0, 3)
        val centerPos = NavBarMotion.itemNormalizedPosition(1, 3)
        val rightPos = NavBarMotion.itemNormalizedPosition(2, 3)

        val leftReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.CENTER, leftPos)
        )
        val centerReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.CENTER, centerPos)
        )
        val rightReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.CENTER, rightPos)
        )

        assertEquals(leftReveal, rightReveal, 0.0001f)
        assertTrue(centerReveal > leftReveal)

        // Left item starts pulled toward center (+X), right item pulled toward center (-X), center stays at 0.
        val leftSlide = NavBarMotion.itemTranslationFactor(NavBarPosition.CENTER, leftPos, leftReveal)
        val centerSlide = NavBarMotion.itemTranslationFactor(NavBarPosition.CENTER, centerPos, centerReveal)
        val rightSlide = NavBarMotion.itemTranslationFactor(NavBarPosition.CENTER, rightPos, rightReveal)
        assertTrue(leftSlide > 0f)
        assertEquals(0f, centerSlide, 0.0001f)
        assertTrue(rightSlide < 0f)
        assertEquals(-leftSlide, rightSlide, 0.0001f)
        assertEquals(0f, NavBarMotion.gripTranslationFactor(NavBarPosition.CENTER, 0.5f), 0.0001f)
    }

    @Test
    fun rightPosition_cascadesRightToLeftAndGlidesLeftward() {
        val midProgress = 0.55f
        val leftPos = NavBarMotion.itemNormalizedPosition(0, 4)
        val innerRightPos = NavBarMotion.itemNormalizedPosition(2, 4)
        val rightPos = NavBarMotion.itemNormalizedPosition(3, 4)

        val leftReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.RIGHT, leftPos)
        )
        val innerRightReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.RIGHT, innerRightPos)
        )
        val rightReveal = NavBarMotion.itemRevealProgress(
            midProgress,
            NavBarMotion.itemDistanceFromOrigin(NavBarPosition.RIGHT, rightPos)
        )

        assertTrue(rightReveal > innerRightReveal)
        assertTrue(innerRightReveal > leftReveal)
        assertTrue(NavBarMotion.itemTranslationFactor(NavBarPosition.RIGHT, leftPos, leftReveal) > 0f)
        assertTrue(NavBarMotion.gripTranslationFactor(NavBarPosition.RIGHT, 0.5f) < 0f)
    }

    @Test
    fun endpoints_fullyHiddenWhenCollapsedAndFullySettledWhenExpanded() {
        NavBarPosition.entries.forEach { position ->
            for (count in listOf(3, 4)) {
                for (index in 0 until count) {
                    val normPos = NavBarMotion.itemNormalizedPosition(index, count)
                    val dist = NavBarMotion.itemDistanceFromOrigin(position, normPos)

                    val collapsed = NavBarMotion.itemRevealProgress(0f, dist)
                    assertEquals(0f, collapsed, 0.0001f)

                    val expanded = NavBarMotion.itemRevealProgress(1f, dist)
                    assertEquals(1f, expanded, 0.0001f)
                    assertEquals(0f, NavBarMotion.itemTranslationFactor(position, normPos, expanded), 0.0001f)
                    assertEquals(1f, NavBarMotion.itemScale(expanded), 0.0001f)
                }
            }
        }
        assertEquals(1f, NavBarMotion.gripAlpha(0f), 0.0001f)
        assertEquals(0f, NavBarMotion.gripAlpha(1f), 0.0001f)
    }
}
