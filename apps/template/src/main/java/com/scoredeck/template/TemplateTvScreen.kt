package com.scoredeck.template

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
fun TemplateTvScreen(match: TemplateMatch?, gameTitle: String) {
    if (match == null) {
        CastTvWaiting(title = gameTitle)
        return
    }

    val allRounds = match.allRoundsForTv()
    val leaderId = match.leaderId()
    val badges = buildList {
        add(stringResource(CoreR.string.game_round_label, match.round))
        match.targetScore?.let {
            add(stringResource(CoreR.string.game_target_badge, it))
        }
    }

    TvScaffold(
        title = "$gameTitle  ·  ${match.groupName}",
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
                comfortableRowHeightDp = 50f,
                minRowHeightDp = 34f,
                rowGapDp = rowGap.value,
                summaryRowHeightDp = summaryRowHeight.value
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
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
                        val isLeader = player.id == leaderId
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(if (narrowCells) 10.dp else 14.dp),
                            color = if (isLeader) TvSurfaceLeader else TvSurface,
                            border = BorderStroke(
                                width = if (isLeader) 2.dp else 1.dp,
                                color = if (isLeader) TvGold else TvBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = if (ultraNarrowCells) 4.dp else 8.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(if (narrowCells) 4.dp else 6.dp)
                                ) {
                                    if (!ultraNarrowCells) {
                                        PlayerAvatarBadge(
                                            name = player.name,
                                            colorHex = player.colorHex,
                                            size = if (narrowCells) 20.dp else 26.dp
                                        )
                                    }
                                    Text(
                                        text = player.name,
                                        style = if (narrowCells) {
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
                                    if (isLeader && !ultraNarrowCells) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = TvGold,
                                            modifier = Modifier.size(if (narrowCells) 14.dp else 18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = (match.scores[player.id] ?: 0).toString(),
                                    style = when {
                                        ultraNarrowCells -> MaterialTheme.typography.titleMediumEmphasized
                                        narrowCells -> MaterialTheme.typography.titleLargeEmphasized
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
                    val rowHeight = fitRowHeight.coerceIn(32f, 58f).dp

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
                                        val subtotal = window.foldedEarlier.sumOf { it.deltas[player.id] ?: 0 }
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
                                            MaterialTheme.typography.titleSmall
                                        },
                                        fontWeight = if (row.isLive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (row.isLive) TvAccent else TvMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center
                                    )
                                    match.players.forEach { player ->
                                        val delta = row.deltas[player.id] ?: 0
                                        Text(
                                            text = formatSignedScore(delta),
                                            modifier = Modifier.weight(1f),
                                            style = when {
                                                ultraNarrowCells -> MaterialTheme.typography.labelLarge
                                                narrowCells -> MaterialTheme.typography.titleSmall
                                                else -> MaterialTheme.typography.titleLargeEmphasized
                                            },
                                            color = when {
                                                delta > 0 -> TvPositive
                                                delta < 0 -> TvNegative
                                                else -> TvMuted
                                            },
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
            }
        }
    }
}
