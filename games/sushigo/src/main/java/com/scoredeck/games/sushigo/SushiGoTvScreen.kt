package com.scoredeck.games.sushigo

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
fun SushiGoTvScreen(match: SushiGoMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.sushigo_game_title))
        return
    }

    val rounds = match.roundsForTv()
    val leaders = match.leaderIds()
    val dessertBonuses = match.dessertBonuses()
    val showDessertBonus = match.isFinished || match.isFinalRound
    val gameTitle = if (match.isPartyMode) {
        stringResource(R.string.sushigo_party_title)
    } else {
        stringResource(R.string.sushigo_game_title)
    }
    val badges = buildList {
        if (match.isFinished) {
            add(stringResource(R.string.sushigo_final_badge))
        } else {
            add(stringResource(R.string.sushigo_round_of_total, match.round, match.totalRounds))
        }
        if (match.isPartyMode) {
            add(stringResource(R.string.sushigo_party_badge))
        }
    }

    val rollShortRes = when (match.activeRoll) {
        SushiGoRollType.MAKI -> R.string.sushigo_tv_maki_short
        SushiGoRollType.TEMAKI -> R.string.sushigo_tv_temaki_short
        SushiGoRollType.URAMAKI -> R.string.sushigo_tv_uramaki_short
    }
    val dessertRowLabel = when (match.activeDessert) {
        SushiGoDessertType.PUDDING -> stringResource(R.string.sushigo_tv_pudding_row)
        SushiGoDessertType.GREEN_TEA_ICE_CREAM -> stringResource(R.string.sushigo_tv_ice_cream_row)
        SushiGoDessertType.FRUIT -> stringResource(R.string.sushigo_tv_fruit_row)
    }

    TvScaffold(
        title = "$gameTitle  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val playerCount = match.players.size.coerceAtLeast(1)
            val roundColWidth = when {
                maxWidth < 460.dp -> 60.dp
                maxWidth < 720.dp -> 72.dp
                else -> 86.dp
            }
            val columnGap = if (playerCount >= 5 || maxWidth < 520.dp) 5.dp else 8.dp
            val perPlayerWidthDp =
                (maxWidth.value - roundColWidth.value - (playerCount * columnGap.value)) / playerCount
            val narrowCells = perPlayerWidthDp < 105f
            val ultraNarrowCells = perPlayerWidthDp < 72f

            val headerHeight = when {
                maxHeight < 340.dp -> 60.dp
                narrowCells -> 70.dp
                else -> 80.dp
            }
            val sectionGap = 8.dp
            val rowGap = 6.dp
            val summaryRowHeight = 34.dp
            val dessertRowHeight = if (maxHeight < 360.dp) 44.dp else 54.dp
            val rowsBudgetDp = (maxHeight.value - headerHeight.value - sectionGap.value).coerceAtLeast(96f)

            val window = planTvRoundWindow(
                allRows = rounds,
                availableHeightDp = rowsBudgetDp,
                comfortableRowHeightDp = 58f,
                minRowHeightDp = 38f,
                rowGapDp = rowGap.value,
                summaryRowHeightDp = summaryRowHeight.value,
                pinnedFooterHeightDp = if (rounds.isNotEmpty()) dessertRowHeight.value else 0f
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
                        SushiGoTvPlayerHeaderCell(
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
                    val footerReserve = dessertRowHeight.value + rowGap.value
                    val foldedReserve = if (window.hasFoldedEarlier) summaryRowHeight.value + rowGap.value else 0f
                    val usableForVisible = (rowsBudgetDp - footerReserve - foldedReserve).coerceAtLeast(36f)
                    val fitRowHeight = (
                        usableForVisible - (window.visibleRows.size - 1) * rowGap.value
                        ) / window.visibleRows.size
                    val rowHeight = fitRowHeight.coerceIn(36f, 74.dp.value).dp
                    val inlineCellLayout = rowHeight < 48.dp && !narrowCells

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(rowGap)
                    ) {
                        if (window.hasFoldedEarlier) {
                            val firstNum = window.foldedEarlier.first().roundNumber
                            val lastNum = window.foldedEarlier.last().roundNumber
                            val rangeLabel = if (firstNum == lastNum) {
                                stringResource(CoreR.string.cast_tv_round_short, firstNum)
                            } else {
                                "${stringResource(CoreR.string.cast_tv_round_short, firstNum)}–$lastNum"
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(summaryRowHeight),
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
                                    match.players.forEach { player ->
                                        val subtotal = window.foldedEarlier.sumOf { it.roundDeltas[player.id] ?: 0 }
                                        Text(
                                            text = formatSignedScore(subtotal),
                                            modifier = Modifier.weight(1f),
                                            style = if (narrowCells) {
                                                MaterialTheme.typography.labelMedium
                                            } else {
                                                MaterialTheme.typography.titleSmall
                                            },
                                            color = TvMuted,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        window.visibleRows.forEach { row ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowHeight),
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
                                    Text(
                                        text = stringResource(CoreR.string.cast_tv_round_short, row.roundNumber),
                                        modifier = Modifier.width(roundColWidth),
                                        style = if (narrowCells) {
                                            MaterialTheme.typography.labelLarge
                                        } else {
                                            MaterialTheme.typography.titleMedium
                                        },
                                        fontWeight = if (row.isLive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (row.isLive) TvAccent else TvMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center
                                    )
                                    match.players.forEach { player ->
                                        val delta = row.roundDeltas[player.id] ?: 0
                                        val rollPts = row.rollBonuses[player.id] ?: 0
                                        val deltaColor = when {
                                            delta > 0 -> TvPositive
                                            delta < 0 -> TvNegative
                                            else -> TvText
                                        }
                                        val rollColor = if (rollPts < 0) TvNegative else TvGold
                                        if (inlineCellLayout && rollPts != 0) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                horizontalArrangement = Arrangement.spacedBy(
                                                    6.dp,
                                                    Alignment.CenterHorizontally
                                                ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = formatSignedScore(delta),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = deltaColor,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Text(
                                                    text = stringResource(
                                                        rollShortRes,
                                                        formatSignedScore(rollPts)
                                                    ),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = rollColor,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        } else {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = formatSignedScore(delta),
                                                    style = when {
                                                        ultraNarrowCells -> MaterialTheme.typography.titleSmall
                                                        narrowCells -> MaterialTheme.typography.titleMedium
                                                        else -> MaterialTheme.typography.titleLarge
                                                    },
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = deltaColor,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                if (rollPts != 0) {
                                                    Text(
                                                        text = stringResource(
                                                            rollShortRes,
                                                            formatSignedScore(rollPts)
                                                        ),
                                                        style = if (ultraNarrowCells) {
                                                            MaterialTheme.typography.labelSmall
                                                        } else {
                                                            MaterialTheme.typography.labelMedium
                                                        },
                                                        color = rollColor,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Pinned Dessert summary row (guaranteed visible on screen)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(dessertRowHeight),
                            shape = RoundedCornerShape(12.dp),
                            color = TvSurfaceLeader,
                            border = BorderStroke(1.dp, TvGold.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(columnGap)
                            ) {
                                Text(
                                    text = dessertRowLabel,
                                    modifier = Modifier.width(roundColWidth),
                                    style = if (narrowCells) {
                                        MaterialTheme.typography.labelMedium
                                    } else {
                                        MaterialTheme.typography.titleSmall
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    color = TvGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                match.players.forEach { player ->
                                    val countText = when (match.activeDessert) {
                                        SushiGoDessertType.PUDDING -> "×${match.totalPuddings(player.id)}"
                                        SushiGoDessertType.GREEN_TEA_ICE_CREAM -> "×${match.totalGreenTeaIceCream(player.id)}"
                                        SushiGoDessertType.FRUIT -> {
                                            val (w, pi, o) = match.totalFruitCounts(player.id)
                                            "$w/$pi/$o"
                                        }
                                    }
                                    val bonus = if (showDessertBonus) (dessertBonuses[player.id] ?: 0) else 0
                                    if (dessertRowHeight <= 46.dp && !narrowCells && showDessertBonus && bonus != 0) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(
                                                6.dp,
                                                Alignment.CenterHorizontally
                                            ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = countText,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TvText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = formatSignedScore(bonus),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (bonus > 0) TvPositive else TvNegative,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = countText,
                                                style = if (ultraNarrowCells) {
                                                    MaterialTheme.typography.labelLarge
                                                } else {
                                                    MaterialTheme.typography.titleMedium
                                                },
                                                color = TvText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            if (showDessertBonus && bonus != 0) {
                                                Text(
                                                    text = formatSignedScore(bonus),
                                                    style = if (ultraNarrowCells) {
                                                        MaterialTheme.typography.labelSmall
                                                    } else {
                                                        MaterialTheme.typography.labelMedium
                                                    },
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (bonus > 0) TvPositive else TvNegative,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoTvPlayerHeaderCell(
    player: SushiGoPlayer,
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
                        size = if (narrow) 20.dp else 28.dp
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
