package com.scoredeck.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvScoreboardLayoutTest {

    @Test
    fun planTvRoundWindow_showsAllRoundsWhenTheyFitWithinHeight() {
        val rounds = (1..5).toList()
        val window = planTvRoundWindow(
            allRows = rounds,
            availableHeightDp = 360f,
            comfortableRowHeightDp = 52f,
            minRowHeightDp = 36f,
            rowGapDp = 6f,
            summaryRowHeightDp = 34f
        )
        assertFalse(window.hasFoldedEarlier)
        assertEquals(rounds, window.visibleRows)
        assertEquals(TvDensity.COMFORTABLE, window.density)
    }

    @Test
    fun planTvRoundWindow_foldsEarlierRoundsAndAlwaysKeepsLatestRoundVisible() {
        val rounds = (1..20).toList()
        val availableHeight = 340f
        val minRowHeight = 36f
        val gap = 6f
        val summaryHeight = 34f

        val window = planTvRoundWindow(
            allRows = rounds,
            availableHeightDp = availableHeight,
            comfortableRowHeightDp = 52f,
            minRowHeightDp = minRowHeight,
            rowGapDp = gap,
            summaryRowHeightDp = summaryHeight
        )

        assertTrue(window.hasFoldedEarlier)
        assertEquals(20, window.visibleRows.last())
        assertEquals(rounds, window.foldedEarlier + window.visibleRows)

        val totalUsedHeight = summaryHeight + gap +
            window.visibleRows.size * minRowHeight +
            (window.visibleRows.size - 1) * gap
        assertTrue(
            "Folded summary + visible rows ($totalUsedHeight dp) must fit within $availableHeight dp",
            totalUsedHeight <= availableHeight
        )
    }

    @Test
    fun planTvRoundWindow_reservesPinnedFooterHeightForPuddingRow() {
        val rounds = (1..10).toList()
        val availableHeight = 320f
        val minRowHeight = 38f
        val gap = 6f
        val summaryHeight = 34f
        val footerHeight = 54f

        val window = planTvRoundWindow(
            allRows = rounds,
            availableHeightDp = availableHeight,
            comfortableRowHeightDp = 58f,
            minRowHeightDp = minRowHeight,
            rowGapDp = gap,
            summaryRowHeightDp = summaryHeight,
            pinnedFooterHeightDp = footerHeight
        )

        assertTrue(window.hasFoldedEarlier)
        assertEquals(10, window.visibleRows.last())
        val totalUsed = summaryHeight + gap +
            window.visibleRows.size * minRowHeight +
            (window.visibleRows.size - 1) * gap +
            gap + footerHeight
        assertTrue(
            "Rows + summary + pinned footer ($totalUsed dp) must fit within $availableHeight dp",
            totalUsed <= availableHeight
        )
    }

    @Test
    fun planTvCardGrid_expandsColumnsSoAll18PlayersFitOn1080pTv() {
        val plan = planTvCardGrid(
            itemCount = 18,
            availableWidthDp = 912f,
            availableHeightDp = 440f,
            minCardWidthDp = 215f,
            preferredRowHeightDp = 114f,
            minRowHeightDp = 64f,
            gapDp = 8f,
            maxColumns = 4
        )

        assertEquals(4, plan.columns)
        assertEquals(5, plan.rows)
        val totalHeight = plan.rows * plan.cellHeightDp + (plan.rows - 1) * 8f
        assertTrue(totalHeight <= 440.5f)
    }

    @Test
    fun planTvCardGrid_usesSingleColumnOnNarrowPortraitPreview() {
        val plan = planTvCardGrid(
            itemCount = 4,
            availableWidthDp = 360f,
            availableHeightDp = 640f,
            minCardWidthDp = 220f,
            preferredRowHeightDp = 96f,
            minRowHeightDp = 56f,
            gapDp = 10f,
            maxColumns = 4
        )

        assertEquals(1, plan.columns)
        assertEquals(4, plan.rows)
        assertEquals(TvDensity.COMFORTABLE, plan.density)
    }

    @Test
    fun planTvFeedCount_neverOverflowsAvailableHeightAndReportsHiddenCount() {
        val feed = planTvFeedCount(
            totalItems = 25,
            availableHeightDp = 280f,
            rowHeightDp = 46f,
            rowGapDp = 6f
        )

        assertEquals(5, feed.visibleCount)
        assertEquals(20, feed.hiddenCount)
        val totalUsed = feed.visibleCount * 46f + (feed.visibleCount - 1) * 6f
        assertTrue(totalUsed <= 280f)
    }

    @Test
    fun computeTvViewportMetrics_distinguishesTvLandscapeAndPhonePortrait() {
        val tv = computeTvViewportMetrics(widthDp = 960f, heightDp = 540f)
        assertTrue(tv.isLandscape)
        assertFalse(tv.isCompactWidth)

        val phone = computeTvViewportMetrics(widthDp = 390f, heightDp = 800f)
        assertFalse(phone.isLandscape)
        assertTrue(phone.isCompactWidth)
    }
}
