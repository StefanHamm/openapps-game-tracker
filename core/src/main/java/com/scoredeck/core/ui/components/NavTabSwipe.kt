package com.scoredeck.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.scoredeck.core.model.AppTab
import kotlin.math.abs

/**
 * Coordinates temporary locks on horizontal tab swiping (e.g. while a screen is in drag-to-reorder
 * edit mode or inline search mode).
 */
class TabSwipeLockController {
    private val activeTokens = mutableStateListOf<Any>()

    val isLocked: Boolean
        get() = activeTokens.isNotEmpty()

    fun lock(token: Any) {
        if (token !in activeTokens) {
            activeTokens.add(token)
        }
    }

    fun unlock(token: Any) {
        activeTokens.remove(token)
    }
}

val LocalTabSwipeLock = staticCompositionLocalOf<TabSwipeLockController?> { null }

/**
 * Temporarily disables full-screen horizontal tab swiping while [locked] is true and this
 * composable is on the currently active tab.
 */
@Composable
fun LockTabSwipe(locked: Boolean) {
    val controller = LocalTabSwipeLock.current ?: return
    val token = remember { Any() }
    DisposableEffect(controller, locked) {
        if (locked) {
            controller.lock(token)
        }
        onDispose {
            controller.unlock(token)
        }
    }
}

/**
 * Pure navigation order, swipe-guard, and bubble-gesture math shared by `ScoreDeckShell` and
 * `FloatingPillNavBar`.
 */
internal object NavTabSwipe {

    fun orderedTabs(showStatsTab: Boolean): List<AppTab> = if (showStatsTab) {
        listOf(AppTab.GROUPS, AppTab.GAME, AppTab.STATS, AppTab.SETTINGS)
    } else {
        listOf(AppTab.GROUPS, AppTab.GAME, AppTab.SETTINGS)
    }

    fun pageIndexFor(tab: AppTab, showStatsTab: Boolean): Int {
        val tabs = orderedTabs(showStatsTab)
        return tabs.indexOf(tab).coerceAtLeast(0)
    }

    /**
     * Whether full-screen horizontal paging between top-level tabs is currently allowed.
     *
     * Disabled when the setting is off, when an active match is open on [AppTab.GAME] (protecting
     * live scoreboards and tabletop layouts from accidental swipes), or while the current tab
     * holds a temporary swipe lock (edit/search mode).
     */
    fun canSwipeScreen(
        swipeTabsEnabled: Boolean,
        selectedTab: AppTab,
        hasActiveGame: Boolean,
        isSwipeLocked: Boolean
    ): Boolean {
        if (!swipeTabsEnabled || isSwipeLocked) return false
        if (selectedTab == AppTab.GAME && hasActiveGame) return false
        return true
    }

    /**
     * Resolves the neighboring tab in the direction of a horizontal drag on the collapsed bubble.
     *
     * Dragging rightward (`dragPx > 0` in LTR) steps toward tabs on the right (`index + 1`);
     * dragging leftward (`dragPx < 0` in LTR) steps toward tabs on the left (`index - 1`).
     * In RTL the visual tab order is mirrored, so the step sign flips.
     */
    fun adjacentTabForBubbleDrag(
        tabs: List<AppTab>,
        currentTab: AppTab,
        dragPx: Float,
        isRtl: Boolean = false
    ): AppTab? {
        if (dragPx == 0f || tabs.size <= 1) return null
        val currentIndex = tabs.indexOf(currentTab)
        if (currentIndex < 0) return null
        val visualSign = if (dragPx > 0f) 1 else -1
        val step = if (isRtl) -visualSign else visualSign
        return tabs.getOrNull(currentIndex + step)
    }

    /**
     * Decides whether a released bubble drag/flick should switch to an adjacent tab.
     */
    fun resolveBubbleSwipeTarget(
        tabs: List<AppTab>,
        currentTab: AppTab,
        totalDragPx: Float,
        velocityPxPerSec: Float,
        triggerDistancePx: Float,
        minFlickDistancePx: Float,
        flickVelocityPxPerSec: Float,
        isRtl: Boolean = false
    ): AppTab? {
        val absDrag = abs(totalDragPx)
        val passedDistance = absDrag >= triggerDistancePx
        val sameDirection = (totalDragPx > 0f && velocityPxPerSec > 0f) ||
            (totalDragPx < 0f && velocityPxPerSec < 0f)
        val passedFlick = sameDirection &&
            absDrag >= minFlickDistancePx &&
            abs(velocityPxPerSec) >= flickVelocityPxPerSec
        if (!passedDistance && !passedFlick) return null
        return adjacentTabForBubbleDrag(
            tabs = tabs,
            currentTab = currentTab,
            dragPx = totalDragPx,
            isRtl = isRtl
        )
    }

    /**
     * Asymptotic rubber-band offset for the collapsed bubble while dragging horizontally.
     * Moves farther when a neighbor exists in that direction, and resists tightly at tab ends.
     */
    fun bubbleRubberBandOffsetPx(
        rawDragPx: Float,
        hasTargetInDirection: Boolean,
        maxActiveOffsetPx: Float,
        maxEdgeOffsetPx: Float
    ): Float {
        if (rawDragPx == 0f) return 0f
        val limit = if (hasTargetInDirection) maxActiveOffsetPx else maxEdgeOffsetPx
        if (limit <= 0f) return 0f
        val sign = if (rawDragPx > 0f) 1f else -1f
        val mag = abs(rawDragPx)
        return sign * limit * (mag / (mag + limit * 1.5f))
    }
}
