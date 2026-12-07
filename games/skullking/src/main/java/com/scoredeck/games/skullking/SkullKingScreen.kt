package com.scoredeck.games.skullking

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PlayerOrderPreviewSection
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

private const val GRID_COLUMNS = 6

@Composable
fun SkullKingScreen(
    match: SkullKingMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, SkullKingScoringMode, SkullKingRoundSchedule, Int) -> Unit,
    onSetBid: (String, Int?) -> Unit,
    onSetTricks: (String, Int?) -> Unit,
    onSetPhase: (SkullKingRoundPhase) -> Unit,
    onSetRascalBet: (String, SkullKingRascalBet) -> Unit = { _, _ -> },
    onSetBonusDetails: (String, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAdjustCustomBonus: (String, Int) -> Unit = { _, _ -> },
    onSetVoidedTricks: (Int) -> Unit = {},
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit = {},
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)? = null,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)? = null,
    onUpdateGroupOrder: (String, List<String>) -> Unit = { _, _ -> }
) {
    if (match == null) {
        SkullKingLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    } else {
        SkullKingLiveView(
            match = match,
            syncState = syncState,
            onSetBid = onSetBid,
            onSetTricks = onSetTricks,
            onSetPhase = onSetPhase,
            onSetRascalBet = onSetRascalBet,
            onSetBonusDetails = onSetBonusDetails,
            onAdjustCustomBonus = onAdjustCustomBonus,
            onSetVoidedTricks = onSetVoidedTricks,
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
private fun SkullKingLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, SkullKingScoringMode, SkullKingRoundSchedule, Int) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?,
    onUpdateGroupOrder: (String, List<String>) -> Unit
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var scoringMode by remember { mutableStateOf(SkullKingScoringMode.CLASSIC) }
    var schedule by remember { mutableStateOf(SkullKingRoundSchedule.STANDARD) }
    var customStandardRounds by remember { mutableIntStateOf(SkullKingController.DEFAULT_STANDARD_ROUNDS) }
    var showCustomRoundsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(groups) {
        if (groups.none { it.id == selectedGroupId }) {
            selectedGroupId = groups.firstOrNull()?.id
        }
    }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val isCustomStandardLength =
        schedule == SkullKingRoundSchedule.STANDARD &&
            customStandardRounds != SkullKingController.DEFAULT_STANDARD_ROUNDS

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.skullking_all_games),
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
                    text = stringResource(
                        CoreR.string.game_player_range_badge,
                        SkullKingController.MIN_PLAYERS,
                        SkullKingController.MAX_PLAYERS
                    )
                )
                MetaPillBadge(text = stringResource(R.string.skullking_launcher_subtitle))
            }
        }

        // Choose Group Card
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
                            PlayerOrderPreviewSection(
                                group = grp,
                                onSaveOrder = { orderedIds -> onUpdateGroupOrder(grp.id, orderedIds) },
                                roleLabelForIndex = { index, total ->
                                    when {
                                        index == 0 -> stringResource(R.string.skullking_dealer_badge)
                                        index == 1 && total >= 2 -> stringResource(R.string.skullking_first_lead_badge)
                                        else -> null
                                    }
                                }
                            )

                            if (grp.players.size !in SkullKingController.MIN_PLAYERS..SkullKingController.MAX_PLAYERS) {
                                Text(
                                    text = stringResource(
                                        R.string.skullking_player_count_note,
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

        // Scoring System Card (Classic vs Rascal's)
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
                        text = stringResource(R.string.skullking_scoring_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    PillSegmentedControl(
                        options = listOf(
                            SkullKingScoringMode.CLASSIC to stringResource(R.string.skullking_scoring_classic),
                            SkullKingScoringMode.RASCAL to stringResource(R.string.skullking_scoring_rascal)
                        ),
                        selected = scoringMode,
                        onSelect = { scoringMode = it }
                    )

                    Text(
                        text = when (scoringMode) {
                            SkullKingScoringMode.CLASSIC -> stringResource(R.string.skullking_scoring_classic_desc)
                            SkullKingScoringMode.RASCAL -> stringResource(R.string.skullking_scoring_rascal_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Round Schedule Card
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
                        text = stringResource(R.string.skullking_schedule_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectablePillChip(
                            label = stringResource(R.string.skullking_schedule_standard),
                            selected = schedule == SkullKingRoundSchedule.STANDARD,
                            onClick = { schedule = SkullKingRoundSchedule.STANDARD }
                        )
                        SelectablePillChip(
                            label = stringResource(R.string.skullking_schedule_even_keel),
                            selected = schedule == SkullKingRoundSchedule.EVEN_KEEL,
                            onClick = { schedule = SkullKingRoundSchedule.EVEN_KEEL }
                        )
                        SelectablePillChip(
                            label = stringResource(R.string.skullking_schedule_high_seas),
                            selected = schedule == SkullKingRoundSchedule.HIGH_SEAS,
                            onClick = { schedule = SkullKingRoundSchedule.HIGH_SEAS }
                        )
                        SelectablePillChip(
                            label = stringResource(R.string.skullking_schedule_barrage),
                            selected = schedule == SkullKingRoundSchedule.BARRAGE,
                            onClick = { schedule = SkullKingRoundSchedule.BARRAGE }
                        )
                    }

                    if (schedule == SkullKingRoundSchedule.STANDARD) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.skullking_rounds_custom_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilledTonalIconButton(
                                    onClick = {
                                        if (customStandardRounds > SkullKingController.MIN_CUSTOM_ROUNDS) {
                                            customStandardRounds -= 1
                                        }
                                    },
                                    enabled = customStandardRounds > SkullKingController.MIN_CUSTOM_ROUNDS,
                                    modifier = Modifier.size(38.dp),
                                    shapes = IconButtonDefaults.shapes()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Surface(
                                    onClick = { showCustomRoundsDialog = true },
                                    modifier = Modifier.height(38.dp),
                                    shape = CircleShape,
                                    color = if (isCustomStandardLength) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (isCustomStandardLength) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    border = BorderStroke(
                                        width = if (isCustomStandardLength) 1.5.dp else 1.dp,
                                        color = if (isCustomStandardLength) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = customStandardRounds.toString(),
                                            style = MaterialTheme.typography.titleMediumEmphasized,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(
                                                R.string.skullking_rounds_custom_dialog_title
                                            ),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                FilledTonalIconButton(
                                    onClick = {
                                        if (customStandardRounds < SkullKingController.MAX_CUSTOM_ROUNDS) {
                                            customStandardRounds += 1
                                        }
                                    },
                                    enabled = customStandardRounds < SkullKingController.MAX_CUSTOM_ROUNDS,
                                    modifier = Modifier.size(38.dp),
                                    shapes = IconButtonDefaults.shapes()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = when (schedule) {
                            SkullKingRoundSchedule.STANDARD -> stringResource(
                                R.string.skullking_schedule_standard_hint,
                                customStandardRounds
                            )

                            SkullKingRoundSchedule.EVEN_KEEL -> stringResource(
                                R.string.skullking_schedule_even_keel_hint
                            )

                            SkullKingRoundSchedule.HIGH_SEAS -> stringResource(
                                R.string.skullking_schedule_high_seas_hint
                            )

                            SkullKingRoundSchedule.BARRAGE -> stringResource(
                                R.string.skullking_schedule_barrage_hint
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            PrimaryPillButton(
                text = stringResource(CoreR.string.game_start_button),
                icon = Icons.Rounded.PlayArrow,
                enabled = selectedGroup != null,
                onClick = {
                    selectedGroup?.let { grp ->
                        onStartMatch(grp, scoringMode, schedule, customStandardRounds)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showCustomRoundsDialog) {
        SkullKingCustomRoundsDialog(
            initialRounds = customStandardRounds,
            onConfirm = { custom ->
                customStandardRounds = custom
                showCustomRoundsDialog = false
            },
            onDismiss = { showCustomRoundsDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkullKingCustomRoundsDialog(
    initialRounds: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember(initialRounds) { mutableStateOf(initialRounds.toString()) }
    val parsed = inputText.trim().toIntOrNull()
    val isValid = parsed != null &&
        parsed in SkullKingController.MIN_CUSTOM_ROUNDS..SkullKingController.MAX_CUSTOM_ROUNDS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.skullking_rounds_custom_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.skullking_rounds_custom_dialog_hint,
                        SkullKingController.MIN_CUSTOM_ROUNDS,
                        SkullKingController.MAX_CUSTOM_ROUNDS
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        inputText = raw.filter { it.isDigit() }.take(2)
                    },
                    singleLine = true,
                    isError = inputText.isNotEmpty() && !isValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            PrimaryPillButton(
                text = stringResource(R.string.skullking_rounds_apply),
                enabled = isValid,
                onClick = { parsed?.let(onConfirm) }
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkullKingLiveView(
    match: SkullKingMatch,
    syncState: LocalSyncUiState,
    onSetBid: (String, Int?) -> Unit,
    onSetTricks: (String, Int?) -> Unit,
    onSetPhase: (SkullKingRoundPhase) -> Unit,
    onSetRascalBet: (String, SkullKingRascalBet) -> Unit,
    onSetBonusDetails: (String, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit,
    onAdjustCustomBonus: (String, Int) -> Unit,
    onSetVoidedTricks: (Int) -> Unit,
    onPreviousRound: () -> Unit,
    onNextRound: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit
) {
    var showEndConfirm by remember { mutableStateOf(false) }
    var showDiscardRound by remember { mutableStateOf(false) }
    var historyExpanded by remember { mutableStateOf(false) }
    var expandedGridPlayerId by remember(match.round, match.phase) { mutableStateOf<String?>(null) }
    var bonusSheetPlayerId by remember(match.round) { mutableStateOf<String?>(null) }

    val canEdit = syncState.canEditScores
    val leaders = remember(match.scoringMode, match.previousScores, match.currentEntries, match.history, match.isFinished) {
        match.leaderIds()
    }
    val winners = remember(match.scoringMode, match.isFinished, match.previousScores, match.players) {
        match.winners()
    }
    val displayPlayers = remember(match.scoringMode, match.isFinished, match.players, match.previousScores, match.currentEntries) {
        if (match.isFinished) match.rankedPlayers() else match.players
    }
    val autoFillCandidate = remember(
        match.round,
        match.phase,
        match.voidedTricks,
        match.currentEntries,
        match.isFinished
    ) {
        match.soleRemainingTricksPlayer()
    }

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
                                text = match.groupName,
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!match.isFinished) {
                                MetaPillBadge(
                                    text = when {
                                        match.voidedTricks > 0 -> stringResource(
                                            R.string.skullking_cards_voided_plural,
                                            match.effectiveRoundTricks,
                                            match.voidedTricks
                                        )

                                        match.cardsDealt == 1 -> stringResource(R.string.skullking_card_single)
                                        else -> stringResource(R.string.skullking_cards_plural, match.cardsDealt)
                                    }
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.skullking_round_of_total,
                                        match.round,
                                        match.totalRounds
                                    ),
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            if (onOpenLiveStats != null) {
                                FilledTonalIconButton(
                                    onClick = onOpenLiveStats,
                                    modifier = Modifier.size(34.dp),
                                    shapes = IconButtonDefaults.shapes(),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BarChart,
                                        contentDescription = stringResource(CoreR.string.game_live_stats),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Match Round Progress
                    val progress = if (match.totalRounds > 0) {
                        val completed = if (match.isFinished) match.totalRounds else match.completedRoundCount
                        (completed.toFloat() / match.totalRounds.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (match.isFinished) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )

                    // Active Variant Badges
                    if (match.isRascalMode || match.schedule != SkullKingRoundSchedule.STANDARD) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (match.isRascalMode) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.skullking_scoring_rascal),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (match.schedule != SkullKingRoundSchedule.STANDARD) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = when (match.schedule) {
                                            SkullKingRoundSchedule.STANDARD -> stringResource(
                                                R.string.skullking_schedule_standard
                                            )

                                            SkullKingRoundSchedule.EVEN_KEEL -> stringResource(
                                                R.string.skullking_schedule_even_keel
                                            )

                                            SkullKingRoundSchedule.HIGH_SEAS -> stringResource(
                                                R.string.skullking_schedule_high_seas
                                            )

                                            SkullKingRoundSchedule.BARRAGE -> stringResource(
                                                R.string.skullking_schedule_barrage
                                            )
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Phase Switcher + Live Validation Strip
                    if (!match.isFinished) {
                        if (canEdit) {
                            PillSegmentedControl(
                                options = listOf(
                                    SkullKingRoundPhase.BIDDING to stringResource(R.string.skullking_phase_bids),
                                    SkullKingRoundPhase.TRICKS to stringResource(R.string.skullking_phase_tricks)
                                ),
                                selected = match.phase,
                                onSelect = { targetPhase -> onSetPhase(targetPhase) }
                            )
                        }

                        SkullKingRoundSummaryStrip(
                            match = match,
                            canEdit = canEdit,
                            autoFillCandidate = if (canEdit) autoFillCandidate else null,
                            onAutoFillRemaining = { playerId, value -> onSetTricks(playerId, value) },
                            onSetVoidedTricks = onSetVoidedTricks
                        )
                    }

                    // Round Navigation Buttons
                    if (canEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TonalPillButton(
                                text = stringResource(CoreR.string.game_previous_round),
                                icon = Icons.Rounded.FastRewind,
                                enabled = match.canGoToPreviousRound,
                                onClick = {
                                    if (match.hasInProgressEntries) {
                                        showDiscardRound = true
                                    } else {
                                        onPreviousRound()
                                    }
                                },
                                height = 50.dp,
                                horizontalPadding = 12.dp,
                                modifier = Modifier.weight(1f)
                            )
                            if (!match.isFinished) {
                                if (match.phase == SkullKingRoundPhase.TRICKS) {
                                    PrimaryPillButton(
                                        text = if (match.isFinalRound) {
                                            stringResource(R.string.skullking_finish_game)
                                        } else {
                                            stringResource(CoreR.string.game_next_round)
                                        },
                                        icon = if (match.isFinalRound) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.FastForward
                                        },
                                        enabled = match.canCommitRound,
                                        onClick = onNextRound,
                                        horizontalPadding = 14.dp,
                                        modifier = Modifier.weight(1.25f)
                                    )
                                } else {
                                    PrimaryPillButton(
                                        text = stringResource(R.string.skullking_enter_tricks),
                                        icon = Icons.Rounded.FastForward,
                                        enabled = match.canProceedToTricks,
                                        onClick = { onSetPhase(SkullKingRoundPhase.TRICKS) },
                                        horizontalPadding = 14.dp,
                                        modifier = Modifier.weight(1.25f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Winner Banner
        if (match.isFinished && winners.isNotEmpty()) {
            item {
                val winnerNames = winners.joinToString(", ") { it.name }
                val winningScore = match.totalScore(winners.first().id)
                val titleText = if (winners.size > 1) {
                    stringResource(R.string.skullking_winner_tie_title, winnerNames)
                } else {
                    stringResource(CoreR.string.game_winner_title, winnerNames)
                }
                val subtitleText = stringResource(
                    R.string.skullking_winner_subtitle,
                    winningScore,
                    match.totalRounds
                )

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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                text = titleText,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!syncState.isGuest) {
                            TonalPillButton(
                                text = stringResource(CoreR.string.game_finish_save),
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                                onClick = onSaveAndEndMatch,
                                height = 38.dp,
                                horizontalPadding = 14.dp
                            )
                        } else if (canEdit) {
                            TonalPillButton(
                                text = stringResource(CoreR.string.game_reset_scores),
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                                onClick = onRematch,
                                height = 38.dp,
                                horizontalPadding = 14.dp
                            )
                        }
                    }
                }
            }
        }

        // Player Score & Input Cards
        items(displayPlayers, key = { player -> player.id }) { player ->
            val entry = match.entryOf(player.id)
            val totalScore = match.totalScore(player.id)
            val roundScore = match.roundScore(player.id)
            val rank = match.rankOf(player.id)
            val isLeader = player.id in leaders
            val isDealer = !match.isFinished && player.id == match.dealerId
            val isFirstLead = !match.isFinished &&
                player.id == match.firstLeadId &&
                match.players.size > 1
            val isGridExpanded = expandedGridPlayerId == player.id

            SkullKingPlayerCard(
                rank = rank,
                player = player,
                cardsDealt = match.cardsDealt,
                maxTricks = match.effectiveRoundTricks,
                scoringMode = match.scoringMode,
                phase = match.phase,
                isFinished = match.isFinished,
                totalScore = totalScore,
                roundScore = roundScore,
                entry = entry,
                exactHitsCount = match.exactHitsCount(player.id),
                scoredRoundsCount = match.scoredRoundsCount(player.id),
                totalBonusEarned = match.totalAwardedBonus(player.id),
                isLeader = isLeader,
                isDealer = isDealer,
                isFirstLead = isFirstLead,
                isGridExpanded = isGridExpanded,
                canEdit = canEdit,
                onToggleGrid = {
                    expandedGridPlayerId = if (isGridExpanded) null else player.id
                },
                onSetBid = { bid -> onSetBid(player.id, bid) },
                onSetTricks = { tricks -> onSetTricks(player.id, tricks) },
                onSetRascalBet = { bet -> onSetRascalBet(player.id, bet) },
                onOpenBonusSheet = { bonusSheetPlayerId = player.id },
                onQuickBonusStep = { delta -> onAdjustCustomBonus(player.id, delta) }
            )
        }

        // Round History Card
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(CoreR.string.game_history_title),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedPillButton(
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
                                match.history.forEach { rec ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${stringResource(CoreR.string.game_round_label, rec.roundNumber)} · ${
                                                if (rec.cardsDealt == 1) {
                                                    stringResource(R.string.skullking_card_single)
                                                } else {
                                                    stringResource(R.string.skullking_cards_plural, rec.cardsDealt)
                                                }
                                            }",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                        if (rec.voidedTricks > 0) {
                                            CompactRolePill(
                                                label = stringResource(
                                                    R.string.skullking_kraken_count_badge,
                                                    rec.voidedTricks
                                                ),
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        match.players.forEach { p ->
                                            val e = rec.entries[p.id]
                                            val delta = rec.deltas[p.id] ?: 0
                                            val isHit = e?.isExactHit == true
                                            val isGlancing = e?.isGlancingBlow(match.scoringMode) == true
                                            val awardedBonus = e?.awardedBonus(match.scoringMode) ?: 0
                                            val btText = if (e?.bid != null && e.tricks != null) {
                                                val bonusPart = if (awardedBonus > 0) " +$awardedBonus★" else ""
                                                "${e.bid}/${e.tricks}$bonusPart "
                                            } else {
                                                ""
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = when {
                                                    isHit -> MaterialTheme.colorScheme.secondaryContainer
                                                    isGlancing -> MaterialTheme.colorScheme.tertiaryContainer
                                                    else -> MaterialTheme.colorScheme.errorContainer
                                                }
                                            ) {
                                                Text(
                                                    text = "${p.name}: $btText(${formatSignedPoints(delta)})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = when {
                                                        isHit -> MaterialTheme.colorScheme.onSecondaryContainer
                                                        isGlancing -> MaterialTheme.colorScheme.onTertiaryContainer
                                                        else -> MaterialTheme.colorScheme.onErrorContainer
                                                    },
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

    // Bonus & Wager Bottom Sheet
    bonusSheetPlayerId?.let { pid ->
        val player = match.players.firstOrNull { it.id == pid }
        if (player != null && !match.isFinished && canEdit) {
            SkullKingBonusSheet(
                player = player,
                entry = match.entryOf(pid),
                scoringMode = match.scoringMode,
                onApply = { c14, b14, mer, pir, sk, loot, custom, wager ->
                    onSetBonusDetails(pid, c14, b14, mer, pir, sk, loot, custom, wager)
                },
                onDismiss = { bonusSheetPlayerId = null }
            )
        }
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
private fun SkullKingRoundSummaryStrip(
    match: SkullKingMatch,
    canEdit: Boolean,
    autoFillCandidate: Pair<SkullKingPlayer, Int>?,
    onAutoFillRemaining: (String, Int) -> Unit,
    onSetVoidedTricks: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (match.phase) {
            SkullKingRoundPhase.BIDDING -> {
                val missingBids = match.players.size - match.enteredBidCount
                val diff = match.bidDifferenceFromCards
                val statusBg: Color
                val statusFg: Color
                val statusLabel: String
                when {
                    !match.allBidsEntered -> {
                        statusBg = MaterialTheme.colorScheme.surfaceContainerHigh
                        statusFg = MaterialTheme.colorScheme.onSurfaceVariant
                        statusLabel = stringResource(R.string.skullking_bids_remaining, missingBids)
                    }

                    diff > 0 -> {
                        statusBg = MaterialTheme.colorScheme.primaryContainer
                        statusFg = MaterialTheme.colorScheme.onPrimaryContainer
                        statusLabel = stringResource(R.string.skullking_bids_over, diff)
                    }

                    diff < 0 -> {
                        statusBg = MaterialTheme.colorScheme.tertiaryContainer
                        statusFg = MaterialTheme.colorScheme.onTertiaryContainer
                        statusLabel = stringResource(R.string.skullking_bids_under, diff)
                    }

                    else -> {
                        statusBg = MaterialTheme.colorScheme.secondaryContainer
                        statusFg = MaterialTheme.colorScheme.onSecondaryContainer
                        statusLabel = stringResource(R.string.skullking_bids_even)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetaPillBadge(
                        text = stringResource(R.string.skullking_bids_total, match.totalBids, match.cardsDealt)
                    )
                    Surface(shape = CircleShape, color = statusBg) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = statusFg,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            SkullKingRoundPhase.TRICKS -> {
                val rem = match.remainingTricks
                val statusBg: Color
                val statusFg: Color
                val statusLabel: String
                when {
                    rem < 0 -> {
                        statusBg = MaterialTheme.colorScheme.errorContainer
                        statusFg = MaterialTheme.colorScheme.onErrorContainer
                        statusLabel = stringResource(R.string.skullking_tricks_too_many, -rem)
                    }

                    match.canCommitRound -> {
                        statusBg = MaterialTheme.colorScheme.secondaryContainer
                        statusFg = MaterialTheme.colorScheme.onSecondaryContainer
                        statusLabel = stringResource(R.string.skullking_tricks_ready)
                    }

                    else -> {
                        statusBg = MaterialTheme.colorScheme.surfaceContainerHigh
                        statusFg = MaterialTheme.colorScheme.onSurfaceVariant
                        statusLabel = stringResource(R.string.skullking_tricks_remaining, rem)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetaPillBadge(
                        text = stringResource(
                            R.string.skullking_tricks_total,
                            match.totalTricks,
                            match.effectiveRoundTricks
                        )
                    )
                    Surface(shape = CircleShape, color = statusBg) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = statusFg,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (autoFillCandidate != null) {
                        val (targetPlayer, remainingVal) = autoFillCandidate
                        Surface(
                            onClick = { onAutoFillRemaining(targetPlayer.id, remainingVal) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.skullking_autofill_remaining,
                                        targetPlayer.name,
                                        remainingVal
                                    ),
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Kraken / Voided Tricks Strip (reduces total tricks won in the round)
                if (canEdit || match.voidedTricks > 0) {
                    Surface(
                        shape = CircleShape,
                        color = if (match.voidedTricks > 0) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (match.voidedTricks > 0) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (match.voidedTricks > 0) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Waves,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (match.voidedTricks > 0) {
                                        stringResource(
                                            R.string.skullking_kraken_count_badge,
                                            match.voidedTricks
                                        )
                                    } else {
                                        stringResource(R.string.skullking_kraken_label)
                                    },
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (canEdit) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilledTonalIconButton(
                                        onClick = { onSetVoidedTricks(match.voidedTricks - 1) },
                                        enabled = match.voidedTricks > 0,
                                        modifier = Modifier.size(30.dp),
                                        shapes = IconButtonDefaults.shapes()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Remove,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = match.voidedTricks.toString(),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    FilledTonalIconButton(
                                        onClick = { onSetVoidedTricks(match.voidedTricks + 1) },
                                        enabled = match.voidedTricks < match.cardsDealt,
                                        modifier = Modifier.size(30.dp),
                                        shapes = IconButtonDefaults.shapes()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkullKingPlayerCard(
    rank: Int,
    player: SkullKingPlayer,
    cardsDealt: Int,
    maxTricks: Int,
    scoringMode: SkullKingScoringMode,
    phase: SkullKingRoundPhase,
    isFinished: Boolean,
    totalScore: Int,
    roundScore: Int?,
    entry: SkullKingPlayerEntry,
    exactHitsCount: Int,
    scoredRoundsCount: Int,
    totalBonusEarned: Int,
    isLeader: Boolean,
    isDealer: Boolean,
    isFirstLead: Boolean,
    isGridExpanded: Boolean,
    canEdit: Boolean,
    onToggleGrid: () -> Unit,
    onSetBid: (Int?) -> Unit,
    onSetTricks: (Int?) -> Unit,
    onSetRascalBet: (SkullKingRascalBet) -> Unit,
    onOpenBonusSheet: () -> Unit,
    onQuickBonusStep: (Int) -> Unit
) {
    val isTricksPhase = phase == SkullKingRoundPhase.TRICKS
    val isExactHit = !isFinished && entry.isExactHit
    val isGlancing = !isFinished && entry.isGlancingBlow(scoringMode)
    val isMiss = !isFinished && entry.isScored && !entry.isExactHit && !isGlancing
    val isRascalMode = scoringMode == SkullKingScoringMode.RASCAL

    val borderColor = when {
        isExactHit -> MaterialTheme.colorScheme.secondary
        isGlancing -> MaterialTheme.colorScheme.tertiary
        isMiss -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        isLeader -> MaterialTheme.colorScheme.tertiary
        isDealer && phase == SkullKingRoundPhase.BIDDING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val bidDisplayLabel = stringResource(R.string.skullking_bid_label, entry.bid ?: 0)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isExactHit || isGlancing || isMiss || isLeader) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Player Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        if (isDealer) {
                            CompactRolePill(
                                label = stringResource(R.string.skullking_dealer_badge),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (isFirstLead) {
                            CompactRolePill(
                                label = stringResource(R.string.skullking_first_lead_badge),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    val statusText: String
                    val statusColor: Color
                    when {
                        isFinished -> {
                            val bonusSuffix = if (totalBonusEarned > 0) {
                                " · ${stringResource(R.string.skullking_bonus_short, totalBonusEarned)}"
                            } else {
                                ""
                            }
                            statusText = stringResource(
                                R.string.skullking_exact_summary,
                                exactHitsCount,
                                scoredRoundsCount
                            ) + bonusSuffix
                            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        isTricksPhase && roundScore != null -> {
                            val awardedBonus = entry.awardedBonus(scoringMode)
                            val bonusTag = if (awardedBonus > 0) {
                                " • ${stringResource(R.string.skullking_bonus_short, awardedBonus)}"
                            } else {
                                ""
                            }
                            statusText = "$bidDisplayLabel • " +
                                "${stringResource(R.string.skullking_tricks_label, entry.tricks ?: 0)}" +
                                "$bonusTag • ${formatSignedPoints(roundScore)}"
                            statusColor = when {
                                isExactHit -> MaterialTheme.colorScheme.secondary
                                isGlancing -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.error
                            }
                        }

                        isTricksPhase -> {
                            statusText = "$bidDisplayLabel • " +
                                stringResource(R.string.skullking_pick_tricks)
                            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        entry.bid != null -> {
                            val betTag = if (isRascalMode && entry.rascalBet == SkullKingRascalBet.CANNONBALL) {
                                " • ${stringResource(R.string.skullking_rascal_cannonball)}"
                            } else {
                                ""
                            }
                            statusText = "$bidDisplayLabel$betTag"
                            statusColor = MaterialTheme.colorScheme.primary
                        }

                        else -> {
                            statusText = stringResource(R.string.skullking_tap_to_bid)
                            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = totalScore.toString(),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = when {
                        totalScore < 0 -> MaterialTheme.colorScheme.error
                        isFinished && isLeader -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Input Controls (Active Round + Editable)
            if (!isFinished && canEdit) {
                if (phase == SkullKingRoundPhase.BIDDING) {
                    // Bidding Phase: direct number tile grid 0..cardsDealt
                    SkullKingNumberGrid(
                        maxSelectable = cardsDealt,
                        activeValue = entry.bid,
                        targetBidHint = null,
                        isTricksPhase = false,
                        isExactHit = false,
                        isGlancing = false,
                        onValueSelected = onSetBid
                    )

                    // Rascal's Scoring: per-player Grapeshot vs Cannonball bet selector
                    if (isRascalMode) {
                        PillSegmentedControl(
                            options = listOf(
                                SkullKingRascalBet.GRAPESHOT to stringResource(R.string.skullking_rascal_grapeshot),
                                SkullKingRascalBet.CANNONBALL to stringResource(R.string.skullking_rascal_cannonball)
                            ),
                            selected = entry.rascalBet,
                            onSelect = onSetRascalBet
                        )
                    }
                } else {
                    // Tricks Phase: relative stepper + lock-in chip + collapsible full number grid
                    SkullKingStepperRow(
                        maxTricks = maxTricks,
                        value = entry.tricks,
                        targetBid = entry.bid,
                        isExactHit = isExactHit,
                        isGlancing = isGlancing,
                        isGridExpanded = isGridExpanded,
                        onSetValue = onSetTricks,
                        onToggleGrid = onToggleGrid
                    )

                    AnimatedVisibility(visible = isGridExpanded) {
                        SkullKingNumberGrid(
                            maxSelectable = maxTricks,
                            activeValue = entry.tricks,
                            targetBidHint = entry.bid,
                            isTricksPhase = true,
                            isExactHit = isExactHit,
                            isGlancing = isGlancing,
                            onValueSelected = onSetTricks,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    // Inline Bonus & Wager Row: quick -10 / Bonus Sheet trigger / +10
                    val hasBonusOrWager = entry.hasBonusOrWager
                    val bonusSummaryText = when {
                        entry.totalBonus > 0 && entry.wager > 0 ->
                            "${stringResource(R.string.skullking_bonus_button_active, entry.totalBonus)} · ${
                                stringResource(R.string.skullking_wager_short, entry.wager)
                            }"

                        entry.totalBonus > 0 ->
                            stringResource(R.string.skullking_bonus_button_active, entry.totalBonus)

                        entry.wager > 0 ->
                            "${stringResource(R.string.skullking_bonus_button)} · ${
                                stringResource(R.string.skullking_wager_short, entry.wager)
                            }"

                        else -> stringResource(R.string.skullking_bonus_button)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { onQuickBonusStep(-10) },
                            enabled = entry.totalBonus > 0,
                            modifier = Modifier.size(34.dp),
                            shapes = IconButtonDefaults.shapes()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Surface(
                            onClick = onOpenBonusSheet,
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp),
                            shape = CircleShape,
                            color = if (hasBonusOrWager) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (hasBonusOrWager) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (hasBonusOrWager) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = bonusSummaryText,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = { onQuickBonusStep(+10) },
                            enabled = entry.totalBonus < SkullKingController.MAX_TOTAL_BONUS,
                            modifier = Modifier.size(34.dp),
                            shapes = IconButtonDefaults.shapes()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkullKingNumberGrid(
    maxSelectable: Int,
    activeValue: Int?,
    targetBidHint: Int?,
    isTricksPhase: Boolean,
    isExactHit: Boolean,
    isGlancing: Boolean,
    onValueSelected: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val values = (0..maxSelectable).toList()
    if (values.size <= GRID_COLUMNS) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            values.forEach { value ->
                val isSelected = activeValue == value
                val isBidMatch = targetBidHint == value
                SkullKingNumberTile(
                    value = value,
                    selected = isSelected,
                    isTargetBid = isBidMatch,
                    isTricksPhase = isTricksPhase,
                    isExactHit = isExactHit && isSelected,
                    isGlancing = isGlancing && isSelected,
                    onClick = { onValueSelected(if (isSelected) null else value) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        val rows = values.chunked(GRID_COLUMNS)
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            rows.forEach { rowValues ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowValues.forEach { value ->
                        val isSelected = activeValue == value
                        val isBidMatch = targetBidHint == value
                        SkullKingNumberTile(
                            value = value,
                            selected = isSelected,
                            isTargetBid = isBidMatch,
                            isTricksPhase = isTricksPhase,
                            isExactHit = isExactHit && isSelected,
                            isGlancing = isGlancing && isSelected,
                            onClick = { onValueSelected(if (isSelected) null else value) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(GRID_COLUMNS - rowValues.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

internal fun skullKingStepperNextUp(
    maxTricks: Int,
    value: Int?,
    targetBid: Int?
): Int? {
    val base = value ?: targetBid ?: 0
    val next = base + 1
    return next.takeIf { it in 0..maxTricks }
}

internal fun skullKingStepperNextDown(
    maxTricks: Int,
    value: Int?,
    targetBid: Int?
): Int? {
    val base = value ?: targetBid ?: 0
    val next = (base - 1).coerceAtMost(maxTricks)
    return next.takeIf { it >= 0 }
}

internal fun skullKingStepperPillText(
    value: Int?,
    targetBid: Int?
): String {
    if (targetBid != null) {
        if (value == null) return "0"
        val diff = value - targetBid
        return if (diff >= 0) "+$diff" else diff.toString()
    }
    return (value ?: 0).toString()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkullKingStepperRow(
    maxTricks: Int,
    value: Int?,
    targetBid: Int?,
    isExactHit: Boolean,
    isGlancing: Boolean,
    isGridExpanded: Boolean,
    onSetValue: (Int?) -> Unit,
    onToggleGrid: () -> Unit
) {
    val lockInTarget = targetBid ?: 0
    val lockInEnabled = lockInTarget in 0..maxTricks
    val isLockedInToTarget = value == lockInTarget && lockInEnabled

    val upTarget = skullKingStepperNextUp(maxTricks = maxTricks, value = value, targetBid = targetBid)
    val downTarget = skullKingStepperNextDown(maxTricks = maxTricks, value = value, targetBid = targetBid)
    val pillText = skullKingStepperPillText(value = value, targetBid = targetBid)

    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val pillBg by animateColorAsState(
        targetValue = when {
            value == null -> MaterialTheme.colorScheme.surfaceContainerHigh
            isExactHit -> MaterialTheme.colorScheme.secondaryContainer
            isGlancing -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.errorContainer
        },
        animationSpec = effectsSpec,
        label = "skStepperPillBg"
    )
    val pillBorder by animateColorAsState(
        targetValue = when {
            value == null -> MaterialTheme.colorScheme.outlineVariant
            isExactHit -> MaterialTheme.colorScheme.secondary
            isGlancing -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.error
        },
        animationSpec = effectsSpec,
        label = "skStepperPillBorder"
    )
    val pillFg by animateColorAsState(
        targetValue = when {
            value == null -> MaterialTheme.colorScheme.onSurfaceVariant
            isExactHit -> MaterialTheme.colorScheme.onSecondaryContainer
            isGlancing -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onErrorContainer
        },
        animationSpec = effectsSpec,
        label = "skStepperPillFg"
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (isGridExpanded) 180f else 0f,
        label = "skGridArrowRotation"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Lock-in exact bid button
        Surface(
            onClick = {
                if (lockInEnabled) {
                    onSetValue(if (isLockedInToTarget) null else lockInTarget)
                }
            },
            enabled = lockInEnabled,
            modifier = Modifier
                .height(40.dp)
                .alpha(if (lockInEnabled) 1f else 0.35f),
            shape = CircleShape,
            color = if (isLockedInToTarget) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = if (isLockedInToTarget) {
                MaterialTheme.colorScheme.onSecondary
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isLockedInToTarget) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.skullking_hit_bid_chip, lockInTarget),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = lockInTarget.toString(),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Tactile - / Center Pill / + Stepper
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalIconButton(
                onClick = { downTarget?.let { onSetValue(it) } },
                enabled = downTarget != null,
                modifier = Modifier.size(40.dp),
                shapes = IconButtonDefaults.shapes()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            Surface(
                onClick = {
                    if (value == null && lockInEnabled) {
                        onSetValue(lockInTarget)
                    }
                },
                enabled = value == null && lockInEnabled,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = CircleShape,
                color = pillBg,
                border = BorderStroke(
                    width = if (value != null) 1.5.dp else 1.dp,
                    color = pillBorder
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = pillText,
                        style = if (value != null) {
                            MaterialTheme.typography.titleMediumEmphasized
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        color = pillFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            FilledTonalIconButton(
                onClick = { upTarget?.let { onSetValue(it) } },
                enabled = upTarget != null,
                modifier = Modifier.size(40.dp),
                shapes = IconButtonDefaults.shapes()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Grid expand button
        Surface(
            onClick = onToggleGrid,
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = if (isGridExpanded) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isGridExpanded) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isGridExpanded) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(
                        if (isGridExpanded) R.string.skullking_hide_numbers else R.string.skullking_all_numbers
                    ),
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = arrowRotation }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkullKingNumberTile(
    value: Int,
    selected: Boolean,
    isTargetBid: Boolean,
    isTricksPhase: Boolean,
    isExactHit: Boolean,
    isGlancing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = when {
            selected && isTricksPhase && isExactHit -> MaterialTheme.colorScheme.secondary
            selected && isTricksPhase && isGlancing -> MaterialTheme.colorScheme.tertiary
            selected && isTricksPhase -> MaterialTheme.colorScheme.error
            selected -> MaterialTheme.colorScheme.primary
            isTargetBid && isTricksPhase -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = effectsSpec,
        label = "skTileBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            selected && isTricksPhase && isExactHit -> MaterialTheme.colorScheme.onSecondary
            selected && isTricksPhase && isGlancing -> MaterialTheme.colorScheme.onTertiary
            selected && isTricksPhase -> MaterialTheme.colorScheme.onError
            selected -> MaterialTheme.colorScheme.onPrimary
            isTargetBid && isTricksPhase -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "skTileFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && isTricksPhase && isExactHit -> MaterialTheme.colorScheme.secondary
            selected && isTricksPhase && isGlancing -> MaterialTheme.colorScheme.tertiary
            selected && isTricksPhase -> MaterialTheme.colorScheme.error
            selected -> MaterialTheme.colorScheme.primary
            isTargetBid && isTricksPhase -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = effectsSpec,
        label = "skTileBorder"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 6.dp
            selected -> 14.dp
            else -> 10.dp
        },
        animationSpec = spatialSpec,
        label = "skTileCorner"
    )

    Surface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (selected || (isTargetBid && isTricksPhase)) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 2.dp else 0.dp,
        interactionSource = interactionSource
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = value.toString(),
                style = if (selected) {
                    MaterialTheme.typography.titleMediumEmphasized
                } else {
                    MaterialTheme.typography.titleMedium
                },
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CompactRolePill(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

private fun formatSignedPoints(points: Int): String =
    if (points >= 0) "+$points" else points.toString()
