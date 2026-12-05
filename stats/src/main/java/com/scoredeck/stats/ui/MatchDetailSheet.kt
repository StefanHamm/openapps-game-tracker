package com.scoredeck.stats.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.stats.R
import com.scoredeck.stats.analytics.ComputedMatchHighlight
import com.scoredeck.stats.analytics.MatchHighlightKind
import com.scoredeck.stats.analytics.StatsAnalyticsEngine
import com.scoredeck.stats.ui.components.ScoreProgressionLineChart
import java.text.DateFormat
import java.util.Date

private enum class BreakdownMode {
    BY_PLAYERS,
    BY_ROUNDS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun MatchDetailSheet(
    match: CompletedMatchRecord,
    onDeleteMatch: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val analysis = remember(match) { StatsAnalyticsEngine.analyzeMatch(match) }
    var focusedPlayerId by remember(match.id) { mutableStateOf<String?>(null) }
    var breakdownMode by remember(match.id) { mutableStateOf(BreakdownMode.BY_PLAYERS) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val formattedDate = remember(match.completedAtEpochMs) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(match.completedAtEpochMs))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (match.isLive) R.string.stats_match_live_title
                                    else R.string.stats_match_summary_title
                                ),
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${match.gameTitle} • ${match.groupName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (match.isLive) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondary
                            ) {
                                Text(
                                    text = stringResource(R.string.stats_live_badge),
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!match.isLive) {
                            MetaPillBadge(text = formattedDate)
                        }
                        MetaPillBadge(
                            text = stringResource(
                                if (match.tracksLife) R.string.stats_match_turns_count else R.string.stats_match_rounds_count,
                                match.roundCount.coerceAtLeast(1)
                            )
                        )
                        match.targetScore?.let { goal ->
                            MetaPillBadge(text = stringResource(CoreR.string.game_target_badge, goal))
                        }
                        if (analysis.leadChanges > 0) {
                            MetaPillBadge(
                                text = stringResource(
                                    R.string.stats_match_lead_changes,
                                    analysis.leadChanges
                                )
                            )
                        }
                    }
                }
            }

            // Winner / Leader Banner
            val winners = match.winners()
            if (winners.isNotEmpty()) {
                item {
                    val winnerNames = winners.joinToString(", ") { it.name }
                    val headline = when {
                        match.isLive -> stringResource(R.string.stats_match_leader_live, winnerNames)
                        winners.size > 1 -> stringResource(R.string.stats_match_winner_tie, winnerNames)
                        else -> stringResource(R.string.stats_match_winner_single, winnerNames)
                    }
                    val topScore = match.finalScores[winners.first().id] ?: 0

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.largeIncreased,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatMatchTotal(match, topScore),
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            // Score Progression Chart Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(
                                    if (match.tracksLife) R.string.stats_chart_title_life else R.string.stats_chart_title
                                ),
                                style = MaterialTheme.typography.titleMediumEmphasized
                            )
                        }

                        ScoreProgressionLineChart(
                            analysis = analysis,
                            focusedPlayerId = focusedPlayerId,
                            onToggleFocusPlayer = { pid ->
                                focusedPlayerId = if (focusedPlayerId == pid) null else pid
                            }
                        )
                    }
                }
            }

            // Match Highlights / Awards
            if (analysis.highlights.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.stats_highlights_title),
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            analysis.highlights.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { hl ->
                                        HighlightBadgeCard(
                                            highlight = hl,
                                            tracksLife = match.tracksLife,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Score Breakdown (By Players / By Rounds)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            if (match.tracksLife) R.string.stats_breakdown_title_life else R.string.stats_breakdown_title
                        ),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )

                    PillSegmentedControl(
                        options = listOf(
                            BreakdownMode.BY_PLAYERS to stringResource(R.string.stats_breakdown_by_players),
                            BreakdownMode.BY_ROUNDS to stringResource(R.string.stats_breakdown_by_rounds)
                        ),
                        selected = breakdownMode,
                        onSelect = { breakdownMode = it }
                    )

                    when (breakdownMode) {
                        BreakdownMode.BY_PLAYERS -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                analysis.series.forEach { playerSeries ->
                                    val isWinner = playerSeries.player.id in match.winnerIds
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            width = if (isWinner) 1.5.dp else 1.dp,
                                            color = if (isWinner) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                MetaPillBadge(text = "#${playerSeries.finalRank}")
                                                Spacer(modifier = Modifier.width(8.dp))
                                                PlayerAvatarBadge(
                                                    name = playerSeries.player.name,
                                                    colorHex = playerSeries.player.colorHex,
                                                    size = 30.dp
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = playerSeries.player.name,
                                                        style = MaterialTheme.typography.titleSmallEmphasized,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val bestText = formatSigned(playerSeries.bestRoundDelta)
                                                    Text(
                                                        text = stringResource(
                                                            R.string.stats_player_round_meta,
                                                            playerSeries.avgRoundDelta,
                                                            bestText
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = formatMatchTotal(match, playerSeries.finalScore),
                                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                                    color = if (isWinner) {
                                                        MaterialTheme.colorScheme.secondary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            }

                                            if (playerSeries.roundDeltas.isNotEmpty()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    playerSeries.roundDeltas.forEachIndexed { idx, delta ->
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = if (delta == 0) {
                                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                                            } else if (delta > 0) {
                                                                MaterialTheme.colorScheme.secondaryContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.errorContainer
                                                            }
                                                        ) {
                                                            Text(
                                                                text = "${stringResource(
                                                                    if (match.tracksLife) R.string.stats_turn_short else R.string.stats_round_short,
                                                                    idx + 1
                                                                )}: ${formatSigned(delta)}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (delta == 0) {
                                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                                } else if (delta > 0) {
                                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                                } else {
                                                                    MaterialTheme.colorScheme.onErrorContainer
                                                                },
                                                                modifier = Modifier.padding(
                                                                    horizontal = 9.dp,
                                                                    vertical = 4.dp
                                                                )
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

                        BreakdownMode.BY_ROUNDS -> {
                            val sortedRounds = match.rounds.sortedBy { it.roundNumber }
                            val runningTotals = match.players.associate {
                                it.id to (match.openingScores[it.id] ?: 0)
                            }.toMutableMap()
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                sortedRounds.forEach { round ->
                                    match.players.forEach { p ->
                                        runningTotals[p.id] = (runningTotals[p.id] ?: 0) + (round.deltas[p.id] ?: 0)
                                    }
                                    val snapshotTotals = runningTotals.toMap()
                                    val bestInRound = if (match.lowestScoreWins) {
                                        match.players.minOfOrNull { round.deltas[it.id] ?: 0 }
                                    } else {
                                        match.players.maxOfOrNull { round.deltas[it.id] ?: 0 }
                                    }

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    if (match.tracksLife) CoreR.string.game_turn_label else CoreR.string.game_round_label,
                                                    round.roundNumber
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            match.players.forEach { player ->
                                                val delta = round.deltas[player.id] ?: 0
                                                val cumulative = snapshotTotals[player.id] ?: 0
                                                val isRoundTop = delta == bestInRound && (match.lowestScoreWins || delta > 0)
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(player.colorHex))
                                                    )
                                                    Text(
                                                        text = player.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isRoundTop) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Text(
                                                        text = formatSigned(delta),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = when {
                                                            isRoundTop -> MaterialTheme.colorScheme.secondary
                                                            delta < 0 -> MaterialTheme.colorScheme.error
                                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        }
                                                    )
                                                    Text(
                                                        text = "→ $cumulative",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

            // Bottom Actions (Delete if saved + Close)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!match.isLive && onDeleteMatch != null) {
                        OutlinedPillButton(
                            text = stringResource(R.string.stats_delete_match),
                            icon = Icons.Rounded.DeleteOutline,
                            contentColor = MaterialTheme.colorScheme.error,
                            onClick = { showDeleteConfirm = true },
                            height = 48.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PrimaryPillButton(
                        text = stringResource(CoreR.string.action_close),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && onDeleteMatch != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.stats_delete_match_title)) },
            text = { Text(stringResource(R.string.stats_delete_match_body)) },
            confirmButton = {
                PrimaryPillButton(
                    text = stringResource(CoreR.string.groups_delete_button),
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteMatch(match.id)
                        onDismiss()
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(
                        text = stringResource(CoreR.string.action_cancel),
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HighlightBadgeCard(
    highlight: ComputedMatchHighlight,
    tracksLife: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = when (highlight.tone) {
        HighlightTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        HighlightTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        HighlightTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
        HighlightTone.ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
    }
    val contentColor = when (highlight.tone) {
        HighlightTone.PRIMARY -> MaterialTheme.colorScheme.onPrimaryContainer
        HighlightTone.SECONDARY -> MaterialTheme.colorScheme.onSecondaryContainer
        HighlightTone.TERTIARY -> MaterialTheme.colorScheme.onTertiaryContainer
        HighlightTone.ERROR -> MaterialTheme.colorScheme.onErrorContainer
    }
    val icon: ImageVector = when (highlight.kind) {
        MatchHighlightKind.BEST_ROUND -> Icons.Rounded.Star
        MatchHighlightKind.COMEBACK -> Icons.Rounded.TrendingUp
        MatchHighlightKind.START_TO_FINISH -> Icons.Rounded.Flag
        MatchHighlightKind.CLOSE_CALL -> Icons.Rounded.Bolt
        MatchHighlightKind.THRILLER -> Icons.Rounded.ShowChart
        MatchHighlightKind.ROCKET -> Icons.Rounded.RocketLaunch
        MatchHighlightKind.STRONG_FINISH -> Icons.Rounded.EmojiEvents
        MatchHighlightKind.HOT_STREAK -> Icons.Rounded.LocalFireDepartment
        MatchHighlightKind.METRONOME -> Icons.Rounded.Speed
        MatchHighlightKind.CUSTOM -> Icons.Rounded.AutoAwesome
    }
    val title = when (highlight.kind) {
        MatchHighlightKind.BEST_ROUND -> stringResource(
            if (tracksLife) R.string.stats_hl_best_life_title else R.string.stats_hl_best_round_title
        )
        MatchHighlightKind.COMEBACK -> stringResource(R.string.stats_hl_comeback_title)
        MatchHighlightKind.START_TO_FINISH -> stringResource(R.string.stats_hl_start_to_finish_title)
        MatchHighlightKind.CLOSE_CALL -> stringResource(R.string.stats_hl_close_call_title)
        MatchHighlightKind.THRILLER -> stringResource(R.string.stats_hl_thriller_title)
        MatchHighlightKind.ROCKET -> stringResource(R.string.stats_hl_rocket_title)
        MatchHighlightKind.STRONG_FINISH -> stringResource(R.string.stats_hl_strong_finish_title)
        MatchHighlightKind.HOT_STREAK -> stringResource(R.string.stats_hl_hot_streak_title)
        MatchHighlightKind.METRONOME -> stringResource(R.string.stats_hl_metronome_title)
        MatchHighlightKind.CUSTOM -> highlight.customTitle.orEmpty()
    }
    val detail = when (highlight.kind) {
        MatchHighlightKind.BEST_ROUND -> stringResource(
            if (tracksLife) R.string.stats_hl_best_life_detail else R.string.stats_hl_best_round_detail,
            formatSigned(highlight.primaryValue),
            highlight.secondaryValue
        )
        MatchHighlightKind.COMEBACK -> stringResource(
            if (tracksLife) R.string.stats_hl_comeback_life_detail else R.string.stats_hl_comeback_detail,
            highlight.primaryValue,
            highlight.secondaryValue
        )
        MatchHighlightKind.START_TO_FINISH -> stringResource(
            if (tracksLife) R.string.stats_hl_start_to_finish_life_detail else R.string.stats_hl_start_to_finish_detail,
            highlight.primaryValue
        )
        MatchHighlightKind.CLOSE_CALL -> stringResource(
            R.string.stats_hl_close_call_detail,
            highlight.primaryValue
        )
        MatchHighlightKind.THRILLER -> stringResource(
            R.string.stats_hl_thriller_detail,
            highlight.primaryValue
        )
        MatchHighlightKind.ROCKET -> stringResource(
            if (tracksLife) R.string.stats_hl_rocket_life_detail else R.string.stats_hl_rocket_detail,
            highlight.primaryValue,
            highlight.secondaryValue,
            highlight.thirdValue
        )
        MatchHighlightKind.STRONG_FINISH -> stringResource(
            if (tracksLife) R.string.stats_hl_strong_finish_life_detail else R.string.stats_hl_strong_finish_detail,
            highlight.primaryValue
        )
        MatchHighlightKind.HOT_STREAK -> stringResource(
            if (tracksLife) R.string.stats_hl_hot_streak_life_detail else R.string.stats_hl_hot_streak_detail,
            highlight.primaryValue
        )
        MatchHighlightKind.METRONOME -> stringResource(
            R.string.stats_hl_metronome_detail,
            highlight.primaryValue,
            highlight.secondaryValue
        )
        MatchHighlightKind.CUSTOM -> highlight.customDetail.orEmpty()
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!highlight.playerName.isNullOrBlank()) {
                Text(
                    text = highlight.playerName,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun formatMatchTotal(match: CompletedMatchRecord, value: Int): String =
    if (match.tracksLife) stringResource(R.string.stats_life_value, value) else value.toString()

internal fun formatSigned(value: Int): String =
    if (value > 0) "+$value" else value.toString()
