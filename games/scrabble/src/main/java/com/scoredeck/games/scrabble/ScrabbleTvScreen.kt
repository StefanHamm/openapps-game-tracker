package com.scoredeck.games.scrabble

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.TvAccent
import com.scoredeck.core.ui.components.TvBorder
import com.scoredeck.core.ui.components.TvDensity
import com.scoredeck.core.ui.components.TvGold
import com.scoredeck.core.ui.components.TvMuted
import com.scoredeck.core.ui.components.TvNegative
import com.scoredeck.core.ui.components.TvPositive
import com.scoredeck.core.ui.components.TvScaffold
import com.scoredeck.core.ui.components.TvSurface
import com.scoredeck.core.ui.components.TvSurfaceLeader
import com.scoredeck.core.ui.components.TvSurfaceMuted
import com.scoredeck.core.ui.components.TvText
import com.scoredeck.core.ui.components.formatSignedScore
import com.scoredeck.core.ui.components.planTvCardGrid
import com.scoredeck.core.ui.components.planTvFeedCount

private val TvScrabbleTileBg = Color(0xFFFEF3C7)
private val TvScrabbleTileFg = Color(0xFF451A03)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScrabbleTvScreen(match: ScrabbleMatch?) {
    if (match == null) {
        CastTvWaiting(title = stringResource(R.string.scrabble_game_title))
        return
    }

    val leaders = match.leaderIds()
    val ranked = match.rankedPlayers()
    val playerById = match.players.associateBy { it.id }

    val badges = buildList {
        if (match.isFinished) {
            add(stringResource(R.string.scrabble_tv_final))
        } else {
            add(stringResource(R.string.scrabble_turn_badge, match.turnCount + 1))
            add(stringResource(CoreR.string.game_round_label, match.currentRoundNumber))
        }
        add(match.tileSet.code)
    }

    TvScaffold(
        title = "${stringResource(R.string.scrabble_game_title)}  ·  ${match.groupName}",
        subtitle = null,
        badges = badges
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useSplitPane = maxWidth >= 660.dp

            if (useSplitPane) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Left pane: ranked standings
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    ) {
                        ScrabbleStandingsGrid(
                            match = match,
                            ranked = ranked,
                            leaders = leaders,
                            availableWidthDp = maxWidth.value,
                            availableHeightDp = maxHeight.value,
                            maxColumns = if (ranked.size >= 5) 2 else 1
                        )
                    }

                    // Right pane: strictly bounded recent plays feed
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    ) {
                        ScrabbleRecentPlaysPanel(
                            match = match,
                            playerById = playerById,
                            availableHeightDp = maxHeight.value,
                            compactWidth = maxWidth < 400.dp
                        )
                    }
                }
            } else {
                val standingsRows = if (ranked.size <= 2) 1 else 2
                val standingsHeight = (standingsRows * 74 + (standingsRows - 1) * 8)
                    .toFloat()
                    .coerceAtMost(maxHeight.value * 0.44f)
                    .dp
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(standingsHeight)
                    ) {
                        ScrabbleStandingsGrid(
                            match = match,
                            ranked = ranked,
                            leaders = leaders,
                            availableWidthDp = maxWidth.value,
                            availableHeightDp = maxHeight.value,
                            maxColumns = 2
                        )
                    }
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ScrabbleRecentPlaysPanel(
                            match = match,
                            playerById = playerById,
                            availableHeightDp = maxHeight.value,
                            compactWidth = maxWidth < 460.dp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrabbleStandingsGrid(
    match: ScrabbleMatch,
    ranked: List<ScrabblePlayer>,
    leaders: Set<String>,
    availableWidthDp: Float,
    availableHeightDp: Float,
    maxColumns: Int
) {
    val gap = 8.dp
    val plan = planTvCardGrid(
        itemCount = ranked.size,
        availableWidthDp = availableWidthDp,
        availableHeightDp = availableHeightDp,
        minCardWidthDp = 150f,
        preferredRowHeightDp = 88f,
        minRowHeightDp = 58f,
        gapDp = gap.value,
        maxColumns = maxColumns
    )
    val rows = ranked.withIndex().chunked(plan.columns)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        rows.forEach { rowPlayers ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                rowPlayers.forEach { (index, player) ->
                    ScrabbleTvPlayerCard(
                        rank = index + 1,
                        match = match,
                        player = player,
                        isLeader = player.id in leaders,
                        density = plan.density,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                repeat(plan.columns - rowPlayers.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrabbleTvPlayerCard(
    rank: Int,
    match: ScrabbleMatch,
    player: ScrabblePlayer,
    isLeader: Boolean,
    density: TvDensity,
    modifier: Modifier = Modifier
) {
    val isUpNext = !match.isFinished && player.id == match.activePlayerId
    val total = match.totalScore(player.id)
    val bingos = match.bingoCount(player.id)
    val rackDelta = match.rackDelta(player.id)
    val lastTurn = match.lastTurnOf(player.id)
    val compact = density != TvDensity.COMFORTABLE

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (compact) 14.dp else 16.dp),
        color = if (isLeader) TvSurfaceLeader else TvSurface,
        border = BorderStroke(
            width = if (isLeader || isUpNext) 2.dp else 1.dp,
            color = when {
                isUpNext -> TvAccent
                isLeader -> TvGold
                else -> TvBorder
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            Text(
                text = "#$rank",
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isLeader) TvGold else TvMuted,
                maxLines = 1,
                softWrap = false
            )
            PlayerAvatarBadge(
                name = player.name,
                colorHex = player.colorHex,
                size = if (compact) 28.dp else 36.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = player.name,
                        style = if (compact) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.titleLargeEmphasized
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = TvText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLeader) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = TvGold,
                            modifier = Modifier.size(if (compact) 15.dp else 20.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isUpNext) {
                        Surface(
                            shape = CircleShape,
                            color = TvAccent.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = stringResource(R.string.scrabble_up_next_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = TvAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else if (match.isFinished && rackDelta != 0) {
                        Text(
                            text = stringResource(
                                R.string.scrabble_rack_delta_summary,
                                formatSignedScore(rackDelta)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (rackDelta > 0) TvPositive else TvNegative,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (lastTurn != null && density == TvDensity.COMFORTABLE) {
                        val lastLabel = when (lastTurn.kind) {
                            ScrabbleTurnKind.WORD -> if (lastTurn.word.isNotBlank()) {
                                "${lastTurn.word} ${formatSignedScore(lastTurn.points)}"
                            } else {
                                formatSignedScore(lastTurn.points)
                            }
                            ScrabbleTurnKind.PASS -> stringResource(R.string.scrabble_turn_pass)
                            ScrabbleTurnKind.SWAP -> stringResource(R.string.scrabble_turn_swap)
                        }
                        Text(
                            text = lastLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = TvMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (bingos > 0) {
                        Text(
                            text = if (bingos == 1) {
                                stringResource(R.string.scrabble_bingo_single)
                            } else {
                                stringResource(R.string.scrabble_bingos_summary, bingos)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TvGold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Text(
                text = total.toString(),
                style = if (compact) {
                    MaterialTheme.typography.headlineSmallEmphasized
                } else {
                    MaterialTheme.typography.headlineMediumEmphasized
                },
                color = if (isLeader) TvPositive else TvText,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrabbleRecentPlaysPanel(
    match: ScrabbleMatch,
    playerById: Map<String, ScrabblePlayer>,
    availableHeightDp: Float,
    compactWidth: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        color = TvSurfaceMuted,
        border = BorderStroke(1.dp, TvBorder)
    ) {
        val headerHeight = 26f
        val innerPad = 12f
        val rowGap = 6.dp
        val targetRowHeight = if (compactWidth) 42f else 46f
        val listBudgetDp = (availableHeightDp - innerPad * 2f - headerHeight - 8f).coerceAtLeast(targetRowHeight)

        val feedPlan = planTvFeedCount(
            totalItems = match.turns.size,
            availableHeightDp = listBudgetDp,
            rowHeightDp = targetRowHeight,
            rowGapDp = rowGap.value,
            minVisible = 1
        )
        val visibleTurns = if (feedPlan.visibleCount > 0) {
            match.recentTurnsForTv(limit = feedPlan.visibleCount)
        } else {
            emptyList()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPad.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.scrabble_tv_recent_plays),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TvMuted
                )
                if (feedPlan.hiddenCount > 0) {
                    Text(
                        text = stringResource(CoreR.string.cast_tv_earlier_count, feedPlan.hiddenCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvMuted
                    )
                }
            }

            if (visibleTurns.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.scrabble_no_plays_yet),
                        style = MaterialTheme.typography.titleMedium,
                        color = TvMuted
                    )
                }
            } else {
                val fitRowHeight = (
                    (listBudgetDp - (visibleTurns.size - 1) * rowGap.value) / visibleTurns.size
                    ).coerceIn(36f, 54f).dp

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(rowGap)
                ) {
                    visibleTurns.forEach { turn ->
                        val player = playerById[turn.playerId]
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(fitRowHeight),
                            shape = RoundedCornerShape(10.dp),
                            color = TvSurface,
                            border = BorderStroke(1.dp, TvBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = if (compactWidth) 10.dp else 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 8.dp else 10.dp)
                            ) {
                                Text(
                                    text = "#${turn.turnNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TvMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(if (compactWidth) 30.dp else 38.dp)
                                )
                                if (player != null) {
                                    PlayerAvatarBadge(
                                        name = player.name,
                                        colorHex = player.colorHex,
                                        size = if (compactWidth) 24.dp else 28.dp
                                    )
                                    Text(
                                        text = player.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TvText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(0.36f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.weight(0.64f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    when (turn.kind) {
                                        ScrabbleTurnKind.PASS -> {
                                            Text(
                                                text = stringResource(R.string.scrabble_turn_pass),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TvMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        ScrabbleTurnKind.SWAP -> {
                                            Text(
                                                text = stringResource(R.string.scrabble_turn_swap),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TvMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        ScrabbleTurnKind.WORD -> {
                                            if (turn.word.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = TvScrabbleTileBg,
                                                    contentColor = TvScrabbleTileFg
                                                ) {
                                                    Text(
                                                        text = turn.word,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            if (turn.isBingo) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = TvGold.copy(alpha = 0.22f)
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.scrabble_bingo_badge),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = TvGold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = if (turn.kind == ScrabbleTurnKind.WORD) {
                                        formatSignedScore(turn.points)
                                    } else {
                                        "0"
                                    },
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    color = if (turn.points > 0) TvPositive else TvMuted,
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
