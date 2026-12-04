package com.scoredeck.template

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateGameScreen(
    match: TemplateMatch?,
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, Int?) -> Unit,
    onAddPoints: (String, Int) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: () -> Unit,
    onGoToGroups: () -> Unit
) {
    if (match == null) {
        var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
        var targetScore by remember { mutableStateOf<Int?>(100) }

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
            item {
                Column {
                    Text(
                        text = stringResource(R.string.template_launcher_title),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.template_launcher_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(CoreR.string.game_choose_group),
                            style = MaterialTheme.typography.titleMedium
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
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(CoreR.string.game_target_score),
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(50, 100, 200, null).forEach { goal ->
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
    } else {
        val ranked = remember(match) { match.rankedPlayers() }
        val leaderId = remember(match) { match.leaderId() }
        var showEndConfirm by remember { mutableStateOf(false) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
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
                            Column {
                                Text(
                                    text = stringResource(R.string.template_game_name),
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = match.groupName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MetaPillBadge(text = stringResource(CoreR.string.game_round_label, match.round))
                                Surface(
                                    onClick = onOpenLiveStats,
                                    modifier = Modifier.size(32.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.BarChart,
                                            contentDescription = stringResource(CoreR.string.game_live_stats),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }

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

            itemsIndexed(ranked, key = { _, p -> p.id }) { index, player ->
                val score = match.scores[player.id] ?: 0
                val delta = match.roundDeltas[player.id] ?: 0
                val isLeader = player.id == leaderId

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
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
                                Text(text = player.name, style = MaterialTheme.typography.titleMedium)
                                val deltaText = if (delta >= 0) "+$delta" else "$delta"
                                Text(
                                    text = stringResource(CoreR.string.game_round_delta, deltaText),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = score.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedPillButton(text = "-5", onClick = { onAddPoints(player.id, -5) }, height = 38.dp)
                            OutlinedPillButton(text = "-1", onClick = { onAddPoints(player.id, -1) }, height = 38.dp)
                            TonalPillButton(text = "+1", onClick = { onAddPoints(player.id, 1) }, height = 38.dp)
                            TonalPillButton(text = "+5", onClick = { onAddPoints(player.id, 5) }, height = 38.dp)
                            TonalPillButton(text = "+10", onClick = { onAddPoints(player.id, 10) }, height = 38.dp)
                        }
                    }
                }
            }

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
                                }
                            ) {
                                Text(
                                    text = stringResource(CoreR.string.game_discard),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        TextButton(onClick = { showEndConfirm = false }) {
                            Text(stringResource(CoreR.string.action_cancel))
                        }
                    }
                }
            )
        }
    }
}
