package com.scoredeck.games.spynet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.LiveStatsChip
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpyNetScreen(
    match: SpyNetMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, Int?) -> Unit,
    onAddPoints: (String, Int) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    if (match == null) {
        var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
        var targetScore by remember { mutableStateOf<Int?>(SpyNetController.DEFAULT_TARGET_SCORE) }

        LaunchedEffect(groups) {
            if (groups.none { it.id == selectedGroupId }) {
                selectedGroupId = groups.firstOrNull()?.id
            }
        }
        val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (onSwitchGame != null) {
                item {
                    OutlinedPillButton(
                        text = stringResource(R.string.spynet_all_games),
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onSwitchGame,
                        height = 38.dp
                    )
                }
            }

            item {
                Column {
                    Text(
                        text = stringResource(R.string.spynet_launcher_title),
                        style = MaterialTheme.typography.headlineMediumEmphasized
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.spynet_launcher_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(CoreR.string.game_choose_group),
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                        if (groups.isEmpty()) {
                            Text(
                                text = stringResource(CoreR.string.game_no_groups_hint),
                                style = MaterialTheme.typography.bodyMedium,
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
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(CoreR.string.game_target_score),
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(50, 100, 150, 200, null).forEach { goal ->
                                SelectablePillChip(
                                    label = goal?.toString() ?: stringResource(CoreR.string.game_target_none),
                                    selected = targetScore == goal,
                                    onClick = { targetScore = goal }
                                )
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
                    onClick = { selectedGroup?.let { onStartMatch(it, targetScore) } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }

    val canEdit = syncState.canEditScores
    val ranked = remember(match) { match.rankedPlayers() }
    val leaderId = remember(match) { match.leaderId() }
    var showEndConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (syncState.isHost || syncState.isGuest) {
            item {
                val text = when {
                    syncState.isHost -> stringResource(CoreR.string.sync_banner_hosting, syncState.connectedPeers.size)
                    syncState.isGuestViewOnly -> stringResource(CoreR.string.sync_banner_view_only, syncState.hostName.orEmpty())
                    else -> stringResource(CoreR.string.sync_banner_collab, syncState.hostName.orEmpty())
                }
                Surface(
                    onClick = onOpenLocalSync,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = if (syncState.isGuestViewOnly) Icons.Rounded.Visibility else Icons.Rounded.WifiTethering,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.spynet_game_title),
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = match.groupName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (onOpenLiveStats != null) {
                            LiveStatsChip(onClick = onOpenLiveStats)
                        }
                    }

                    MetaPillBadge(text = stringResource(CoreR.string.game_round_label, match.round))

                    if (canEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TonalPillButton(
                                text = stringResource(CoreR.string.game_previous_round),
                                icon = Icons.Rounded.FastRewind,
                                enabled = match.canGoToPreviousRound,
                                onClick = onPreviousRound,
                                height = 50.dp,
                                horizontalPadding = 12.dp,
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryPillButton(
                                text = stringResource(CoreR.string.game_next_round),
                                icon = Icons.Rounded.FastForward,
                                onClick = onNextRound,
                                horizontalPadding = 14.dp,
                                modifier = Modifier.weight(1.25f)
                            )
                        }
                    }
                }
            }
        }

        itemsIndexed(ranked, key = { _, p -> p.id }) { index, player ->
            val score = match.scores[player.id] ?: 0
            val delta = match.roundDeltas[player.id] ?: 0
            val isLeader = player.id == leaderId

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (isLeader) 1.5.dp else 1.dp,
                    if (isLeader) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetaPillBadge(text = "#${index + 1}")
                        Spacer(modifier = Modifier.width(10.dp))
                        PlayerAvatarBadge(name = player.name, colorHex = player.colorHex)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = player.name, style = MaterialTheme.typography.titleMediumEmphasized)
                            val deltaText = if (delta >= 0) "+$delta" else "$delta"
                            Text(
                                text = stringResource(CoreR.string.game_round_delta, deltaText),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = score.toString(),
                            style = MaterialTheme.typography.displaySmallEmphasized
                        )
                    }

                    if (canEdit) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedPillButton(text = "-10", onClick = { onAddPoints(player.id, -10) }, height = 38.dp)
                            OutlinedPillButton(text = "-5", onClick = { onAddPoints(player.id, -5) }, height = 38.dp)
                            OutlinedPillButton(text = "-1", onClick = { onAddPoints(player.id, -1) }, height = 38.dp)
                            TonalPillButton(text = "+1", onClick = { onAddPoints(player.id, 1) }, height = 38.dp)
                            TonalPillButton(text = "+5", onClick = { onAddPoints(player.id, 5) }, height = 38.dp)
                            TonalPillButton(text = "+10", onClick = { onAddPoints(player.id, 10) }, height = 38.dp)
                        }
                    }
                }
            }
        }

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

    if (showEndConfirm) {
        val canSave = match.hasAnyRecordedProgress()
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text(stringResource(CoreR.string.game_end_confirm_title)) },
            text = { Text(stringResource(CoreR.string.game_end_confirm_body)) },
            confirmButton = {
                if (canSave) {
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
                    if (canSave) {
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
