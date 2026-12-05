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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.stats.R
import com.scoredeck.stats.analytics.PlayerSortOption
import com.scoredeck.stats.analytics.PlayerStatsSummary
import com.scoredeck.stats.analytics.StatsAnalyticsEngine
import com.scoredeck.stats.ui.components.WinsDistributionBarChart
import com.scoredeck.stats.viewmodel.StatsSubTab
import com.scoredeck.stats.viewmodel.StatsUiState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatsScreen(
    uiState: StatsUiState,
    liveMatchSnapshot: CompletedMatchRecord?,
    onSelectSubTab: (StatsSubTab) -> Unit,
    onSelectGameFilter: (String?) -> Unit,
    onSelectPlayerFilter: (String?) -> Unit,
    onSelectPlayerSort: (PlayerSortOption) -> Unit,
    onPlayerSearchChange: (String) -> Unit,
    onInspectMatch: (CompletedMatchRecord) -> Unit,
    onInspectPlayer: (String) -> Unit,
    onDeleteMatch: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onGoToGame: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectGroupFilter: (String?) -> Unit = {},
    groupAccentColors: Map<String, Long> = emptyMap()
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    var matchPendingDelete by remember { mutableStateOf<CompletedMatchRecord?>(null) }

    val availableGames = remember(uiState.matches) {
        StatsAnalyticsEngine.availableGames(uiState.matches)
    }

    val availableGroups = remember(uiState.matches) {
        StatsAnalyticsEngine.availableGroups(uiState.matches)
    }

    val scopedMatches = remember(
        uiState.matches,
        uiState.selectedGameIdFilter,
        uiState.selectedGroupKeyFilter
    ) {
        StatsAnalyticsEngine.filterMatches(
            matches = uiState.matches,
            gameId = uiState.selectedGameIdFilter,
            groupKey = uiState.selectedGroupKeyFilter
        )
    }

    val overview = remember(scopedMatches) {
        StatsAnalyticsEngine.computeGlobalOverview(scopedMatches)
    }

    val allPlayers = remember(scopedMatches, uiState.playerSortOption) {
        StatsAnalyticsEngine.computePlayerSummaries(
            matches = scopedMatches,
            sortBy = uiState.playerSortOption
        )
    }

    val filteredPlayers = remember(allPlayers, uiState.playerSearchQuery) {
        val q = uiState.playerSearchQuery.trim()
        if (q.isEmpty()) allPlayers
        else allPlayers.filter { it.displayName.contains(q, ignoreCase = true) }
    }

    val historyMatches = remember(scopedMatches, uiState.selectedPlayerKeyFilter) {
        StatsAnalyticsEngine.filterMatches(
            matches = scopedMatches,
            playerKey = uiState.selectedPlayerKeyFilter
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screen Title Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.stats_title),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.matches.isNotEmpty()) {
                        MetaPillBadge(
                            text = stringResource(R.string.stats_matches_badge, scopedMatches.size)
                        )
                    }
                }
                if (uiState.matches.isNotEmpty()) {
                    OutlinedIconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.size(40.dp),
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.outlinedIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.stats_clear_all),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Live Match Pulse Card (visible across any sub-app whenever a game is running!)
        if (liveMatchSnapshot != null) {
            item {
                LiveMatchPulseCard(
                    liveMatch = liveMatchSnapshot,
                    onInspect = { onInspectMatch(liveMatchSnapshot) }
                )
            }
        }

        // Empty State (when no saved matches yet)
        if (uiState.matches.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.stats_empty_title),
                            style = MaterialTheme.typography.titleLargeEmphasized
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.stats_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        PrimaryPillButton(
                            text = stringResource(R.string.stats_empty_go_play),
                            icon = Icons.Rounded.PlayArrow,
                            onClick = onGoToGame
                        )
                    }
                }
            }
        } else {
            // Sub-tab Segmented Control (Overview / Players / History)
            item {
                PillSegmentedControl(
                    options = listOf(
                        StatsSubTab.OVERVIEW to stringResource(R.string.stats_tab_overview),
                        StatsSubTab.PLAYERS to stringResource(R.string.stats_tab_players),
                        StatsSubTab.HISTORY to stringResource(R.string.stats_tab_history)
                    ),
                    selected = uiState.selectedSubTab,
                    onSelect = onSelectSubTab
                )
            }

            // Cross-game filter pills (shown automatically when history contains > 1 game)
            if (availableGames.size > 1 || uiState.selectedGameIdFilter != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectablePillChip(
                            label = stringResource(R.string.stats_all_games),
                            selected = uiState.selectedGameIdFilter == null,
                            leadingIcon = Icons.Rounded.SportsEsports,
                            onClick = { onSelectGameFilter(null) }
                        )
                        availableGames.forEach { (gameId, gameTitle) ->
                            SelectablePillChip(
                                label = gameTitle,
                                selected = uiState.selectedGameIdFilter == gameId,
                                onClick = { onSelectGameFilter(gameId) }
                            )
                        }
                    }
                }
            }

            // Group filter pills (shown automatically when history contains > 1 group)
            if (availableGroups.size > 1 || uiState.selectedGroupKeyFilter != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectablePillChip(
                            label = stringResource(R.string.stats_all_groups),
                            selected = uiState.selectedGroupKeyFilter == null,
                            leadingIcon = Icons.Rounded.Groups,
                            onClick = { onSelectGroupFilter(null) }
                        )
                        availableGroups.forEach { (groupKey, groupName) ->
                            val accentHex = groupAccentColors[groupKey]
                            SelectablePillChip(
                                label = groupName,
                                selected = uiState.selectedGroupKeyFilter == groupKey,
                                leadingDotColor = accentHex?.let { Color(it) },
                                leadingIcon = if (accentHex == null) Icons.Rounded.Groups else null,
                                onClick = { onSelectGroupFilter(groupKey) }
                            )
                        }
                    }
                }
            }

            when (uiState.selectedSubTab) {
                StatsSubTab.OVERVIEW -> {
                    if (scopedMatches.isEmpty()) {
                        item {
                            EmptyFilterCard(text = stringResource(R.string.stats_no_matching_games))
                        }
                    } else {
                        // 2x2 KPI Bento Grid
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OverviewKpiCard(
                                        icon = Icons.Rounded.SportsEsports,
                                        label = stringResource(R.string.stats_kpi_games),
                                        value = overview.totalMatches.toString(),
                                        subtitle = stringResource(R.string.stats_kpi_players, overview.uniquePlayers),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OverviewKpiCard(
                                        icon = Icons.Rounded.ShowChart,
                                        label = stringResource(R.string.stats_kpi_rounds),
                                        value = overview.totalRounds.toString(),
                                        subtitle = stringResource(R.string.stats_kpi_avg_rounds, overview.avgRoundsPerMatch),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OverviewKpiCard(
                                        icon = Icons.Rounded.EmojiEvents,
                                        label = stringResource(
                                            if (overview.lifeStatsOnly) R.string.stats_kpi_high_life
                                            else R.string.stats_kpi_high_score
                                        ),
                                        value = overview.highestScore?.value?.toString() ?: "—",
                                        subtitle = overview.highestScore?.let {
                                            stringResource(R.string.stats_kpi_record_sub, it.playerName, it.gameTitle)
                                        }.orEmpty(),
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OverviewKpiCard(
                                        icon = Icons.Rounded.Star,
                                        label = stringResource(
                                            if (overview.lifeStatsOnly) R.string.stats_kpi_best_life_gain
                                            else R.string.stats_kpi_best_round
                                        ),
                                        value = overview.bestSingleRound?.let { formatSigned(it.value) } ?: "—",
                                        subtitle = overview.bestSingleRound?.let {
                                            stringResource(R.string.stats_kpi_record_sub, it.playerName, it.gameTitle)
                                        }.orEmpty(),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Wins Distribution Bar Chart
                        if (overview.winDistribution.isNotEmpty()) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.largeIncreased,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Leaderboard,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = stringResource(R.string.stats_section_wins_chart),
                                                style = MaterialTheme.typography.titleMediumEmphasized
                                            )
                                        }

                                        WinsDistributionBarChart(
                                            entries = overview.winDistribution,
                                            onPlayerClick = onInspectPlayer
                                        )
                                    }
                                }
                            }
                        }

                        // Per-Game Breakdown (when > 1 game tracked, e.g. in ScoreDeck Hub)
                        if (overview.gameBreakdowns.size > 1) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.largeIncreased,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.stats_section_games_breakdown),
                                            style = MaterialTheme.typography.titleMediumEmphasized
                                        )
                                        overview.gameBreakdowns.forEach { gb ->
                                            Surface(
                                                onClick = { onSelectGameFilter(gb.gameId) },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = MaterialTheme.shapes.medium,
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = gb.gameTitle,
                                                            style = MaterialTheme.typography.titleSmallEmphasized
                                                        )
                                                        Text(
                                                            text = stringResource(
                                                                if (gb.tracksLife) {
                                                                    R.string.stats_game_breakdown_meta_life
                                                                } else {
                                                                    R.string.stats_game_breakdown_meta
                                                                },
                                                                gb.matchesPlayed,
                                                                gb.totalRounds,
                                                                gb.averageWinningScore.toInt()
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    gb.topWinnerName?.let { topName ->
                                                        MetaPillBadge(
                                                            text = stringResource(
                                                                R.string.stats_game_top_winner,
                                                                topName,
                                                                gb.topWinnerWins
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

                        // Per-Group Breakdown (when > 1 group in current scope)
                        if (overview.groupBreakdowns.size > 1) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.largeIncreased,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.stats_section_groups_breakdown),
                                            style = MaterialTheme.typography.titleMediumEmphasized
                                        )
                                        overview.groupBreakdowns.forEach { gb ->
                                            val accentHex = groupAccentColors[gb.groupKey]
                                            Surface(
                                                onClick = { onSelectGroupFilter(gb.groupKey) },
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
                                                    if (accentHex != null) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(10.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(accentHex))
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = gb.groupName,
                                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = stringResource(
                                                                R.string.stats_group_breakdown_meta,
                                                                gb.matchesPlayed,
                                                                gb.totalRounds,
                                                                gb.uniquePlayers
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    gb.topWinnerName?.let { topName ->
                                                        MetaPillBadge(
                                                            text = stringResource(
                                                                R.string.stats_game_top_winner,
                                                                topName,
                                                                gb.topWinnerWins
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

                        // Recent Matches preview
                        item {
                            Text(
                                text = stringResource(R.string.stats_section_recent_matches),
                                style = MaterialTheme.typography.titleMediumEmphasized
                            )
                        }

                        items(scopedMatches.take(5), key = { "ov_${it.id}" }) { match ->
                            CompletedMatchCard(
                                match = match,
                                onClick = { onInspectMatch(match) },
                                onDeleteClick = { matchPendingDelete = match }
                            )
                        }
                    }
                }

                StatsSubTab.PLAYERS -> {
                    // Search + Sort
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = uiState.playerSearchQuery,
                                onValueChange = onPlayerSearchChange,
                                placeholder = { Text(stringResource(R.string.stats_search_players)) },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                                },
                                trailingIcon = if (uiState.playerSearchQuery.isNotEmpty()) {
                                    {
                                        IconButton(
                                            onClick = { onPlayerSearchChange("") },
                                            shapes = IconButtonDefaults.shapes()
                                        ) {
                                            Icon(imageVector = Icons.Rounded.Close, contentDescription = null)
                                        }
                                    }
                                } else {
                                    null
                                },
                                singleLine = true,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val sortChips = listOf(
                                    PlayerSortOption.MOST_WINS to R.string.stats_sort_wins,
                                    PlayerSortOption.WIN_RATE to R.string.stats_sort_win_rate,
                                    PlayerSortOption.MOST_GAMES to R.string.stats_sort_games,
                                    PlayerSortOption.BEST_SCORE to if (overview.lifeStatsOnly) {
                                        R.string.stats_sort_best_life
                                    } else {
                                        R.string.stats_sort_best
                                    },
                                    PlayerSortOption.NAME to R.string.stats_sort_name
                                )
                                sortChips.forEach { (option, labelRes) ->
                                    SelectablePillChip(
                                        label = stringResource(labelRes),
                                        selected = uiState.playerSortOption == option,
                                        onClick = { onSelectPlayerSort(option) }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredPlayers.isEmpty()) {
                        item {
                            EmptyFilterCard(text = stringResource(R.string.stats_no_matching_players))
                        }
                    } else {
                        itemsIndexed(filteredPlayers, key = { _, p -> p.playerKey }) { index, summary ->
                            PlayerLeaderboardCard(
                                rank = index + 1,
                                summary = summary,
                                onClick = { onInspectPlayer(summary.playerKey) }
                            )
                        }
                    }
                }

                StatsSubTab.HISTORY -> {
                    // Player Filter Row
                    if (allPlayers.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SelectablePillChip(
                                    label = stringResource(R.string.stats_all_players),
                                    selected = uiState.selectedPlayerKeyFilter == null,
                                    onClick = { onSelectPlayerFilter(null) }
                                )
                                allPlayers.forEach { p ->
                                    SelectablePillChip(
                                        label = p.displayName,
                                        selected = uiState.selectedPlayerKeyFilter == p.playerKey,
                                        leadingDotColor = Color(p.colorHex),
                                        onClick = { onSelectPlayerFilter(p.playerKey) }
                                    )
                                }
                            }
                        }
                    }

                    if (historyMatches.isEmpty()) {
                        item {
                            EmptyFilterCard(text = stringResource(R.string.stats_no_matching_games))
                        }
                    } else {
                        items(historyMatches, key = { "hist_${it.id}" }) { match ->
                            CompletedMatchCard(
                                match = match,
                                onClick = { onInspectMatch(match) },
                                onDeleteClick = { matchPendingDelete = match }
                            )
                        }
                    }
                }
            }
        }
    }

    // Confirm Delete Single Match
    matchPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { matchPendingDelete = null },
            title = { Text(stringResource(R.string.stats_delete_match_title)) },
            text = { Text(stringResource(R.string.stats_delete_match_body)) },
            confirmButton = {
                PrimaryPillButton(
                    text = stringResource(CoreR.string.groups_delete_button),
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    onClick = {
                        onDeleteMatch(target.id)
                        matchPendingDelete = null
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { matchPendingDelete = null },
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

    // Confirm Clear All History
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.stats_clear_all_title)) },
            text = { Text(stringResource(R.string.stats_clear_all_body, uiState.matches.size)) },
            confirmButton = {
                PrimaryPillButton(
                    text = stringResource(R.string.stats_clear_all),
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    onClick = {
                        showClearConfirm = false
                        onClearAllHistory()
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirm = false },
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
private fun LiveMatchPulseCard(
    liveMatch: CompletedMatchRecord,
    onInspect: () -> Unit
) {
    val groupName = liveMatch.groupName.trim()
    val gameTitle = liveMatch.gameTitle.trim()
    Surface(
        onClick = onInspect,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (groupName.isNotEmpty() && gameTitle.isNotEmpty()) {
                    Text(
                        text = groupName,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = " - $gameTitle",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = groupName.ifEmpty { gameTitle },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary
            ) {
                Text(
                    text = stringResource(R.string.stats_live_badge),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OverviewKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerLeaderboardCard(
    rank: Int,
    summary: PlayerStatsSummary,
    onClick: () -> Unit
) {
    val isTop = rank == 1
    val accent = Color(summary.colorHex)

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isTop) 1.5.dp else 1.dp,
            color = if (isTop) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isTop) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = if (isTop) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                PlayerAvatarBadge(
                    name = summary.displayName,
                    colorHex = summary.colorHex,
                    size = 38.dp
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = summary.displayName,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        summary.recentForm.forEach { won ->
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (won) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.stats_win_rate_pct, summary.winRatePercent),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = accent
                    )
                    Text(
                        text = stringResource(R.string.stats_player_wins_short, summary.wins),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            LinearWavyProgressIndicator(
                progress = { (summary.winRatePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetaPillBadge(text = stringResource(R.string.stats_player_games_short, summary.gamesPlayed))
                MetaPillBadge(text = stringResource(R.string.stats_player_avg_short, summary.avgFinalScore.toInt()))
                MetaPillBadge(
                    text = stringResource(
                        if (summary.tracksLife) R.string.stats_player_best_life_short else R.string.stats_player_best_short,
                        summary.bestFinalScore
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CompletedMatchCard(
    match: CompletedMatchRecord,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val ranked = remember(match) { match.rankedPlayers() }
    val winners = remember(match) { match.winners() }
    val dateLabel = remember(match.completedAtEpochMs) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(match.completedAtEpochMs))
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = match.gameTitle,
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = match.groupName,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDeleteClick,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.stats_delete_match),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (winners.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = winners.joinToString(", ") { it.name },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatMatchTotal(match, match.finalScores[winners.first().id] ?: 0),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Ranked Players Score Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ranked.forEachIndexed { idx, player ->
                    val score = match.finalScores[player.id] ?: 0
                    val place = match.placementRanks[player.id] ?: (idx + 1)
                    val isWinner = player.id in match.winnerIds
                    Surface(
                        shape = CircleShape,
                        color = if (isWinner) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(player.colorHex))
                            )
                            Text(
                                text = "#$place ${player.name}: ${formatMatchTotal(match, score)}",
                                style = if (isWinner) {
                                    MaterialTheme.typography.labelSmallEmphasized
                                } else {
                                    MaterialTheme.typography.labelSmall
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$dateLabel • ${stringResource(
                        if (match.tracksLife) R.string.stats_match_turns_count else R.string.stats_match_rounds_count,
                        match.roundCount.coerceAtLeast(1)
                    )}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyFilterCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
