package com.scoredeck.games.sushigo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.LiveStatsChip
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

@Composable
fun SushiGoScreen(
    match: SushiGoMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup) -> Unit,
    onAdjustCard: (String, SushiGoCardType, Int) -> Unit,
    onClearPlayerRound: (String) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit = {},
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)? = null,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)? = null
) {
    if (match == null) {
        SushiGoLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        SushiGoLiveView(
            match = match,
            syncState = syncState,
            onAdjustCard = onAdjustCard,
            onClearPlayerRound = onClearPlayerRound,
            onPreviousRound = onPreviousRound,
            onNextRound = onNextRound,
            onRematch = onRematch,
            onSaveAndEndMatch = onSaveAndEndMatch,
            onEndMatch = onEndMatch,
            onOpenLiveStats = onOpenLiveStats,
            onOpenLocalSync = onOpenLocalSync
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var guideExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(groups) {
        if (groups.none { it.id == selectedGroupId }) {
            selectedGroupId = groups.firstOrNull()?.id
        }
    }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.sushigo_all_games),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onSwitchGame,
                    height = 38.dp
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.sushigo_launcher_title),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaPillBadge(
                        text = stringResource(
                            CoreR.string.game_player_range_badge,
                            SushiGoController.MIN_PLAYERS,
                            SushiGoController.MAX_PLAYERS
                        )
                    )
                    MetaPillBadge(text = stringResource(R.string.sushigo_rounds_badge))
                }
            }
        }

        // Select Group Card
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
                    Text(
                        text = stringResource(CoreR.string.game_choose_group),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (groups.isEmpty()) {
                        Text(
                            text = stringResource(CoreR.string.game_no_groups_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TonalPillButton(
                            text = stringResource(CoreR.string.game_go_to_groups),
                            icon = Icons.Rounded.Groups,
                            onClick = onGoToGroups
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groups.forEach { group ->
                                SelectablePillChip(
                                    label = "${group.name} (${group.players.size})",
                                    selected = selectedGroupId == group.id,
                                    leadingDotColor = Color(group.accentColorHex),
                                    onClick = { selectedGroupId = group.id }
                                )
                            }
                        }

                        selectedGroup?.let { grp ->
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                grp.players.forEach { player ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                start = 4.dp,
                                                end = 10.dp,
                                                top = 3.dp,
                                                bottom = 3.dp
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            PlayerAvatarBadge(
                                                name = player.name,
                                                colorHex = player.colorHex,
                                                size = 20.dp
                                            )
                                            Text(
                                                text = player.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            val dealCount = SushiGoScoring.cardsPerRound(grp.players.size)
                            if (dealCount != null) {
                                Text(
                                    text = stringResource(
                                        R.string.sushigo_deal_hint,
                                        grp.players.size,
                                        dealCount
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.sushigo_player_count_note,
                                        grp.players.size
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            PrimaryPillButton(
                text = stringResource(CoreR.string.game_start_button),
                icon = Icons.Rounded.PlayArrow,
                enabled = selectedGroup != null,
                onClick = {
                    selectedGroup?.let { grp -> onStartMatch(grp) }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Collapsible Scoring Quick Guide Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { guideExpanded = !guideExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sushigo_guide_title),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (guideExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    AnimatedVisibility(visible = guideExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GuideLine(text = stringResource(R.string.sushigo_guide_maki))
                            GuideLine(text = stringResource(R.string.sushigo_guide_tempura))
                            GuideLine(text = stringResource(R.string.sushigo_guide_sashimi))
                            GuideLine(text = stringResource(R.string.sushigo_guide_dumplings))
                            GuideLine(text = stringResource(R.string.sushigo_guide_nigiri))
                            GuideLine(text = stringResource(R.string.sushigo_guide_pudding))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideLine(text: String) {
    Text(
        text = "• $text",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoLiveView(
    match: SushiGoMatch,
    syncState: LocalSyncUiState,
    onAdjustCard: (String, SushiGoCardType, Int) -> Unit,
    onClearPlayerRound: (String) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit
) {
    var showEndConfirm by remember { mutableStateOf(false) }
    var showIncompleteRound by remember { mutableStateOf(false) }
    var showDiscardRound by remember { mutableStateOf(false) }
    var historyExpanded by remember { mutableStateOf(false) }
    var expandedPlayerId by remember(match.round, match.isFinished) {
        mutableStateOf(if (match.isFinished) null else match.players.firstOrNull()?.id)
    }

    val canEdit = syncState.canEditScores
    val makiBonuses = remember(match.currentEntries, match.players) { match.currentMakiBonuses() }
    val puddingTotals = remember(match.history, match.currentEntries, match.isFinished) {
        match.puddingTotalsMap()
    }
    val puddingBonuses = remember(match.history, match.currentEntries, match.isFinished, match.round) {
        match.puddingBonuses()
    }
    val leaders = remember(match.previousScores, match.currentEntries, match.history, match.isFinished, match.round) {
        match.leaderIds()
    }
    val winners = remember(match.isFinished, match.previousScores, match.history, match.players) {
        match.winners()
    }
    val displayPlayers = remember(match.isFinished, match.players, match.previousScores, match.currentEntries, match.history) {
        if (match.isFinished) match.rankedPlayers() else match.players
    }
    val cardsDealt = SushiGoScoring.cardsPerRound(match.players.size)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Local Sync Status Banner
        if (syncState.isHost || syncState.isGuest) {
            item {
                val bannerText = when {
                    syncState.isHost -> stringResource(
                        CoreR.string.sync_banner_hosting,
                        syncState.connectedPeers.size
                    )

                    syncState.isGuestViewOnly -> stringResource(
                        CoreR.string.sync_banner_view_only,
                        syncState.hostName.orEmpty()
                    )

                    else -> stringResource(
                        CoreR.string.sync_banner_collab,
                        syncState.hostName.orEmpty()
                    )
                }
                val containerColor = when {
                    syncState.isHost -> MaterialTheme.colorScheme.primaryContainer
                    syncState.isGuestViewOnly -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
                val contentColor = when {
                    syncState.isHost -> MaterialTheme.colorScheme.onPrimaryContainer
                    syncState.isGuestViewOnly -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
                Surface(
                    onClick = onOpenLocalSync,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    color = containerColor,
                    contentColor = contentColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (syncState.isGuestViewOnly) {
                                Icons.Rounded.Visibility
                            } else {
                                Icons.Rounded.WifiTethering
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(CoreR.string.sync_banner_manage),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Match Header Card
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.sushigo_game_title),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = match.groupName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onOpenLiveStats != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            LiveStatsChip(onClick = onOpenLiveStats)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (match.isFinished) {
                                    stringResource(R.string.sushigo_final_badge)
                                } else {
                                    stringResource(
                                        R.string.sushigo_round_of_total,
                                        match.round,
                                        match.totalRounds
                                    )
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        if (!match.isFinished && cardsDealt != null) {
                            MetaPillBadge(
                                text = stringResource(R.string.sushigo_cards_badge, cardsDealt)
                            )
                        }
                    }

                    // Live Maki & Pudding Summary Strip (only shown when active bonuses or puddings exist)
                    if (!match.isFinished) {
                        SushiGoStandingStrip(
                            match = match,
                            makiBonuses = makiBonuses,
                            puddingTotals = puddingTotals,
                            puddingBonuses = puddingBonuses
                        )
                    }

                    // Round Navigation Actions
                    if (!match.isFinished && canEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedPillButton(
                                text = stringResource(CoreR.string.game_previous_round),
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                enabled = match.canGoToPreviousRound,
                                onClick = {
                                    if (match.hasInProgressEntries) {
                                        showDiscardRound = true
                                    } else {
                                        onPreviousRound()
                                    }
                                },
                                height = 50.dp,
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryPillButton(
                                text = if (match.isFinalRound) {
                                    stringResource(R.string.sushigo_finish_game)
                                } else {
                                    stringResource(CoreR.string.game_next_round)
                                },
                                icon = if (match.isFinalRound) {
                                    Icons.Rounded.EmojiEvents
                                } else {
                                    Icons.AutoMirrored.Rounded.ArrowForward
                                },
                                onClick = {
                                    if (match.playersMissingRoundEntry().isNotEmpty()) {
                                        showIncompleteRound = true
                                    } else {
                                        onNextRound()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Winner Banner Card (when finished)
        if (match.isFinished && winners.isNotEmpty()) {
            item {
                val winnerNames = winners.joinToString(" & ") { it.name }
                val winningScore = match.totalScore(winners.first().id)
                val wonByTiebreak = match.wonByPuddingTiebreaker()
                val winningPuddings = match.totalPuddings(winners.first().id)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (winners.size > 1) {
                                        stringResource(R.string.sushigo_winner_tie_title, winnerNames)
                                    } else {
                                        stringResource(CoreR.string.game_winner_title, winnerNames)
                                    },
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = stringResource(
                                        R.string.sushigo_winner_subtitle,
                                        winningScore,
                                        match.totalRounds
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                                if (wonByTiebreak) {
                                    Text(
                                        text = stringResource(
                                            R.string.sushigo_winner_pudding_tiebreak,
                                            winningPuddings
                                        ),
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        if (!syncState.isGuest) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PrimaryPillButton(
                                    text = stringResource(CoreR.string.game_finish_save),
                                    icon = Icons.Rounded.Save,
                                    onClick = onSaveAndEndMatch,
                                    modifier = Modifier.weight(1f)
                                )
                                TonalPillButton(
                                    text = stringResource(CoreR.string.game_reset_scores),
                                    icon = Icons.Rounded.Replay,
                                    onClick = onRematch,
                                    height = 50.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (match.canGoToPreviousRound) {
                                OutlinedPillButton(
                                    text = stringResource(CoreR.string.game_previous_round),
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    onClick = onPreviousRound,
                                    height = 40.dp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Player Cards
        items(displayPlayers, key = { it.id }) { player ->
            val entry = match.entryOf(player.id)
            val makiBonus = makiBonuses[player.id] ?: 0
            val roundScore = match.currentRoundScore(player.id)
            val totalPuddings = puddingTotals[player.id] ?: 0
            val appliedPudding = match.appliedPuddingBonus(player.id)
            val isExpanded = !match.isFinished && expandedPlayerId == player.id

            SushiGoPlayerCard(
                rank = match.rankOf(player.id),
                player = player,
                isFinished = match.isFinished,
                isFinalRound = match.isFinalRound,
                totalScore = match.totalScore(player.id),
                roundScore = roundScore,
                makiBonus = makiBonus,
                totalPuddings = totalPuddings,
                appliedPuddingBonus = appliedPudding,
                entry = entry,
                isLeader = player.id in leaders,
                isExpanded = isExpanded,
                canEdit = canEdit && !match.isFinished,
                onToggleExpanded = {
                    if (!match.isFinished) {
                        expandedPlayerId = if (expandedPlayerId == player.id) null else player.id
                    }
                },
                onAdjustCard = { type, delta -> onAdjustCard(player.id, type, delta) },
                onClearRound = { onClearPlayerRound(player.id) }
            )
        }

        // Collapsible Round History Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(CoreR.string.game_history_title)} (${match.history.size})",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TonalPillButton(
                            text = if (historyExpanded) {
                                stringResource(CoreR.string.action_close)
                            } else {
                                "${match.history.size}"
                            },
                            icon = if (historyExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            onClick = { historyExpanded = !historyExpanded },
                            height = 36.dp,
                            horizontalPadding = 12.dp
                        )
                    }

                    AnimatedVisibility(visible = historyExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (match.history.isEmpty()) {
                                Text(
                                    text = stringResource(CoreR.string.game_history_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                match.history.sortedBy { it.roundNumber }.forEach { rec ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = stringResource(CoreR.string.game_round_label, rec.roundNumber),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        match.players.forEach { p ->
                                            val delta = rec.roundDeltas[p.id] ?: 0
                                            val maki = rec.makiBonuses[p.id] ?: 0
                                            val pud = rec.entries[p.id]?.puddings ?: 0
                                            val extra = buildList {
                                                if (maki > 0) add("M+$maki")
                                                if (pud > 0) add("P×$pud")
                                            }.joinToString(" ")
                                            val label = if (extra.isNotEmpty()) {
                                                "${p.name}: ${formatSignedPoints(delta)} ($extra)"
                                            } else {
                                                "${p.name}: ${formatSignedPoints(delta)}"
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (match.isFinished) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = stringResource(R.string.sushigo_history_pudding_title),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        maxLines = 1
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        match.players.forEach { p ->
                                            val count = puddingTotals[p.id] ?: 0
                                            val bonus = puddingBonuses[p.id] ?: 0
                                            val bg = when {
                                                bonus > 0 -> MaterialTheme.colorScheme.secondaryContainer
                                                bonus < 0 -> MaterialTheme.colorScheme.errorContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            }
                                            val fg = when {
                                                bonus > 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                                                bonus < 0 -> MaterialTheme.colorScheme.onErrorContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Surface(shape = CircleShape, color = bg) {
                                                Text(
                                                    text = "${p.name}: ×$count (${formatSignedPoints(bonus)})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = fg,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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

        // Bottom Controls
        if (!syncState.isGuest) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedPillButton(
                        text = stringResource(CoreR.string.game_reset_scores),
                        icon = Icons.Rounded.Replay,
                        onClick = onRematch,
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedPillButton(
                        text = stringResource(CoreR.string.game_end),
                        icon = Icons.Rounded.Stop,
                        contentColor = MaterialTheme.colorScheme.error,
                        onClick = { showEndConfirm = true },
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showIncompleteRound) {
        val names = match.playersMissingRoundEntry().joinToString(", ") { it.name }
        ScoreGuardDialog(
            title = stringResource(CoreR.string.game_incomplete_round_title),
            body = stringResource(CoreR.string.game_incomplete_round_body, names),
            confirmLabel = stringResource(CoreR.string.game_incomplete_round_continue),
            onConfirm = {
                showIncompleteRound = false
                onNextRound()
            },
            onDismiss = { showIncompleteRound = false }
        )
    }

    if (showDiscardRound) {
        ScoreGuardDialog(
            title = stringResource(CoreR.string.game_discard_round_title),
            body = stringResource(CoreR.string.game_discard_round_body),
            confirmLabel = stringResource(CoreR.string.game_discard_round_confirm),
            onConfirm = {
                showDiscardRound = false
                onPreviousRound()
            },
            onDismiss = { showDiscardRound = false }
        )
    }

    if (showEndConfirm) {
        val canSaveStats = match.hasAnyRecordedProgress()
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text(stringResource(CoreR.string.game_end_confirm_title)) },
            text = { Text(stringResource(CoreR.string.game_end_confirm_body)) },
            confirmButton = {
                if (canSaveStats) {
                    PrimaryPillButton(
                        text = stringResource(CoreR.string.game_save_and_end),
                        onClick = {
                            showEndConfirm = false
                            onSaveAndEndMatch()
                        }
                    )
                } else {
                    PrimaryPillButton(
                        text = stringResource(CoreR.string.game_end),
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White,
                        onClick = {
                            showEndConfirm = false
                            onEndMatch()
                        }
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canSaveStats) {
                        TextButton(
                            onClick = {
                                showEndConfirm = false
                                onEndMatch()
                            },
                            shapes = ButtonDefaults.shapes()
                        ) {
                            Text(
                                text = stringResource(CoreR.string.game_discard),
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    TextButton(
                        onClick = { showEndConfirm = false },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(
                            text = stringResource(CoreR.string.action_cancel),
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoStandingStrip(
    match: SushiGoMatch,
    makiBonuses: Map<String, Int>,
    puddingTotals: Map<String, Int>,
    puddingBonuses: Map<String, Int>
) {
    val makiWinners = match.players
        .mapNotNull { p ->
            val bonus = makiBonuses[p.id] ?: 0
            if (bonus > 0) p to bonus else null
        }
        .sortedByDescending { it.second }

    val puddingPlayers = if (match.isFinalRound) {
        match.players
    } else {
        match.players.filter { (puddingTotals[it.id] ?: 0) > 0 }
    }
    val showPuddingRow = match.isFinalRound || puddingPlayers.isNotEmpty()

    if (makiWinners.isEmpty() && !showPuddingRow) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (makiWinners.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.sushigo_maki_strip_label)}:",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    makiWinners.forEach { (player, bonus) ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${player.name} ${formatSignedPoints(bonus)}",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (showPuddingRow) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.sushigo_pudding_strip_label)}:",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    puddingPlayers.forEach { p ->
                        val count = puddingTotals[p.id] ?: 0
                        val bonus = if (match.isFinalRound) (puddingBonuses[p.id] ?: 0) else 0
                        val chipBg = when {
                            bonus > 0 -> MaterialTheme.colorScheme.secondaryContainer
                            bonus < 0 -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        val chipFg = when {
                            bonus > 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                            bonus < 0 -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val suffix = if (match.isFinalRound && bonus != 0) {
                            " (${formatSignedPoints(bonus)})"
                        } else {
                            ""
                        }
                        Surface(shape = CircleShape, color = chipBg) {
                            Text(
                                text = "${p.name} ×$count$suffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = chipFg,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (match.isFinalRound) {
                    Text(
                        text = stringResource(R.string.sushigo_pudding_final_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SushiGoPlayerCard(
    rank: Int,
    player: SushiGoPlayer,
    isFinished: Boolean,
    isFinalRound: Boolean,
    totalScore: Int,
    roundScore: Int,
    makiBonus: Int,
    totalPuddings: Int,
    appliedPuddingBonus: Int,
    entry: SushiGoRoundEntry,
    isLeader: Boolean,
    isExpanded: Boolean,
    canEdit: Boolean,
    onToggleExpanded: () -> Unit,
    onAdjustCard: (SushiGoCardType, Int) -> Unit,
    onClearRound: () -> Unit
) {
    val borderColor = when {
        isLeader -> MaterialTheme.colorScheme.tertiary
        isExpanded -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isLeader || isExpanded) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Player Header Row (tappable to expand/collapse card counter)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isFinished, onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isLeader) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            maxLines = 1,
                            softWrap = false,
                            color = if (isLeader) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                PlayerAvatarBadge(name = player.name, colorHex = player.colorHex, size = 34.dp)
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLeader) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = stringResource(CoreR.string.game_leader_badge),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    val subtitle = when {
                        isFinished -> {
                            val puddingStr = if (appliedPuddingBonus != 0) {
                                "${stringResource(R.string.sushigo_pudding_chip, totalPuddings)} (${formatSignedPoints(appliedPuddingBonus)})"
                            } else {
                                stringResource(R.string.sushigo_pudding_chip, totalPuddings)
                            }
                            puddingStr
                        }

                        entry.isEmpty && makiBonus == 0 -> stringResource(R.string.sushigo_tap_to_score)

                        else -> buildList {
                            add(stringResource(R.string.sushigo_round_pts_label, formatSignedPoints(roundScore)))
                            if (makiBonus > 0) {
                                add(stringResource(R.string.sushigo_maki_bonus_chip, formatSignedPoints(makiBonus)))
                            }
                            if (isFinalRound && appliedPuddingBonus != 0) {
                                add(
                                    stringResource(
                                        R.string.sushigo_pudding_bonus_chip,
                                        formatSignedPoints(appliedPuddingBonus)
                                    )
                                )
                            } else if (totalPuddings > 0) {
                                add(stringResource(R.string.sushigo_pudding_chip, totalPuddings))
                            }
                        }.joinToString(" • ")
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = totalScore.toString(),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = if (isLeader) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (!isFinished) {
                        Icon(
                            imageVector = if (isExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Compact summary pills when collapsed and has cards
            if (!isFinished && !isExpanded && (!entry.isEmpty || totalPuddings > 0)) {
                CollapsedEntryChips(
                    entry = entry,
                    makiBonus = makiBonus,
                    totalPuddings = totalPuddings
                )
            }

            // Expanded Card Counter Pad
            AnimatedVisibility(visible = isExpanded) {
                var wasabiMode by remember(player.id) { mutableStateOf(false) }
                val plainNigiriCount = entry.eggNigiri + entry.salmonNigiri + entry.squidNigiri
                val wasabiNigiriCount = entry.wasabiEgg + entry.wasabiSalmon + entry.wasabiSquid
                val rowDividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Section 1: Rolls & Sets
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_section_sets))
                        StepperGroupCard {
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_maki),
                                sublabel = if (makiBonus > 0) {
                                    formatSignedPoints(makiBonus)
                                } else {
                                    stringResource(R.string.sushigo_hint_maki)
                                },
                                highlightSublabel = makiBonus > 0,
                                count = entry.makiIcons,
                                enabled = canEdit,
                                onDecrement = { onAdjustCard(SushiGoCardType.MAKI, -1) },
                                onIncrement = { onAdjustCard(SushiGoCardType.MAKI, 1) }
                            )
                            HorizontalDivider(color = rowDividerColor)
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_tempura),
                                sublabel = if (entry.tempuraPoints > 0) {
                                    formatSignedPoints(entry.tempuraPoints)
                                } else {
                                    stringResource(R.string.sushigo_hint_tempura)
                                },
                                highlightSublabel = entry.tempuraPoints > 0,
                                count = entry.tempura,
                                enabled = canEdit,
                                onDecrement = { onAdjustCard(SushiGoCardType.TEMPURA, -1) },
                                onIncrement = { onAdjustCard(SushiGoCardType.TEMPURA, 1) }
                            )
                            HorizontalDivider(color = rowDividerColor)
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_sashimi),
                                sublabel = if (entry.sashimiPoints > 0) {
                                    formatSignedPoints(entry.sashimiPoints)
                                } else {
                                    stringResource(R.string.sushigo_hint_sashimi)
                                },
                                highlightSublabel = entry.sashimiPoints > 0,
                                count = entry.sashimi,
                                enabled = canEdit,
                                onDecrement = { onAdjustCard(SushiGoCardType.SASHIMI, -1) },
                                onIncrement = { onAdjustCard(SushiGoCardType.SASHIMI, 1) }
                            )
                            HorizontalDivider(color = rowDividerColor)
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_dumplings),
                                sublabel = if (entry.dumplingPoints > 0) {
                                    formatSignedPoints(entry.dumplingPoints)
                                } else {
                                    stringResource(R.string.sushigo_hint_dumplings)
                                },
                                highlightSublabel = entry.dumplingPoints > 0,
                                count = entry.dumplings,
                                enabled = canEdit,
                                onDecrement = { onAdjustCard(SushiGoCardType.DUMPLING, -1) },
                                onIncrement = { onAdjustCard(SushiGoCardType.DUMPLING, 1) }
                            )
                        }
                    }

                    // Section 2: Nigiri (Plain / Wasabi ×3 switch)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_section_nigiri))
                        val plainLabel = stringResource(R.string.sushigo_nigiri_plain).let { base ->
                            if (plainNigiriCount > 0) "$base ($plainNigiriCount)" else base
                        }
                        val wasabiLabel = stringResource(R.string.sushigo_nigiri_wasabi).let { base ->
                            if (wasabiNigiriCount > 0) "$base ($wasabiNigiriCount)" else base
                        }
                        PillSegmentedControl(
                            options = listOf(
                                false to plainLabel,
                                true to wasabiLabel
                            ),
                            selected = wasabiMode,
                            onSelect = { wasabiMode = it }
                        )

                        val eggType = if (wasabiMode) SushiGoCardType.WASABI_EGG else SushiGoCardType.EGG_NIGIRI
                        val salmonType = if (wasabiMode) SushiGoCardType.WASABI_SALMON else SushiGoCardType.SALMON_NIGIRI
                        val squidType = if (wasabiMode) SushiGoCardType.WASABI_SQUID else SushiGoCardType.SQUID_NIGIRI
                        val eggCount = entry.countOf(eggType)
                        val salmonCount = entry.countOf(salmonType)
                        val squidCount = entry.countOf(squidType)
                        val eggPts = if (wasabiMode) 3 else 1
                        val salmonPts = if (wasabiMode) 6 else 2
                        val squidPts = if (wasabiMode) 9 else 3

                        StepperGroupCard(accentSecondary = wasabiMode) {
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_egg),
                                sublabel = nigiriSublabel(eggCount, eggPts),
                                highlightSublabel = eggCount > 0,
                                count = eggCount,
                                enabled = canEdit,
                                useSecondaryAccent = wasabiMode,
                                onDecrement = { onAdjustCard(eggType, -1) },
                                onIncrement = { onAdjustCard(eggType, 1) }
                            )
                            HorizontalDivider(color = rowDividerColor)
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_salmon),
                                sublabel = nigiriSublabel(salmonCount, salmonPts),
                                highlightSublabel = salmonCount > 0,
                                count = salmonCount,
                                enabled = canEdit,
                                useSecondaryAccent = wasabiMode,
                                onDecrement = { onAdjustCard(salmonType, -1) },
                                onIncrement = { onAdjustCard(salmonType, 1) }
                            )
                            HorizontalDivider(color = rowDividerColor)
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_squid),
                                sublabel = nigiriSublabel(squidCount, squidPts),
                                highlightSublabel = squidCount > 0,
                                count = squidCount,
                                enabled = canEdit,
                                useSecondaryAccent = wasabiMode,
                                onDecrement = { onAdjustCard(squidType, -1) },
                                onIncrement = { onAdjustCard(squidType, 1) }
                            )
                        }
                    }

                    // Section 3: Dessert (Pudding) — stable full-width row; Clear Round lives in footer below
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(text = stringResource(R.string.sushigo_section_dessert))
                        val puddingSublabel = buildString {
                            append(stringResource(R.string.sushigo_pudding_total_hint, totalPuddings))
                            if (isFinalRound && appliedPuddingBonus != 0) {
                                append(" • ")
                                append(formatSignedPoints(appliedPuddingBonus))
                            }
                        }
                        StepperGroupCard {
                            CardStepperRow(
                                label = stringResource(R.string.sushigo_card_pudding),
                                sublabel = puddingSublabel,
                                highlightSublabel = isFinalRound && appliedPuddingBonus > 0,
                                errorSublabel = isFinalRound && appliedPuddingBonus < 0,
                                count = entry.puddings,
                                enabled = canEdit,
                                onDecrement = { onAdjustCard(SushiGoCardType.PUDDING, -1) },
                                onIncrement = { onAdjustCard(SushiGoCardType.PUDDING, 1) }
                            )
                        }
                    }

                    // Dedicated Footer Action Bar (never shifts any stepper buttons above)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canEdit) {
                            OutlinedPillButton(
                                text = stringResource(R.string.sushigo_clear_round),
                                icon = Icons.Rounded.DeleteSweep,
                                enabled = !entry.isEmpty,
                                onClick = onClearRound,
                                height = 36.dp,
                                horizontalPadding = 12.dp
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = CircleShape,
                            color = if (roundScore > 0) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.sushigo_round_pts_label,
                                    formatSignedPoints(roundScore)
                                ),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = if (roundScore > 0) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsedEntryChips(
    entry: SushiGoRoundEntry,
    makiBonus: Int,
    totalPuddings: Int
) {
    val chips = buildList {
        if (entry.makiIcons > 0) {
            val bonusSuffix = if (makiBonus > 0) " (${formatSignedPoints(makiBonus)})" else ""
            add("${stringResource(R.string.sushigo_maki_strip_label)} ${entry.makiIcons}$bonusSuffix")
        }
        if (entry.tempura > 0) {
            add("${stringResource(R.string.sushigo_card_tempura)} ×${entry.tempura} (${formatSignedPoints(entry.tempuraPoints)})")
        }
        if (entry.sashimi > 0) {
            add("${stringResource(R.string.sushigo_card_sashimi)} ×${entry.sashimi} (${formatSignedPoints(entry.sashimiPoints)})")
        }
        if (entry.dumplings > 0) {
            add("${stringResource(R.string.sushigo_card_dumplings)} ×${entry.dumplings} (${formatSignedPoints(entry.dumplingPoints)})")
        }
        if (entry.nigiriPoints > 0) {
            add("${stringResource(R.string.sushigo_section_nigiri)} ${formatSignedPoints(entry.nigiriPoints)}")
        }
        if (totalPuddings > 0) {
            add(stringResource(R.string.sushigo_pudding_chip, totalPuddings))
        }
    }
    if (chips.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        chips.forEach { label ->
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMediumEmphasized,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun nigiriSublabel(count: Int, pointsPerCard: Int): String {
    val totalPts = count * pointsPerCard
    return when {
        totalPts > 0 -> formatSignedPoints(totalPts)
        pointsPerCard == 1 -> stringResource(R.string.sushigo_hint_pts, pointsPerCard)
        else -> stringResource(R.string.sushigo_hint_pts_plural, pointsPerCard)
    }
}

@Composable
private fun StepperGroupCard(
    modifier: Modifier = Modifier,
    accentSecondary: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (accentSecondary) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CardStepperRow(
    label: String,
    sublabel: String,
    count: Int,
    enabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    highlightSublabel: Boolean = false,
    errorSublabel: Boolean = false,
    useSecondaryAccent: Boolean = false
) {
    val active = count > 0
    val rowTint = when {
        !active -> Color.Transparent
        useSecondaryAccent -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    }
    val subColor = when {
        errorSublabel -> MaterialTheme.colorScheme.error
        highlightSublabel -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val countColor = when {
        !active -> MaterialTheme.colorScheme.onSurfaceVariant
        useSecondaryAccent -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowTint)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StepperMiniButton(
                icon = Icons.Rounded.Remove,
                enabled = enabled && count > 0,
                onClick = onDecrement
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = countColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 26.dp)
            )
            StepperMiniButton(
                icon = Icons.Rounded.Add,
                enabled = enabled,
                onClick = onIncrement
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepperMiniButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    sizeDp: Int = 32
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(sizeDp.dp),
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun formatSignedPoints(points: Int): String =
    if (points > 0) "+$points" else points.toString()
