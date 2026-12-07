package com.scoredeck.core.ui.components

import com.scoredeck.core.model.NavBarPosition
import kotlin.math.abs

/**
 * Pure choreography math for [FloatingPillNavBar] across its left, middle, and right
 * collapsed anchor positions.
 */
internal object NavBarMotion {

    fun anchorHorizontalBias(position: NavBarPosition): Float = when (position) {
        NavBarPosition.LEFT -> -1f
        NavBarPosition.CENTER -> 0f
        NavBarPosition.RIGHT -> 1f
    }

    /** Maps an item index in `0 until count` onto `[-1f, +1f]`. */
    fun itemNormalizedPosition(index: Int, count: Int): Float {
        if (count <= 1) return 0f
        return (-1f + 2f * index.toFloat() / (count - 1).toFloat()).coerceIn(-1f, 1f)
    }

    /** Normalized distance in `[0f, 1f]` from the collapse anchor (`0f` = nearest, `1f` = farthest). */
    fun itemDistanceFromOrigin(position: NavBarPosition, normalizedPos: Float): Float = when (position) {
        NavBarPosition.LEFT -> ((normalizedPos + 1f) * 0.5f).coerceIn(0f, 1f)
        NavBarPosition.CENTER -> abs(normalizedPos).coerceIn(0f, 1f)
        NavBarPosition.RIGHT -> ((1f - normalizedPos) * 0.5f).coerceIn(0f, 1f)
    }

    /**
     * Staggered reveal progress in `[0f, 1f]` for an item at [distanceFromOrigin] as the bar
     * expands (`0f` -> `1f`) or collapses (`1f` -> `0f`).
     */
    fun itemRevealProgress(clampedExpandProgress: Float, distanceFromOrigin: Float): Float {
        val clamped = clampedExpandProgress.coerceIn(0f, 1f)
        val dist = distanceFromOrigin.coerceIn(0f, 1f)
        val start = 0.22f + dist * 0.22f
        val end = (start + 0.48f).coerceAtMost(1f)
        return ((clamped - start) / (end - start)).coerceIn(0f, 1f)
    }

    /**
     * Signed horizontal slide multiplier in `[-1f, +1f]` for an item's enter/exit glide:
     * - [NavBarPosition.LEFT]: glides rightward from the left anchor (`-` -> `0`)
     * - [NavBarPosition.CENTER]: blooms symmetrically outward from center (`+` -> `0` on left, `-` -> `0` on right)
     * - [NavBarPosition.RIGHT]: glides leftward from the right anchor (`+` -> `0`)
     */
    fun itemTranslationFactor(
        position: NavBarPosition,
        normalizedPos: Float,
        itemProgress: Float
    ): Float {
        val remaining = 1f - itemProgress.coerceIn(0f, 1f)
        return when (position) {
            NavBarPosition.LEFT -> -remaining
            NavBarPosition.CENTER -> -normalizedPos.coerceIn(-1f, 1f) * remaining
            NavBarPosition.RIGHT -> remaining
        }
    }

    fun itemScale(itemProgress: Float): Float = 0.86f + 0.14f * itemProgress.coerceIn(0f, 1f)

    fun gripAlpha(clampedExpandProgress: Float): Float =
        ((0.32f - clampedExpandProgress.coerceIn(0f, 1f)) / 0.32f).coerceIn(0f, 1f)

    /**
     * Signed horizontal nudge for the collapsed 3-bar grip as it hands off to the expanding bar.
     */
    fun gripTranslationFactor(position: NavBarPosition, gripAlpha: Float): Float {
        val gone = 1f - gripAlpha.coerceIn(0f, 1f)
        return when (position) {
            NavBarPosition.LEFT -> gone
            NavBarPosition.CENTER -> 0f
            NavBarPosition.RIGHT -> -gone
        }
    }
}
