package com.scoredeck.games.kniffel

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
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
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

@Composable
fun KniffelScreen(
    match: KniffelMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup) -> Unit,
    onSetScore: (String, KniffelCategory, Int) -> Unit,
    onClearScore: (String, KniffelCategory) -> Unit,
    onSetExtraKniffels: (String, Int) -> Unit,
    onUndo: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit = {},
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)? = null,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)? = null
) {
    if (match == null) {
        KniffelLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        KniffelLiveView(
            match = match,
            syncState = syncState,
            onSetScore = onSetScore,
            onClearScore = onClearScore,
            onSetExtraKniffels = onSetExtraKniffels,
            onUndo = onUndo,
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
private fun KniffelLauncherView(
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
                    text = stringResource(R.string.kniffel_all_games),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onSwitchGame,
                    height = 38.dp
                )
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetaPillBadge(
                    text = stringResource(R.string.kniffel_players_badge, KniffelController.MIN_PLAYERS)
                )
                MetaPillBadge(
                    text = stringResource(R.string.kniffel_rounds_badge, KniffelScoring.TOTAL_ROUNDS)
                )
                MetaPillBadge(text = stringResource(R.string.kniffel_dice_badge))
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
                            Text(
                                text = stringResource(R.string.kniffel_order_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                enabled = selectedGroup != null && selectedGroup.players.isNotEmpty(),
                onClick = { selectedGroup?.let(onStartMatch) },
                modifier = Modifier.fillMaxWidth()
            )
        }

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
                            text = stringResource(R.string.kniffel_guide_title),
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
                            GuideLine(text = stringResource(R.string.kniffel_guide_turn))
                            GuideLine(text = stringResource(R.string.kniffel_guide_upper))
                            GuideLine(text = stringResource(R.string.kniffel_guide_bonus))
                            GuideLine(text = stringResource(R.string.kniffel_guide_kinds))
                            GuideLine(text = stringResource(R.string.kniffel_guide_fixed))
                            GuideLine(text = stringResource(R.string.kniffel_guide_extra))
                            GuideLine(text = stringResource(R.string.kniffel_guide_scratch))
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
private fun KniffelLiveView(
    match: KniffelMatch,
    syncState: LocalSyncUiState,
    onSetScore: (String, KniffelCategory, Int) -> Unit,
    onClearScore: (String, KniffelCategory) -> Unit,
    onSetExtraKniffels: (String, Int) -> Unit,
    onUndo: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit
) {
    var showEndConfirm by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<KniffelCategory?>(null) }
    val activePlayerId = match.activePlayerId
    var selectedPlayerId by remember { mutableStateOf(activePlayerId ?: match.players.firstOrNull()?.id) }

    // Follow the turn order: once a player has written their box, jump to whoever is up next.
    LaunchedEffect(activePlayerId) {
        if (activePlayerId != null) selectedPlayerId = activePlayerId
    }
    LaunchedEffect(match.players) {
        if (match.players.none { it.id == selectedPlayerId }) {
            selectedPlayerId = activePlayerId ?: match.players.firstOrNull()?.id
        }
    }

    val canEdit = syncState.canEditScores
    val leaders = match.leaderIds()
    val winners = match.winners()
    val selectedPlayer = match.players.firstOrNull { it.id == selectedPlayerId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (syncState.isHost || syncState.isGuest) {
            item { SyncBanner(syncState = syncState, onOpenLocalSync = onOpenLocalSync) }
        }

        // Match header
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
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = match.groupName,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (onOpenLiveStats != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            LiveStatsChip(onClick = onOpenLiveStats)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (match.isFinished) {
                                    stringResource(R.string.kniffel_final_badge)
                                } else {
                                    stringResource(
                                        R.string.kniffel_round_of_total,
                                        match.round,
                                        KniffelScoring.TOTAL_ROUNDS
                                    )
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        val upNext = match.players.firstOrNull { it.id == activePlayerId }
                        if (upNext != null && match.players.size > 1) {
                            MetaPillBadge(text = stringResource(R.string.kniffel_up_next, upNext.name))
                        }
                    }

                    if (canEdit) {
                        OutlinedPillButton(
                            text = stringResource(CoreR.string.game_undo),
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            enabled = match.canUndo,
                            onClick = onUndo,
                            height = 40.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Winner banner
        if (match.isFinished && winners.isNotEmpty()) {
            item {
                val winnerNames = winners.joinToString(" & ") { it.name }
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
                                        stringResource(R.string.kniffel_winner_tie_title, winnerNames)
                                    } else {
                                        stringResource(CoreR.string.game_winner_title, winnerNames)
                                    },
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = stringResource(
                                        R.string.kniffel_winner_subtitle,
                                        match.totalScore(winners.first().id)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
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
                        }
                    }
                }
            }
        }

        // Player selector (who's column is shown below)
        if (match.players.size > 1) {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    match.players.forEach { player ->
                        val isUp = player.id == activePlayerId
                        SelectablePillChip(
                            label = "${player.name} · ${match.totalScore(player.id)}",
                            selected = player.id == selectedPlayerId,
                            leadingDotColor = if (isUp) null else Color(player.colorHex),
                            leadingIcon = if (isUp) Icons.Rounded.Casino else null,
                            onClick = { selectedPlayerId = player.id }
                        )
                    }
                }
            }
        }

        // Score pad for the selected player
        if (selectedPlayer != null) {
            item(key = "sheet_${selectedPlayer.id}") {
                KniffelSheetCard(
                    player = selectedPlayer,
                    sheet = match.sheetOf(selectedPlayer.id),
                    rank = match.rankOf(selectedPlayer.id),
                    isLeader = selectedPlayer.id in leaders && match.players.size > 1,
                    isUp = selectedPlayer.id == activePlayerId,
                    lastEdit = match.lastEdit,
                    canEdit = canEdit,
                    onEditCategory = { editingCategory = it },
                    onSetExtraKniffels = { count -> onSetExtraKniffels(selectedPlayer.id, count) }
                )
            }
        }

        // Standings
        if (match.players.size > 1) {
            item {
                KniffelStandingsCard(
                    match = match,
                    leaders = leaders,
                    activePlayerId = activePlayerId,
                    onSelectPlayer = { selectedPlayerId = it }
                )
            }
        }

        // Bottom controls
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

    val editing = editingCategory
    if (editing != null && selectedPlayer != null && canEdit) {
        KniffelEntryDialog(
            playerName = selectedPlayer.name,
            category = editing,
            currentValue = match.sheetOf(selectedPlayer.id).scoreOf(editing),
            onSelect = { points ->
                editingCategory = null
                onSetScore(selectedPlayer.id, editing, points)
            },
            onClear = {
                editingCategory = null
                onClearScore(selectedPlayer.id, editing)
            },
            onDismiss = { editingCategory = null }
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

@Composable
private fun SyncBanner(syncState: LocalSyncUiState, onOpenLocalSync: () -> Unit) {
    val bannerText = when {
        syncState.isHost -> stringResource(CoreR.string.sync_banner_hosting, syncState.connectedPeers.size)
        syncState.isGuestViewOnly -> stringResource(CoreR.string.sync_banner_view_only, syncState.hostName.orEmpty())
        else -> stringResource(CoreR.string.sync_banner_collab, syncState.hostName.orEmpty())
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
                imageVector = if (syncState.isGuestViewOnly) Icons.Rounded.Visibility else Icons.Rounded.WifiTethering,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KniffelSheetCard(
    player: KniffelPlayer,
    sheet: KniffelSheet,
    rank: Int,
    isLeader: Boolean,
    isUp: Boolean,
    lastEdit: KniffelCellRef?,
    canEdit: Boolean,
    onEditCategory: (KniffelCategory) -> Unit,
    onSetExtraKniffels: (Int) -> Unit
) {
    val rowDivider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isLeader || isUp) 1.5.dp else 1.dp,
            color = when {
                isLeader -> MaterialTheme.colorScheme.tertiary
                isUp -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Text(
                        text = buildList {
                            add("#$rank")
                            add(
                                stringResource(
                                    R.string.kniffel_boxes_filled,
                                    sheet.filledCount,
                                    KniffelCategory.entries.size
                                )
                            )
                            if (isUp) add(stringResource(R.string.kniffel_your_turn))
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = sheet.total.toString(),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = if (isLeader) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                )
            }

            // Upper section
            SectionHeader(text = stringResource(R.string.kniffel_section_upper))
            SheetGroupCard {
                KniffelCategory.upper.forEachIndexed { index, cat ->
                    if (index > 0) HorizontalDivider(color = rowDivider)
                    CategoryRow(
                        category = cat,
                        value = sheet.scoreOf(cat),
                        justEdited = lastEdit?.playerId == player.id && lastEdit.category == cat,
                        enabled = canEdit,
                        onClick = { onEditCategory(cat) }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                UpperBonusRow(sheet = sheet)
            }

            // Lower section
            SectionHeader(text = stringResource(R.string.kniffel_section_lower))
            SheetGroupCard {
                KniffelCategory.lower.forEachIndexed { index, cat ->
                    if (index > 0) HorizontalDivider(color = rowDivider)
                    CategoryRow(
                        category = cat,
                        value = sheet.scoreOf(cat),
                        justEdited = lastEdit?.playerId == player.id && lastEdit.category == cat,
                        enabled = canEdit,
                        onClick = { onEditCategory(cat) }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ExtraKniffelRow(
                    sheet = sheet,
                    enabled = canEdit,
                    onChange = onSetExtraKniffels
                )
            }

            // Totals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TotalPill(
                    label = stringResource(R.string.kniffel_total_upper),
                    value = sheet.upperTotal,
                    modifier = Modifier.weight(1f)
                )
                TotalPill(
                    label = stringResource(R.string.kniffel_total_lower),
                    value = sheet.lowerTotal,
                    modifier = Modifier.weight(1f)
                )
                TotalPill(
                    label = stringResource(CoreR.string.cast_tv_total),
                    value = sheet.total,
                    emphasized = true,
                    modifier = Modifier.weight(1f)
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
private fun SheetGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun categoryLabel(category: KniffelCategory): String = stringResource(
    when (category) {
        KniffelCategory.ONES -> R.string.kniffel_cat_ones
        KniffelCategory.TWOS -> R.string.kniffel_cat_twos
        KniffelCategory.THREES -> R.string.kniffel_cat_threes
        KniffelCategory.FOURS -> R.string.kniffel_cat_fours
        KniffelCategory.FIVES -> R.string.kniffel_cat_fives
        KniffelCategory.SIXES -> R.string.kniffel_cat_sixes
        KniffelCategory.THREE_OF_A_KIND -> R.string.kniffel_cat_three_kind
        KniffelCategory.FOUR_OF_A_KIND -> R.string.kniffel_cat_four_kind
        KniffelCategory.FULL_HOUSE -> R.string.kniffel_cat_full_house
        KniffelCategory.SMALL_STRAIGHT -> R.string.kniffel_cat_small_straight
        KniffelCategory.LARGE_STRAIGHT -> R.string.kniffel_cat_large_straight
        KniffelCategory.KNIFFEL -> R.string.kniffel_cat_kniffel
        KniffelCategory.CHANCE -> R.string.kniffel_cat_chance
    }
)

@Composable
private fun categoryHint(category: KniffelCategory): String = when {
    category.isUpper -> stringResource(R.string.kniffel_hint_upper, category.face)
    category.fixedPoints != null -> stringResource(R.string.kniffel_hint_fixed, category.fixedPoints)
    else -> stringResource(R.string.kniffel_hint_sum)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CategoryRow(
    category: KniffelCategory,
    value: Int?,
    justEdited: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val scratched = value == 0
    val rowTint = when {
        justEdited -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        value != null && !scratched -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .background(rowTint)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = categoryLabel(category),
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = categoryHint(category),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = when {
                value == null -> MaterialTheme.colorScheme.surfaceContainerHighest
                scratched -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.secondaryContainer
            },
            modifier = Modifier.widthIn(min = 52.dp)
        ) {
            Text(
                text = when {
                    value == null -> "–"
                    scratched -> "✕"
                    else -> value.toString()
                },
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = when {
                    value == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    scratched -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpperBonusRow(sheet: KniffelSheet) {
    val achieved = sheet.upperBonus > 0
    val status = when {
        achieved -> stringResource(R.string.kniffel_bonus_reached)
        sheet.upperBonusLost -> stringResource(R.string.kniffel_bonus_lost)
        else -> {
            val par = sheet.upperParDelta
            val parText = if (par > 0) "+$par" else par.toString()
            stringResource(R.string.kniffel_bonus_missing, sheet.upperBonusMissing, parText)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (achieved) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f) else Color.Transparent
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    R.string.kniffel_upper_sum_label,
                    sheet.upperSum,
                    KniffelScoring.UPPER_BONUS_THRESHOLD
                ),
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    achieved -> MaterialTheme.colorScheme.tertiary
                    sheet.upperBonusLost -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = if (achieved) "+${KniffelScoring.UPPER_BONUS_POINTS}" else "0",
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = if (achieved) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 52.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExtraKniffelRow(
    sheet: KniffelSheet,
    enabled: Boolean,
    onChange: (Int) -> Unit
) {
    val unlocked = sheet.scoreOf(KniffelCategory.KNIFFEL) == KniffelCategory.KNIFFEL.fixedPoints
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.kniffel_extra_label),
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (unlocked) {
                    if (sheet.extraKniffelPoints > 0) {
                        "+${sheet.extraKniffelPoints}"
                    } else {
                        stringResource(R.string.kniffel_extra_hint, KniffelScoring.EXTRA_KNIFFEL_POINTS)
                    }
                } else {
                    stringResource(R.string.kniffel_extra_locked)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (sheet.extraKniffelPoints > 0) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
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
                enabled = enabled && sheet.extraKniffels > 0,
                onClick = { onChange(sheet.extraKniffels - 1) }
            )
            Text(
                text = sheet.extraKniffels.toString(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = if (sheet.extraKniffels > 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 26.dp)
            )
            StepperMiniButton(
                icon = Icons.Rounded.Add,
                enabled = enabled && sheet.canAddExtraKniffel,
                onClick = { onChange(sheet.extraKniffels + 1) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StepperMiniButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(32.dp),
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalPill(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KniffelStandingsCard(
    match: KniffelMatch,
    leaders: Set<String>,
    activePlayerId: String?,
    onSelectPlayer: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.kniffel_standings_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            match.rankedPlayers().forEach { player ->
                val sheet = match.sheetOf(player.id)
                val isLeader = player.id in leaders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectPlayer(player.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.widthIn(min = 26.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "#${match.rankOf(player.id)}",
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = if (isLeader) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    PlayerAvatarBadge(name = player.name, colorHex = player.colorHex, size = 26.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (player.id == activePlayerId) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = stringResource(R.string.kniffel_your_turn),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(
                                R.string.kniffel_standing_detail,
                                sheet.upperTotal,
                                sheet.lowerTotal,
                                sheet.filledCount,
                                KniffelCategory.entries.size
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = sheet.total.toString(),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = if (isLeader) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KniffelEntryDialog(
    playerName: String,
    category: KniffelCategory,
    currentValue: Int?,
    onSelect: (Int) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = categoryLabel(category),
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
                Text(
                    text = playerName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = when {
                        category.isUpper -> stringResource(R.string.kniffel_dialog_upper, category.face)
                        category.fixedPoints != null -> stringResource(R.string.kniffel_dialog_fixed)
                        else -> stringResource(R.string.kniffel_dialog_sum)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when {
                    category.isUpper -> FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (0..KniffelScoring.DICE_COUNT).forEach { count ->
                            val pts = count * category.face
                            ValueOption(
                                primary = pts.toString(),
                                secondary = if (count == 0) {
                                    stringResource(R.string.kniffel_scratch)
                                } else {
                                    stringResource(R.string.kniffel_dice_count, count)
                                },
                                selected = currentValue == pts,
                                isScratch = count == 0,
                                onClick = { onSelect(pts) }
                            )
                        }
                    }

                    category.fixedPoints != null -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ValueOption(
                            primary = category.fixedPoints.toString(),
                            secondary = stringResource(R.string.kniffel_scored),
                            selected = currentValue == category.fixedPoints,
                            isScratch = false,
                            onClick = { onSelect(category.fixedPoints) },
                            modifier = Modifier.weight(1f)
                        )
                        ValueOption(
                            primary = "0",
                            secondary = stringResource(R.string.kniffel_scratch),
                            selected = currentValue == 0,
                            isScratch = true,
                            onClick = { onSelect(0) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (KniffelScoring.MIN_DICE_SUM..KniffelScoring.MAX_DICE_SUM).forEach { pts ->
                                ValueOption(
                                    primary = pts.toString(),
                                    secondary = null,
                                    selected = currentValue == pts,
                                    isScratch = false,
                                    compact = true,
                                    onClick = { onSelect(pts) }
                                )
                            }
                        }
                        ValueOption(
                            primary = "0",
                            secondary = stringResource(R.string.kniffel_scratch),
                            selected = currentValue == 0,
                            isScratch = true,
                            onClick = { onSelect(0) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(
                    text = stringResource(CoreR.string.action_cancel),
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
            }
        },
        dismissButton = if (currentValue != null) {
            {
                TextButton(onClick = onClear, shapes = ButtonDefaults.shapes()) {
                    Text(
                        text = stringResource(R.string.kniffel_clear_box),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        } else {
            null
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ValueOption(
    primary: String,
    secondary: String?,
    selected: Boolean,
    isScratch: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val container = when {
        selected -> MaterialTheme.colorScheme.primary
        isScratch -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        isScratch -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        modifier = modifier.widthIn(min = if (compact) 44.dp else 64.dp),
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 12.dp,
                vertical = if (compact) 8.dp else 10.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = primary,
                style = if (compact) {
                    MaterialTheme.typography.titleSmallEmphasized
                } else {
                    MaterialTheme.typography.titleMediumEmphasized
                },
                maxLines = 1,
                softWrap = false
            )
            if (secondary != null) {
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
