package com.scoredeck.games.skullking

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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.scoredeck.core.ui.components.formatSignedScore
import com.scoredeck.core.ui.components.planTvRoundWindow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SkullKingTvScreen(match: SkullKingMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.skullking_game_title))
        return
    }

    val allRounds = match.allRoundsForTv()
    val leaders = match.leaderIds()
    val badges = buildList {
        add(stringResource(R.string.skullking_round_of_total, match.round, match.totalRounds))
        if (match.isRascalMode) {
            add(stringResource(R.string.skullking_scoring_rascal))
        }
        if (!match.isFinished) {
            val phaseLabel = if (match.phase == SkullKingRoundPhase.BIDDING) {
                stringResource(R.string.skullking_phase_bids)
            } else {
                stringResource(R.string.skullking_phase_tricks)
            }
            add(phaseLabel)
        }
    }

    TvScaffold(
        title = "${stringResource(R.string.skullking_game_title)}  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val playerCount = match.players.size.coerceAtLeast(1)
            val roundColWidth = when {
                maxWidth < 460.dp -> 48.dp
                maxWidth < 720.dp -> 56.dp
                else -> 68.dp
            }
            val columnGap = if (playerCount >= 6 || maxWidth < 520.dp) 4.dp else 8.dp
            val perPlayerWidthDp =
                (maxWidth.value - roundColWidth.value - (playerCount * columnGap.value)) / playerCount
            val narrowCells = perPlayerWidthDp < 105f
            val ultraNarrowCells = perPlayerWidthDp < 72f

            val headerHeight = when {
                maxHeight < 340.dp -> 60.dp
                narrowCells -> 68.dp
                else -> 76.dp
            }
            val sectionGap = 8.dp
            val rowGap = 5.dp
            val summaryRowHeight = if (maxHeight < 380.dp) 30.dp else 34.dp
            val rowsBudgetDp = (maxHeight.value - headerHeight.value - sectionGap.value).coerceAtLeast(44f)

            val window = planTvRoundWindow(
                allRows = allRounds,
                availableHeightDp = rowsBudgetDp,
                comfortableRowHeightDp = 52f,
                minRowHeightDp = 36f,
                rowGapDp = rowGap.value,
                summaryRowHeightDp = summaryRowHeight.value
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                // Proportional player header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(columnGap)
                ) {
                    Box(
                        modifier = Modifier
                            .width(roundColWidth)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(CoreR.string.cast_tv_total),
                            style = if (narrowCells) {
                                MaterialTheme.typography.labelSmall
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                            color = TvMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    match.players.forEach { player ->
                        val isLeader = player.id in leaders
                        SkullKingTvPlayerHeaderCell(
                            player = player,
                            totalScore = match.totalScore(player.id),
                            isLeader = isLeader,
                            narrow = narrowCells,
                            ultraNarrow = ultraNarrowCells,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }

                // Rounds table strictly bounded to available height
                if (window.visibleRows.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(CoreR.string.cast_tv_waiting),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    val usableForVisible = if (window.hasFoldedEarlier) {
                        (rowsBudgetDp - summaryRowHeight.value - rowGap.value).coerceAtLeast(32f)
                    } else {
                        rowsBudgetDp
                    }
                    val fitRowHeight = (
                        usableForVisible - (window.visibleRows.size - 1) * rowGap.value
                        ) / window.visibleRows.size
                    val rowHeight = fitRowHeight.coerceIn(32f, 60f).dp
                    val inlineCellLayout = rowHeight < 46.dp && !narrowCells

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(rowGap)
                    ) {
                        if (window.hasFoldedEarlier) {
                            SkullKingTvFoldedEarlierRow(
                                foldedRounds = window.foldedEarlier,
                                players = match.players,
                                roundColWidth = roundColWidth,
                                columnGap = columnGap,
                                narrow = narrowCells,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(summaryRowHeight)
                            )
                        }

                        window.visibleRows.forEach { row ->
                            SkullKingTvRoundRowCard(
                                row = row,
                                players = match.players,
                                scoringMode = match.scoringMode,
                                roundColWidth = roundColWidth,
                                columnGap = columnGap,
                                inlineLayout = inlineCellLayout,
                                narrow = narrowCells,
                                ultraNarrow = ultraNarrowCells,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowHeight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkullKingTvPlayerHeaderCell(
    player: SkullKingPlayer,
    totalScore: Int,
    isLeader: Boolean,
    narrow: Boolean,
    ultraNarrow: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (narrow) 10.dp else 14.dp),
        color = if (isLeader) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (isLeader) 2.dp else 1.dp,
            color = if (isLeader) TvGold else TvBorder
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
                        size = if (narrow) 20.dp else 26.dp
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
                    color = if (isLeader) TvGold else TvText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isLeader && !ultraNarrow) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = TvGold,
                        modifier = Modifier.size(if (narrow) 14.dp else 18.dp)
                    )
                }
            }
            Text(
                text = totalScore.toString(),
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

@Composable
private fun SkullKingTvFoldedEarlierRow(
    foldedRounds: List<SkullKingTvRoundRow>,
    players: List<SkullKingPlayer>,
    roundColWidth: Dp,
    columnGap: Dp,
    narrow: Boolean,
    modifier: Modifier = Modifier
) {
    val firstNum = foldedRounds.first().roundNumber
    val lastNum = foldedRounds.last().roundNumber
    val rangeLabel = if (firstNum == lastNum) {
        stringResource(CoreR.string.cast_tv_round_short, firstNum)
    } else {
        "${stringResource(CoreR.string.cast_tv_round_short, firstNum)}–$lastNum"
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = TvSurfaceMuted,
        border = BorderStroke(1.dp, TvBorder.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(columnGap)
        ) {
            Text(
                text = rangeLabel,
                modifier = Modifier.width(roundColWidth),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TvMuted,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
            players.forEach { player ->
                val subtotal = foldedRounds.sumOf { it.deltas[player.id] ?: 0 }
                Text(
                    text = formatSignedScore(subtotal),
                    modifier = Modifier.weight(1f),
                    style = if (narrow) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    color = TvMuted,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SkullKingTvRoundRowCard(
    row: SkullKingTvRoundRow,
    players: List<SkullKingPlayer>,
    scoringMode: SkullKingScoringMode,
    roundColWidth: Dp,
    columnGap: Dp,
    inlineLayout: Boolean,
    narrow: Boolean,
    ultraNarrow: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (row.isLive) TvSurfaceHighlight else TvSurface,
        border = BorderStroke(
            width = if (row.isLive) 1.5.dp else 1.dp,
            color = if (row.isLive) TvAccent.copy(alpha = 0.7f) else TvBorder
        )
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(columnGap)
        ) {
            Column(
                modifier = Modifier.width(roundColWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(CoreR.string.cast_tv_round_short, row.roundNumber),
                    style = if (narrow) {
                        MaterialTheme.typography.labelLarge
                    } else {
                        MaterialTheme.typography.titleSmall
                    },
                    fontWeight = if (row.isLive) FontWeight.Bold else FontWeight.Medium,
                    color = if (row.isLive) TvAccent else TvMuted,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
                if (row.voidedTricks > 0) {
                    Text(
                        text = "-${row.voidedTricks}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TvNegative,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center
                    )
                }
            }
            players.forEach { player ->
                SkullKingTvCell(
                    entry = row.entries[player.id],
                    cardsDealt = row.cardsDealt,
                    scoringMode = scoringMode,
                    inlineLayout = inlineLayout,
                    narrow = narrow,
                    ultraNarrow = ultraNarrow,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SkullKingTvCell(
    entry: SkullKingPlayerEntry?,
    cardsDealt: Int,
    scoringMode: SkullKingScoringMode,
    inlineLayout: Boolean,
    narrow: Boolean,
    ultraNarrow: Boolean,
    modifier: Modifier = Modifier
) {
    val bid = entry?.bid
    val tricks = entry?.tricks
    val score = entry?.calculateScore(cardsDealt = cardsDealt, scoringMode = scoringMode)
    val bonusMark = if ((entry?.awardedBonus(scoringMode) ?: 0) > 0) "★" else ""
    val label = when {
        bid == null && tricks == null -> "–"
        else -> "${bid ?: "–"}/${tricks ?: "–"}$bonusMark"
    }
    val scoreColor = when {
        score == null -> TvMuted
        entry.isExactHit -> TvPositive
        entry.isGlancingBlow(scoringMode) -> TvGold
        else -> TvNegative
    }
    val primaryStyle = when {
        ultraNarrow -> MaterialTheme.typography.labelMedium
        narrow || inlineLayout -> MaterialTheme.typography.titleSmall
        else -> MaterialTheme.typography.titleMedium
    }
    val secondaryStyle = when {
        ultraNarrow -> MaterialTheme.typography.labelSmall
        narrow || inlineLayout -> MaterialTheme.typography.titleSmall
        else -> MaterialTheme.typography.labelLarge
    }

    if (inlineLayout && score != null) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = primaryStyle,
                color = TvText,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = formatSignedScore(score),
                style = secondaryStyle,
                fontWeight = FontWeight.SemiBold,
                color = scoreColor,
                maxLines = 1,
                softWrap = false
            )
        }
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = primaryStyle,
                color = TvText,
                maxLines = 1,
                softWrap = false
            )
            if (score != null) {
                Text(
                    text = formatSignedScore(score),
                    style = secondaryStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = scoreColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
