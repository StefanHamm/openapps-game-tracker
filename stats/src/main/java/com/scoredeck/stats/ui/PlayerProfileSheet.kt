package com.scoredeck.stats.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.stats.R
import com.scoredeck.stats.analytics.PlayerStatsSummary
import com.scoredeck.stats.ui.components.PlayerScoreSparkline
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerProfileSheet(
    summary: PlayerStatsSummary,
    onOpenMatch: (CompletedMatchRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = Color(summary.colorHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Player Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PlayerAvatarBadge(
                        name = summary.displayName,
                        colorHex = summary.colorHex,
                        size = 54.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = summary.displayName,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MetaPillBadge(text = stringResource(R.string.stats_player_games_short, summary.gamesPlayed))
                            MetaPillBadge(text = stringResource(R.string.stats_player_wins_short, summary.wins))
                            if (summary.currentWinStreak >= 2) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = summary.currentWinStreak.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Recent form badges
                    if (summary.recentForm.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            summary.recentForm.forEach { won ->
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (won) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (won) R.string.stats_form_win else R.string.stats_form_loss
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (won) MaterialTheme.colorScheme.onSecondary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Career KPI Bento Grid (2x3)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileStatTile(
                            label = stringResource(R.string.stats_sort_win_rate),
                            value = stringResource(R.string.stats_win_rate_pct, summary.winRatePercent),
                            accentColor = accent,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = stringResource(
                                if (summary.tracksLife) R.string.stats_sort_best_life else R.string.stats_sort_best
                            ),
                            value = if (summary.tracksLife) {
                                stringResource(R.string.stats_life_value, summary.bestFinalScore)
                            } else {
                                summary.bestFinalScore.toString()
                            },
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = stringResource(
                                if (summary.tracksLife) R.string.stats_kpi_best_life_gain else R.string.stats_kpi_best_round
                            ),
                            value = formatSigned(summary.bestSingleRound),
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileStatTile(
                            label = stringResource(
                                if (summary.tracksLife) R.string.stats_profile_avg_life else R.string.stats_profile_avg_round
                            ),
                            value = String.format("%.1f", summary.avgPointsPerRound),
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = stringResource(R.string.stats_profile_podiums),
                            value = summary.podiums.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            label = stringResource(R.string.stats_profile_best_streak),
                            value = summary.bestWinStreak.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent Score Trend Sparkline
            if (summary.recentScoreTrend.size >= 2) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShowChart,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (summary.tracksLife) R.string.stats_profile_life_trend else R.string.stats_profile_score_trend
                                    ),
                                    style = MaterialTheme.typography.titleSmallEmphasized
                                )
                            }
                            PlayerScoreSparkline(
                                scores = summary.recentScoreTrend,
                                accentColor = accent
                            )
                        }
                    }
                }
            }

            // Performance by Game (especially useful in Hub with multiple games)
            if (summary.perGameStats.size > 1) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.stats_profile_by_game),
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                        summary.perGameStats.forEach { pg ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pg.gameTitle,
                                            style = MaterialTheme.typography.titleSmallEmphasized
                                        )
                                        Text(
                                            text = "${stringResource(R.string.stats_player_games_short, pg.gamesPlayed)} • ${stringResource(R.string.stats_player_wins_short, pg.wins)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    MetaPillBadge(text = stringResource(R.string.stats_win_rate_pct, pg.winRatePercent))
                                    MetaPillBadge(
                                        text = stringResource(
                                            if (pg.tracksLife) R.string.stats_player_best_life_short else R.string.stats_player_best_short,
                                            pg.bestScore
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Match History for this player
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.stats_profile_recent_games),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                    summary.matches.take(15).forEach { match ->
                        val matchingPlayer = match.players.firstOrNull {
                            it.name.trim().equals(summary.displayName.trim(), ignoreCase = true)
                        }
                        val won = matchingPlayer?.id in match.winnerIds
                        val scoreText = formatMatchTotal(
                            match,
                            matchingPlayer?.let { match.finalScores[it.id] } ?: 0
                        )
                        val dateText = remember(match.completedAtEpochMs) {
                            DateFormat.getDateInstance(DateFormat.MEDIUM)
                                .format(Date(match.completedAtEpochMs))
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenMatch(match) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (won) 1.2.dp else 1.dp,
                                color = if (won) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (won) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.width(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${match.gameTitle} • ${match.groupName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$dateText • ${stringResource(R.string.stats_match_rounds_count, match.roundCount.coerceAtLeast(1))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = scoreText,
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = if (won) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                PrimaryPillButton(
                    text = stringResource(CoreR.string.action_close),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProfileStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
