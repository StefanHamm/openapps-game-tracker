package com.scoredeck.games.kniffel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.TvAccent
import com.scoredeck.core.ui.components.TvBorder
import com.scoredeck.core.ui.components.TvGold
import com.scoredeck.core.ui.components.TvMuted
import com.scoredeck.core.ui.components.TvNegative
import com.scoredeck.core.ui.components.TvPositive
import com.scoredeck.core.ui.components.TvScaffold
import com.scoredeck.core.ui.components.TvSurface
import com.scoredeck.core.ui.components.TvSurfaceHighlight
import com.scoredeck.core.ui.components.TvSurfaceLeader
import com.scoredeck.core.ui.components.TvSurfaceMuted
import com.scoredeck.core.ui.components.TvText

private sealed interface KniffelTvRow {
    data class Category(val category: KniffelCategory) : KniffelTvRow
    data object UpperBonus : KniffelTvRow
    data object UpperTotal : KniffelTvRow
    data object ExtraKniffels : KniffelTvRow
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KniffelTvScreen(match: KniffelMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.kniffel_game_title))
        return
    }

    val leaders = match.leaderIds()
    val activePlayerId = match.activePlayerId
    val activePlayer = match.players.firstOrNull { it.id == activePlayerId }
    val badges = buildList {
        if (match.isFinished) {
            add(stringResource(R.string.kniffel_final_badge))
        } else {
            add(stringResource(R.string.kniffel_round_of_total, match.round, KniffelScoring.TOTAL_ROUNDS))
            if (activePlayer != null && match.players.size > 1) {
                add(stringResource(R.string.kniffel_up_next, activePlayer.name))
            }
        }
    }

    val hasAnyExtra = match.players.any { match.sheetOf(it.id).extraKniffels > 0 }

    TvScaffold(
        title = "${stringResource(R.string.kniffel_game_title)}  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableWidth = maxWidth
            val playerCount = match.players.size.coerceAtLeast(1)
            val useSplitLayout = availableWidth >= 760.dp && playerCount <= 4

            val headerHeight = when {
                maxHeight < 340.dp -> 56.dp
                maxHeight < 480.dp -> 66.dp
                else -> 76.dp
            }
            val sectionGap = 8.dp
            val bodyBudgetDp = (maxHeight.value - headerHeight.value - sectionGap.value).coerceAtLeast(120f)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                // Player totals header strip
                KniffelTvPlayerHeaderRow(
                    match = match,
                    leaders = leaders,
                    activePlayerId = activePlayerId,
                    headerHeight = headerHeight,
                    totalWidth = availableWidth
                )

                if (useSplitLayout) {
                    val leftRows = buildList {
                        KniffelCategory.upper.forEach { add(KniffelTvRow.Category(it)) }
                        add(KniffelTvRow.UpperBonus)
                        add(KniffelTvRow.UpperTotal)
                    }
                    val rightRows = buildList {
                        KniffelCategory.lower.forEach { add(KniffelTvRow.Category(it)) }
                        if (hasAnyExtra) {
                            add(KniffelTvRow.ExtraKniffels)
                        }
                    }
                    val maxRowsInPane = maxOf(leftRows.size, rightRows.size)
                    val rowGap = if (bodyBudgetDp < 320f) 4.dp else 5.dp
                    val paneWidth = (availableWidth - 12.dp) / 2
                    val rowHeight = ((bodyBudgetDp - (maxRowsInPane - 1) * rowGap.value) / maxRowsInPane)
                        .coerceIn(24f, 54f)
                        .dp

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KniffelTvPane(
                            match = match,
                            rows = leftRows,
                            activePlayerId = activePlayerId,
                            paneWidth = paneWidth,
                            rowHeight = rowHeight,
                            rowGap = rowGap,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        KniffelTvPane(
                            match = match,
                            rows = rightRows,
                            activePlayerId = activePlayerId,
                            paneWidth = paneWidth,
                            rowHeight = rowHeight,
                            rowGap = rowGap,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    val allRows = buildList {
                        KniffelCategory.upper.forEach { add(KniffelTvRow.Category(it)) }
                        add(KniffelTvRow.UpperBonus)
                        KniffelCategory.lower.forEach { add(KniffelTvRow.Category(it)) }
                        if (hasAnyExtra) add(KniffelTvRow.ExtraKniffels)
                    }
                    val rowGap = if (bodyBudgetDp < 440f) 3.dp else 4.dp
                    val rowHeight = ((bodyBudgetDp - (allRows.size - 1) * rowGap.value) / allRows.size)
                        .coerceIn(18f, 44f)
                        .dp

                    KniffelTvPane(
                        match = match,
                        rows = allRows,
                        activePlayerId = activePlayerId,
                        paneWidth = availableWidth,
                        rowHeight = rowHeight,
                        rowGap = rowGap,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KniffelTvPlayerHeaderRow(
    match: KniffelMatch,
    leaders: Set<String>,
    activePlayerId: String?,
    headerHeight: Dp,
    totalWidth: Dp
) {
    val playerCount = match.players.size.coerceAtLeast(1)
    val gap = if (playerCount >= 5 || totalWidth < 520.dp) 5.dp else 8.dp
    val perPlayerWidthDp = (totalWidth.value - (playerCount - 1) * gap.value) / playerCount
    val narrow = perPlayerWidthDp < 130f
    val ultraNarrow = perPlayerWidthDp < 84f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(headerHeight),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        match.players.forEach { player ->
            val isLeader = player.id in leaders
            val isUp = player.id == activePlayerId
            val sheet = match.sheetOf(player.id)

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(if (narrow) 10.dp else 14.dp),
                color = when {
                    isLeader -> TvSurfaceLeader
                    isUp -> TvSurfaceHighlight
                    else -> TvSurface
                },
                border = BorderStroke(
                    width = if (isLeader || isUp) 2.dp else 1.dp,
                    color = when {
                        isLeader -> TvGold
                        isUp -> TvAccent
                        else -> TvBorder
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (ultraNarrow) 4.dp else 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (narrow) 4.dp else 6.dp)
                    ) {
                        if (!ultraNarrow) {
                            PlayerAvatarBadge(
                                name = player.name,
                                colorHex = player.colorHex,
                                size = if (narrow) 18.dp else 24.dp
                            )
                        }
                        Text(
                            text = player.name,
                            style = if (narrow) {
                                MaterialTheme.typography.labelLarge
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                isLeader -> TvGold
                                isUp -> TvAccent
                                else -> TvText
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLeader && !ultraNarrow) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = TvGold,
                                modifier = Modifier.size(if (narrow) 13.dp else 16.dp)
                            )
                        } else if (isUp && !ultraNarrow) {
                            Icon(
                                imageVector = Icons.Rounded.Casino,
                                contentDescription = null,
                                tint = TvAccent,
                                modifier = Modifier.size(if (narrow) 13.dp else 16.dp)
                            )
                        }
                    }
                    Text(
                        text = sheet.total.toString(),
                        style = when {
                            ultraNarrow -> MaterialTheme.typography.titleMediumEmphasized
                            narrow -> MaterialTheme.typography.titleLargeEmphasized
                            else -> MaterialTheme.typography.headlineSmallEmphasized
                        },
                        color = if (isLeader) TvPositive else TvText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun KniffelTvPane(
    match: KniffelMatch,
    rows: List<KniffelTvRow>,
    activePlayerId: String?,
    paneWidth: Dp,
    rowHeight: Dp,
    rowGap: Dp,
    modifier: Modifier = Modifier
) {
    val playerCount = match.players.size.coerceAtLeast(1)
    val labelColWidth = when {
        paneWidth < 340.dp -> 86.dp
        paneWidth < 460.dp -> 108.dp
        else -> 132.dp
    }
    val colGap = if (playerCount >= 5 || paneWidth < 360.dp) 4.dp else 6.dp
    val compactText = rowHeight < 30.dp
    val valueStyle = when {
        rowHeight < 26.dp -> MaterialTheme.typography.labelMedium
        rowHeight < 36.dp -> MaterialTheme.typography.titleSmall
        else -> MaterialTheme.typography.titleMedium
    }
    val labelStyle = when {
        rowHeight < 26.dp -> MaterialTheme.typography.labelSmall
        rowHeight < 36.dp -> MaterialTheme.typography.labelMedium
        else -> MaterialTheme.typography.titleSmall
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowGap)
    ) {
        rows.forEach { row ->
            val isSummary = row !is KniffelTvRow.Category
            val rowSurface = when (row) {
                is KniffelTvRow.UpperBonus -> TvSurfaceLeader
                is KniffelTvRow.UpperTotal -> TvSurfaceMuted
                is KniffelTvRow.ExtraKniffels -> TvSurfaceHighlight
                is KniffelTvRow.Category -> TvSurface
            }
            val rowBorder = when (row) {
                is KniffelTvRow.UpperBonus -> TvGold.copy(alpha = 0.45f)
                is KniffelTvRow.ExtraKniffels -> TvAccent.copy(alpha = 0.45f)
                else -> TvBorder
            }
            val labelText = when (row) {
                is KniffelTvRow.Category -> tvCategoryShortLabel(row.category, compactText)
                is KniffelTvRow.UpperBonus -> stringResource(R.string.kniffel_tv_bonus_row)
                is KniffelTvRow.UpperTotal -> stringResource(R.string.kniffel_total_upper)
                is KniffelTvRow.ExtraKniffels -> stringResource(R.string.kniffel_tv_extra_row)
            }
            val labelColor = when (row) {
                is KniffelTvRow.UpperBonus -> TvGold
                is KniffelTvRow.ExtraKniffels -> TvAccent
                is KniffelTvRow.UpperTotal -> TvText
                is KniffelTvRow.Category -> TvMuted
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight),
                shape = RoundedCornerShape(if (compactText) 7.dp else 10.dp),
                color = rowSurface,
                border = BorderStroke(1.dp, rowBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(colGap)
                ) {
                    Text(
                        text = labelText,
                        modifier = Modifier.width(labelColWidth),
                        style = labelStyle,
                        fontWeight = if (isSummary) FontWeight.SemiBold else FontWeight.Medium,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    match.players.forEach { player ->
                        val sheet = match.sheetOf(player.id)
                        val isLastEdited = row is KniffelTvRow.Category &&
                            match.lastEdit?.playerId == player.id &&
                            match.lastEdit.category == row.category
                        val (cellText, cellColor) = tvCellValue(row, sheet, isLastEdited, player.id == activePlayerId)

                        Text(
                            text = cellText,
                            modifier = Modifier.weight(1f),
                            style = valueStyle,
                            fontWeight = if (isLastEdited || isSummary) FontWeight.Bold else FontWeight.SemiBold,
                            color = cellColor,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private fun tvCellValue(
    row: KniffelTvRow,
    sheet: KniffelSheet,
    isLastEdited: Boolean,
    isActivePlayer: Boolean
): Pair<String, Color> = when (row) {
    is KniffelTvRow.Category -> {
        val v = sheet.scoreOf(row.category)
        when {
            v == null -> "·" to if (isActivePlayer) TvMuted else TvMuted.copy(alpha = 0.45f)
            v == 0 -> "✕" to TvNegative.copy(alpha = 0.85f)
            isLastEdited -> v.toString() to TvAccent
            else -> v.toString() to TvText
        }
    }

    is KniffelTvRow.UpperBonus -> {
        when {
            sheet.upperBonus > 0 -> "+${sheet.upperBonus}" to TvPositive
            sheet.upperBonusLost -> "0" to TvNegative.copy(alpha = 0.8f)
            else -> "${sheet.upperSum}/${KniffelScoring.UPPER_BONUS_THRESHOLD}" to TvMuted
        }
    }

    is KniffelTvRow.UpperTotal -> sheet.upperTotal.toString() to TvText

    is KniffelTvRow.ExtraKniffels -> {
        if (sheet.extraKniffelPoints > 0) {
            "+${sheet.extraKniffelPoints}" to TvGold
        } else {
            "·" to TvMuted.copy(alpha = 0.45f)
        }
    }
}

@Composable
private fun tvCategoryShortLabel(category: KniffelCategory, compact: Boolean): String =
    if (compact) {
        stringResource(
            when (category) {
                KniffelCategory.ONES -> R.string.kniffel_tv_ones
                KniffelCategory.TWOS -> R.string.kniffel_tv_twos
                KniffelCategory.THREES -> R.string.kniffel_tv_threes
                KniffelCategory.FOURS -> R.string.kniffel_tv_fours
                KniffelCategory.FIVES -> R.string.kniffel_tv_fives
                KniffelCategory.SIXES -> R.string.kniffel_tv_sixes
                KniffelCategory.THREE_OF_A_KIND -> R.string.kniffel_tv_three_kind
                KniffelCategory.FOUR_OF_A_KIND -> R.string.kniffel_tv_four_kind
                KniffelCategory.FULL_HOUSE -> R.string.kniffel_tv_full_house
                KniffelCategory.SMALL_STRAIGHT -> R.string.kniffel_tv_small_straight
                KniffelCategory.LARGE_STRAIGHT -> R.string.kniffel_tv_large_straight
                KniffelCategory.KNIFFEL -> R.string.kniffel_cat_kniffel
                KniffelCategory.CHANCE -> R.string.kniffel_cat_chance
            }
        )
    } else {
        categoryLabel(category)
    }
