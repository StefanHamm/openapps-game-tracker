package com.scoredeck.core.ui.components

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Visual density tier chosen from the actual height available per row/card on a TV or preview screen.
 */
enum class TvDensity {
    COMFORTABLE,
    COMPACT,
    DENSE
}

/**
 * Viewport metrics derived from the live TV / preview bounds so every game scoreboard adapts
 * cleanly across 1080p Cast VirtualDisplay (960×540 dp), large TVs, and phone previews.
 */
data class TvViewportMetrics(
    val widthDp: Float,
    val heightDp: Float,
    val isLandscape: Boolean,
    val isCompactWidth: Boolean,
    val isCompactHeight: Boolean,
    val horizontalPaddingDp: Float,
    val verticalPaddingDp: Float,
    val sectionGapDp: Float
)

fun computeTvViewportMetrics(widthDp: Float, heightDp: Float): TvViewportMetrics {
    val safeW = widthDp.coerceAtLeast(1f)
    val safeH = heightDp.coerceAtLeast(1f)
    val isCompactWidth = safeW < 540f
    val isCompactHeight = safeH < 440f
    val isLandscape = safeW >= safeH && safeW >= 600f
    val horizontalPadding = when {
        safeW < 480f -> 14f
        safeW < 840f -> 20f
        safeW < 1200f -> 24f
        else -> 32f
    }
    val verticalPadding = when {
        safeH < 420f -> 12f
        safeH < 640f -> 18f
        else -> 24f
    }
    val sectionGap = when {
        safeH < 420f -> 8f
        safeH < 640f -> 10f
        else -> 14f
    }
    return TvViewportMetrics(
        widthDp = safeW,
        heightDp = safeH,
        isLandscape = isLandscape,
        isCompactWidth = isCompactWidth,
        isCompactHeight = isCompactHeight,
        horizontalPaddingDp = horizontalPadding,
        verticalPaddingDp = verticalPadding,
        sectionGapDp = sectionGap
    )
}

/**
 * Result of fitting a chronological list of rounds (oldest -> newest) into a fixed TV height.
 * When all rounds do not fit, earlier rounds are grouped into [foldedEarlier] so they can be
 * summarized in one compact carry-forward row while the latest rounds (including the live round)
 * always remain 100% visible on screen.
 */
data class TvRoundWindow<T>(
    val foldedEarlier: List<T>,
    val visibleRows: List<T>,
    val density: TvDensity
) {
    val hasFoldedEarlier: Boolean
        get() = foldedEarlier.isNotEmpty()
}

fun <T> planTvRoundWindow(
    allRows: List<T>,
    availableHeightDp: Float,
    comfortableRowHeightDp: Float = 52f,
    minRowHeightDp: Float = 36f,
    rowGapDp: Float = 6f,
    summaryRowHeightDp: Float = 34f,
    pinnedFooterHeightDp: Float = 0f
): TvRoundWindow<T> {
    if (allRows.isEmpty()) {
        return TvRoundWindow(
            foldedEarlier = emptyList(),
            visibleRows = emptyList(),
            density = TvDensity.COMFORTABLE
        )
    }

    val footerReserve = if (pinnedFooterHeightDp > 0f) pinnedFooterHeightDp + rowGapDp else 0f
    val rowsBudget = (availableHeightDp - footerReserve).coerceAtLeast(minRowHeightDp)
    val maxFitAll = floor((rowsBudget + rowGapDp) / (minRowHeightDp + rowGapDp))
        .toInt()
        .coerceAtLeast(1)

    if (allRows.size <= maxFitAll) {
        val perRow = (rowsBudget - (allRows.size - 1) * rowGapDp) / allRows.size
        return TvRoundWindow(
            foldedEarlier = emptyList(),
            visibleRows = allRows,
            density = densityForRowHeight(perRow, comfortableRowHeightDp, minRowHeightDp)
        )
    }

    val latestBudget = (rowsBudget - summaryRowHeightDp - rowGapDp).coerceAtLeast(minRowHeightDp)
    val maxLatest = floor((latestBudget + rowGapDp) / (minRowHeightDp + rowGapDp))
        .toInt()
        .coerceAtLeast(1)
    val visibleCount = maxLatest.coerceAtMost(allRows.size - 1).coerceAtLeast(1)
    val folded = allRows.dropLast(visibleCount)
    val visible = allRows.takeLast(visibleCount)
    val perRow = (latestBudget - (visibleCount - 1) * rowGapDp) / visibleCount

    return TvRoundWindow(
        foldedEarlier = folded,
        visibleRows = visible,
        density = densityForRowHeight(perRow, comfortableRowHeightDp, minRowHeightDp)
    )
}

/**
 * Result of laying out [itemCount] player/side cards inside a fixed TV viewport without scrolling.
 */
data class TvGridPlan(
    val columns: Int,
    val rows: Int,
    val cellHeightDp: Float,
    val density: TvDensity
)

fun planTvCardGrid(
    itemCount: Int,
    availableWidthDp: Float,
    availableHeightDp: Float,
    minCardWidthDp: Float = 220f,
    preferredRowHeightDp: Float = 96f,
    minRowHeightDp: Float = 56f,
    gapDp: Float = 10f,
    maxColumns: Int = 4
): TvGridPlan {
    if (itemCount <= 0) {
        return TvGridPlan(columns = 1, rows = 0, cellHeightDp = availableHeightDp, density = TvDensity.COMFORTABLE)
    }

    val safeW = availableWidthDp.coerceAtLeast(minCardWidthDp)
    val safeH = availableHeightDp.coerceAtLeast(minRowHeightDp)
    val maxColsByWidth = floor((safeW + gapDp) / (minCardWidthDp + gapDp))
        .toInt()
        .coerceIn(1, maxColumns.coerceAtLeast(1))
    val maxCols = maxColsByWidth.coerceAtMost(itemCount)

    fun rowsFor(cols: Int): Int = ceil(itemCount.toDouble() / cols.toDouble()).toInt().coerceAtLeast(1)
    fun heightFor(cols: Int): Float {
        val r = rowsFor(cols)
        return (safeH - (r - 1) * gapDp) / r
    }

    var chosenCols: Int? = null
    for (cols in 1..maxCols) {
        if (heightFor(cols) >= preferredRowHeightDp) {
            chosenCols = cols
            break
        }
    }
    if (chosenCols == null) {
        // Pick the smallest column count that minimizes row count (maximizing height per card)
        // while staying within the width-safe column limit.
        val minRows = rowsFor(maxCols)
        chosenCols = (1..maxCols).first { rowsFor(it) == minRows }
    }
    val finalCols = chosenCols
    val finalRows = rowsFor(finalCols)
    val cellHeight = heightFor(finalCols).coerceAtLeast(36f)
    return TvGridPlan(
        columns = finalCols,
        rows = finalRows,
        cellHeightDp = cellHeight,
        density = densityForRowHeight(cellHeight, preferredRowHeightDp, minRowHeightDp)
    )
}

/**
 * Computes how many newest feed items (e.g., Scrabble recent plays) fit completely in [availableHeightDp]
 * without slicing the bottom row in half.
 */
data class TvFeedPlan(
    val visibleCount: Int,
    val hiddenCount: Int
)

fun planTvFeedCount(
    totalItems: Int,
    availableHeightDp: Float,
    rowHeightDp: Float = 48f,
    rowGapDp: Float = 6f,
    minVisible: Int = 1
): TvFeedPlan {
    if (totalItems <= 0) return TvFeedPlan(visibleCount = 0, hiddenCount = 0)
    val maxFit = floor((availableHeightDp.coerceAtLeast(rowHeightDp) + rowGapDp) / (rowHeightDp + rowGapDp))
        .toInt()
        .coerceAtLeast(minVisible)
    val visible = maxFit.coerceAtMost(totalItems)
    return TvFeedPlan(
        visibleCount = visible,
        hiddenCount = (totalItems - visible).coerceAtLeast(0)
    )
}

private fun densityForRowHeight(
    rowHeightDp: Float,
    comfortableDp: Float,
    minDp: Float
): TvDensity {
    val midDp = (comfortableDp + minDp) / 2f
    return when {
        rowHeightDp >= comfortableDp -> TvDensity.COMFORTABLE
        rowHeightDp >= midDp -> TvDensity.COMPACT
        else -> TvDensity.DENSE
    }
}
