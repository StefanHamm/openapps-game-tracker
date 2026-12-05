package com.scoredeck.games.wizard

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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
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
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.WifiTethering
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
import androidx.compose.ui.text.style.TextDecoration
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
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

private const val GRID_COLUMNS = 7

internal enum class WizardInputLayout {
    NUMBER_GRID,
    STEPPER_WITH_GRID
}

internal fun wizardInputLayoutFor(phase: WizardRoundPhase): WizardInputLayout = when (phase) {
    WizardRoundPhase.BIDDING -> WizardInputLayout.NUMBER_GRID
    WizardRoundPhase.TRICKS -> WizardInputLayout.STEPPER_WITH_GRID
}

@Composable
fun WizardScreen(
    match: WizardMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, Int, WizardBidRule, WizardGameMode) -> Unit,
    onSetBid: (String, Int?) -> Unit,
    onSetTricks: (String, Int?) -> Unit,
    onSetPhase: (WizardRoundPhase) -> Unit,
    onSetBombedTricks: (Int) -> Unit = {},
    onSetCloudAdjustment: (String, Int) -> Unit = { _, _ -> },
    onSetExtremeSeals: (String, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onToggleBlackMagician: (String) -> Unit = {},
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
        WizardLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        WizardLiveView(
            match = match,
            syncState = syncState,
            onSetBid = onSetBid,
            onSetTricks = onSetTricks,
            onSetPhase = onSetPhase,
            onSetBombedTricks = onSetBombedTricks,
            onSetCloudAdjustment = onSetCloudAdjustment,
            onSetExtremeSeals = onSetExtremeSeals,
            onToggleBlackMagician = onToggleBlackMagician,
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
private fun WizardLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, Int, WizardBidRule, WizardGameMode) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var gameMode by remember { mutableStateOf(WizardGameMode.STANDARD) }
    var bidRule by remember { mutableStateOf(WizardBidRule.STANDARD) }
    var showCustomRoundsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(groups) {
        if (groups.none { it.id == selectedGroupId }) {
            selectedGroupId = groups.firstOrNull()?.id
        }
    }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val playerCount = selectedGroup?.players?.size ?: 4
    val defaultRounds = remember(playerCount, gameMode) {
        WizardController.defaultRoundCount(playerCount, gameMode)
    }
    val roundPresets = remember(playerCount, gameMode) {
        WizardController.roundCountPresets(playerCount, gameMode)
    }
    var selectedRounds by remember(selectedGroupId, defaultRounds) { mutableIntStateOf(defaultRounds) }
    val isCustomRoundCount = selectedRounds !in roundPresets

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.wizard_all_games),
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
                        WizardController.MIN_PLAYERS,
                        WizardController.MAX_PLAYERS
                    )
                )
                MetaPillBadge(text = stringResource(R.string.wizard_launcher_subtitle))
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

                            if (grp.players.size !in WizardController.MIN_PLAYERS..WizardController.MAX_PLAYERS) {
                                Text(
                                    text = stringResource(
                                        R.string.wizard_player_count_note,
                                        grp.players.size,
                                        defaultRounds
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

        // Game Mode Card (Standard / Extended / Extreme)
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
                        text = stringResource(R.string.wizard_mode_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    PillSegmentedControl(
                        options = listOf(
                            WizardGameMode.STANDARD to stringResource(R.string.wizard_mode_standard),
                            WizardGameMode.EXTENDED to stringResource(R.string.wizard_mode_extended),
                            WizardGameMode.EXTREME to stringResource(R.string.wizard_mode_extreme)
                        ),
                        selected = gameMode,
                        onSelect = { gameMode = it }
                    )

                    Text(
                        text = when (gameMode) {
                            WizardGameMode.STANDARD -> stringResource(R.string.wizard_mode_standard_desc)
                            WizardGameMode.EXTENDED -> stringResource(R.string.wizard_mode_extended_desc)
                            WizardGameMode.EXTREME -> stringResource(R.string.wizard_mode_extreme_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Bidding Rule Card (Standard & Extended only)
        if (gameMode != WizardGameMode.EXTREME) {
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
                            text = stringResource(R.string.wizard_bid_rule_section),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        PillSegmentedControl(
                            options = listOf(
                                WizardBidRule.STANDARD to stringResource(R.string.wizard_rule_standard),
                                WizardBidRule.FORBID_EVEN to stringResource(R.string.wizard_rule_forbid_even),
                                WizardBidRule.FORBID_EVEN_AFTER_ROUND_1 to stringResource(R.string.wizard_rule_forbid_even_r2)
                            ),
                            selected = bidRule,
                            onSelect = { bidRule = it }
                        )

                        Text(
                            text = when (bidRule) {
                                WizardBidRule.STANDARD -> stringResource(R.string.wizard_rule_standard_desc)
                                WizardBidRule.FORBID_EVEN -> stringResource(R.string.wizard_rule_forbid_even_desc)
                                WizardBidRule.FORBID_EVEN_AFTER_ROUND_1 -> stringResource(R.string.wizard_rule_forbid_even_r2_desc)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Match Length Card (Presets + Custom Stepper / Numeric Input)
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
                        text = stringResource(R.string.wizard_rounds_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        roundPresets.forEach { count ->
                            val label = if (count == defaultRounds) {
                                stringResource(R.string.wizard_rounds_full, count)
                            } else {
                                stringResource(R.string.wizard_rounds_short, count)
                            }
                            SelectablePillChip(
                                label = label,
                                selected = selectedRounds == count,
                                onClick = { selectedRounds = count }
                            )
                        }
                    }

                    // Custom Max Rounds Stepper + Direct Input Trigger
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.wizard_rounds_custom_label),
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
                                    if (selectedRounds > WizardController.MIN_ROUNDS) {
                                        selectedRounds -= 1
                                    }
                                },
                                enabled = selectedRounds > WizardController.MIN_ROUNDS,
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
                                color = if (isCustomRoundCount) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (isCustomRoundCount) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                border = BorderStroke(
                                    width = if (isCustomRoundCount) 1.5.dp else 1.dp,
                                    color = if (isCustomRoundCount) {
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
                                        text = selectedRounds.toString(),
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.wizard_rounds_custom_dialog_title),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    if (selectedRounds < WizardController.MAX_CUSTOM_ROUNDS) {
                                        selectedRounds += 1
                                    }
                                },
                                enabled = selectedRounds < WizardController.MAX_CUSTOM_ROUNDS,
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

                    Text(
                        text = if (gameMode == WizardGameMode.EXTREME) {
                            stringResource(R.string.wizard_rounds_hint_extreme, selectedRounds)
                        } else {
                            stringResource(R.string.wizard_rounds_hint, selectedRounds)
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
                        onStartMatch(grp, selectedRounds, bidRule, gameMode)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showCustomRoundsDialog) {
        WizardCustomRoundsDialog(
            initialRounds = selectedRounds,
            onConfirm = { custom ->
                selectedRounds = custom
                showCustomRoundsDialog = false
            },
            onDismiss = { showCustomRoundsDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardCustomRoundsDialog(
    initialRounds: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember(initialRounds) { mutableStateOf(initialRounds.toString()) }
    val parsed = inputText.trim().toIntOrNull()
    val isValid = parsed != null &&
        parsed in WizardController.MIN_ROUNDS..WizardController.MAX_CUSTOM_ROUNDS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wizard_rounds_custom_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.wizard_rounds_custom_dialog_hint,
                        WizardController.MIN_ROUNDS,
                        WizardController.MAX_CUSTOM_ROUNDS
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        val digitsOnly = raw.filter { it.isDigit() }.take(2)
                        inputText = digitsOnly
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
                text = stringResource(R.string.wizard_rounds_apply),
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
private fun WizardLiveView(
    match: WizardMatch,
    syncState: LocalSyncUiState,
    onSetBid: (String, Int?) -> Unit,
    onSetTricks: (String, Int?) -> Unit,
    onSetPhase: (WizardRoundPhase) -> Unit,
    onSetBombedTricks: (Int) -> Unit,
    onSetCloudAdjustment: (String, Int) -> Unit,
    onSetExtremeSeals: (String, Int, Int, Int) -> Unit,
    onToggleBlackMagician: (String) -> Unit,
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

    val canEdit = syncState.canEditScores
    val leaders = remember(match.mode, match.previousScores, match.currentEntries, match.history, match.isFinished) {
        match.leaderIds()
    }
    val winners = remember(match.mode, match.isFinished, match.previousScores, match.players) {
        match.winners()
    }
    val displayPlayers = remember(match.mode, match.isFinished, match.players, match.previousScores, match.currentEntries) {
        if (match.isFinished) match.rankedPlayers() else match.players
    }
    val forbiddenDealerBid = remember(match.mode, match.round, match.bidRule, match.currentEntries, match.isFinished) {
        match.forbiddenDealerBid()
    }
    val autoFillCandidate = remember(
        match.mode,
        match.round,
        match.phase,
        match.bombedTricks,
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
                                if (match.isExtremeMode) {
                                    MetaPillBadge(
                                        text = stringResource(R.string.wizard_extreme_lowest_wins_badge)
                                    )
                                } else {
                                    MetaPillBadge(
                                        text = when {
                                            match.isExtendedMode && match.bombedTricks > 0 -> stringResource(
                                                R.string.wizard_cards_bombed_plural,
                                                match.effectiveRoundTricks,
                                                match.bombedTricks
                                            )

                                            match.round == 1 -> stringResource(R.string.wizard_card_single)
                                            else -> stringResource(R.string.wizard_cards_plural, match.round)
                                        }
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.wizard_round_of_total,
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

                    // Active Mode / Rule Badges
                    if (match.mode != WizardGameMode.STANDARD || (!match.isExtremeMode && match.bidRule != WizardBidRule.STANDARD)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (match.mode != WizardGameMode.STANDARD) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = when (match.mode) {
                                            WizardGameMode.STANDARD -> stringResource(R.string.wizard_mode_standard)
                                            WizardGameMode.EXTENDED -> stringResource(R.string.wizard_mode_extended)
                                            WizardGameMode.EXTREME -> stringResource(R.string.wizard_mode_extreme)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (!match.isExtremeMode && match.bidRule != WizardBidRule.STANDARD) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = when (match.bidRule) {
                                            WizardBidRule.STANDARD -> stringResource(R.string.wizard_rule_standard)
                                            WizardBidRule.FORBID_EVEN -> stringResource(R.string.wizard_rule_forbid_even)
                                            WizardBidRule.FORBID_EVEN_AFTER_ROUND_1 -> stringResource(R.string.wizard_rule_forbid_even_r2)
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

                    // Phase Switcher + Live Validation Strip (during active round)
                    if (!match.isFinished) {
                        if (match.isExtremeMode) {
                            WizardExtremeSummaryStrip(match = match)
                        } else {
                            if (canEdit) {
                                PillSegmentedControl(
                                    options = listOf(
                                        WizardRoundPhase.BIDDING to stringResource(R.string.wizard_phase_bids),
                                        WizardRoundPhase.TRICKS to stringResource(R.string.wizard_phase_tricks)
                                    ),
                                    selected = match.phase,
                                    onSelect = { targetPhase -> onSetPhase(targetPhase) }
                                )
                            }

                            WizardRoundSummaryStrip(
                                match = match,
                                canEdit = canEdit,
                                forbiddenDealerBid = forbiddenDealerBid,
                                autoFillCandidate = if (canEdit) autoFillCandidate else null,
                                onAutoFillRemaining = { playerId, value -> onSetTricks(playerId, value) },
                                onSetBombedTricks = onSetBombedTricks
                            )
                        }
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
                                if (match.isExtremeMode || match.phase == WizardRoundPhase.TRICKS) {
                                    PrimaryPillButton(
                                        text = if (match.isFinalRound) {
                                            stringResource(R.string.wizard_finish_game)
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
                                        text = stringResource(R.string.wizard_enter_tricks),
                                        icon = Icons.Rounded.FastForward,
                                        enabled = match.canProceedToTricks,
                                        onClick = { onSetPhase(WizardRoundPhase.TRICKS) },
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

        // Winner Banner (after final round is completed)
        if (match.isFinished && winners.isNotEmpty()) {
            item {
                val winnerNames = winners.joinToString(", ") { it.name }
                val winningScore = match.totalScore(winners.first().id)
                val titleText = if (winners.size > 1) {
                    stringResource(R.string.wizard_winner_tie_title, winnerNames)
                } else {
                    stringResource(CoreR.string.game_winner_title, winnerNames)
                }
                val subtitleText = if (match.isExtremeMode) {
                    stringResource(R.string.wizard_extreme_winner_subtitle, winningScore, match.totalRounds)
                } else {
                    stringResource(R.string.wizard_winner_subtitle, winningScore, match.totalRounds)
                }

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

            if (match.isExtremeMode) {
                val otherBlackSeals = match.players
                    .filter { it.id != player.id }
                    .sumOf { match.entryOf(it.id).blackSeals }
                WizardExtremePlayerCard(
                    rank = rank,
                    player = player,
                    isFinished = match.isFinished,
                    totalScore = totalScore,
                    roundPenalty = roundScore ?: 0,
                    entry = entry,
                    otherBlackSeals = otherBlackSeals,
                    cleanRoundsCount = match.cleanExtremeRoundsCount(player.id),
                    completedRoundsCount = match.completedRoundCount,
                    isLeader = isLeader,
                    isDealer = isDealer,
                    canEdit = canEdit,
                    onSetSeals = { c, b, w -> onSetExtremeSeals(player.id, c, b, w) },
                    onToggleBlackMagician = { onToggleBlackMagician(player.id) }
                )
            } else {
                val isFirstBidder = !match.isFinished &&
                    match.phase == WizardRoundPhase.BIDDING &&
                    player.id == match.firstBidderId &&
                    match.players.size > 1
                val playerForbiddenBid = if (isDealer) forbiddenDealerBid else null
                val isGridExpanded = expandedGridPlayerId == player.id

                WizardPlayerCard(
                    rank = rank,
                    player = player,
                    round = match.round,
                    maxTricks = match.effectiveRoundTricks,
                    isExtendedMode = match.isExtendedMode,
                    phase = match.phase,
                    isFinished = match.isFinished,
                    totalScore = totalScore,
                    roundScore = roundScore,
                    entry = entry,
                    exactHitsCount = match.exactHitsCount(player.id),
                    scoredRoundsCount = match.scoredRoundsCount(player.id),
                    isLeader = isLeader,
                    isDealer = isDealer,
                    isFirstBidder = isFirstBidder,
                    forbiddenBid = playerForbiddenBid,
                    canCloudMinus = match.canAdjustCloud(player.id, -1),
                    canCloudPlus = match.canAdjustCloud(player.id, +1),
                    isGridExpanded = isGridExpanded,
                    canEdit = canEdit,
                    onToggleGrid = {
                        expandedGridPlayerId = if (isGridExpanded) null else player.id
                    },
                    onSetBid = { bid -> onSetBid(player.id, bid) },
                    onSetTricks = { tricks -> onSetTricks(player.id, tricks) },
                    onAdjustCloud = { delta ->
                        onSetCloudAdjustment(player.id, entry.cloudAdjustment + delta)
                    }
                )
            }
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
                                            text = stringResource(CoreR.string.game_round_label, rec.roundNumber),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                        if (rec.bombedTricks > 0) {
                                            CompactRolePill(
                                                label = stringResource(
                                                    R.string.wizard_bomb_count_badge,
                                                    rec.bombedTricks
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
                                            if (match.isExtremeMode) {
                                                val isClean = delta == 0
                                                val rolePrefix = if (e?.isBlackMagician == true) "★ " else ""
                                                val penaltyLabel = if (delta == 0) "0" else "+$delta"
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isClean) {
                                                        MaterialTheme.colorScheme.secondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.errorContainer
                                                    }
                                                ) {
                                                    Text(
                                                        text = "${p.name}: $rolePrefix($penaltyLabel)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isClean) {
                                                            MaterialTheme.colorScheme.onSecondaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onErrorContainer
                                                        },
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                    )
                                                }
                                            } else {
                                                val isHit = e?.isExactHit == true
                                                val btText = if (e?.effectiveBid != null && e.tricks != null) {
                                                    val cloudMark = if (e.cloudAdjustment != 0) "*" else ""
                                                    "${e.effectiveBid}$cloudMark/${e.tricks} "
                                                } else {
                                                    ""
                                                }
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isHit) {
                                                        MaterialTheme.colorScheme.secondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.errorContainer
                                                    }
                                                ) {
                                                    Text(
                                                        text = "${p.name}: $btText(${formatSignedPoints(delta)})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isHit) {
                                                            MaterialTheme.colorScheme.onSecondaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onErrorContainer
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
private fun WizardExtremeSummaryStrip(
    match: WizardMatch
) {
    val blackMagicianName = match.players.firstOrNull { it.id == match.blackMagicianId }?.name

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MetaPillBadge(text = stringResource(R.string.wizard_extreme_seal_legend))
        Surface(
            shape = CircleShape,
            color = if (match.totalExtremeBlackSeals > 0) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ) {
            Text(
                text = stringResource(
                    R.string.wizard_extreme_summary_black_seals,
                    match.totalExtremeBlackSeals
                ),
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = if (match.totalExtremeBlackSeals > 0) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        if (blackMagicianName != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Text(
                    text = stringResource(R.string.wizard_extreme_summary_magician, blackMagicianName),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardRoundSummaryStrip(
    match: WizardMatch,
    canEdit: Boolean,
    forbiddenDealerBid: Int?,
    autoFillCandidate: Pair<WizardPlayer, Int>?,
    onAutoFillRemaining: (String, Int) -> Unit,
    onSetBombedTricks: (Int) -> Unit
) {
    val dealerName = match.players.firstOrNull { it.id == match.dealerId }?.name

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (match.phase) {
            WizardRoundPhase.BIDDING -> {
                val missingBids = match.players.size - match.enteredBidCount
                val diff = match.bidDifferenceFromRound
                val statusBg: Color
                val statusFg: Color
                val statusLabel: String
                when {
                    match.hasEvenBidViolation -> {
                        statusBg = MaterialTheme.colorScheme.errorContainer
                        statusFg = MaterialTheme.colorScheme.onErrorContainer
                        statusLabel = stringResource(R.string.wizard_bids_even_forbidden, match.round)
                    }

                    !match.allBidsEntered -> {
                        statusBg = MaterialTheme.colorScheme.surfaceContainerHigh
                        statusFg = MaterialTheme.colorScheme.onSurfaceVariant
                        statusLabel = stringResource(R.string.wizard_bids_remaining, missingBids)
                    }

                    diff > 0 -> {
                        statusBg = MaterialTheme.colorScheme.primaryContainer
                        statusFg = MaterialTheme.colorScheme.onPrimaryContainer
                        statusLabel = stringResource(R.string.wizard_bids_over, diff)
                    }

                    diff < 0 -> {
                        statusBg = MaterialTheme.colorScheme.tertiaryContainer
                        statusFg = MaterialTheme.colorScheme.onTertiaryContainer
                        statusLabel = stringResource(R.string.wizard_bids_under, diff)
                    }

                    else -> {
                        statusBg = MaterialTheme.colorScheme.secondaryContainer
                        statusFg = MaterialTheme.colorScheme.onSecondaryContainer
                        statusLabel = stringResource(R.string.wizard_bids_even)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetaPillBadge(
                        text = stringResource(R.string.wizard_bids_total, match.totalBids, match.round)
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
                    if (forbiddenDealerBid != null && dealerName != null && !match.hasEvenBidViolation) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.wizard_dealer_forbidden_hint,
                                    dealerName,
                                    forbiddenDealerBid
                                ),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            WizardRoundPhase.TRICKS -> {
                val rem = match.remainingTricks
                val statusBg: Color
                val statusFg: Color
                val statusLabel: String
                when {
                    rem < 0 -> {
                        statusBg = MaterialTheme.colorScheme.errorContainer
                        statusFg = MaterialTheme.colorScheme.onErrorContainer
                        statusLabel = stringResource(R.string.wizard_tricks_too_many, -rem)
                    }

                    match.canCommitRound -> {
                        statusBg = MaterialTheme.colorScheme.secondaryContainer
                        statusFg = MaterialTheme.colorScheme.onSecondaryContainer
                        statusLabel = stringResource(R.string.wizard_tricks_ready)
                    }

                    else -> {
                        statusBg = MaterialTheme.colorScheme.surfaceContainerHigh
                        statusFg = MaterialTheme.colorScheme.onSurfaceVariant
                        statusLabel = stringResource(R.string.wizard_tricks_remaining, rem)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetaPillBadge(
                        text = stringResource(
                            R.string.wizard_tricks_total,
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
                                        R.string.wizard_autofill_remaining,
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

                // Wizard Extended: Bomb counter row (destroys trick(s) from the round total)
                if (match.isExtendedMode && (canEdit || match.bombedTricks > 0)) {
                    Surface(
                        shape = CircleShape,
                        color = if (match.bombedTricks > 0) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (match.bombedTricks > 0) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (match.bombedTricks > 0) {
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Whatshot,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (match.bombedTricks > 0) {
                                        stringResource(R.string.wizard_bomb_count_badge, match.bombedTricks)
                                    } else {
                                        stringResource(R.string.wizard_bomb_label)
                                    },
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (canEdit) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilledTonalIconButton(
                                        onClick = { onSetBombedTricks(match.bombedTricks - 1) },
                                        enabled = match.bombedTricks > 0,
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
                                        text = match.bombedTricks.toString(),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    FilledTonalIconButton(
                                        onClick = { onSetBombedTricks(match.bombedTricks + 1) },
                                        enabled = match.bombedTricks < match.round,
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
private fun WizardExtremePlayerCard(
    rank: Int,
    player: WizardPlayer,
    isFinished: Boolean,
    totalScore: Int,
    roundPenalty: Int,
    entry: WizardPlayerEntry,
    otherBlackSeals: Int,
    cleanRoundsCount: Int,
    completedRoundsCount: Int,
    isLeader: Boolean,
    isDealer: Boolean,
    canEdit: Boolean,
    onSetSeals: (Int, Int, Int) -> Unit,
    onToggleBlackMagician: () -> Unit
) {
    val isCleanNow = !isFinished && roundPenalty == 0
    val hasPenaltyNow = !isFinished && roundPenalty > 0
    val borderColor = when {
        entry.isBlackMagician && !isFinished -> MaterialTheme.colorScheme.tertiary
        hasPenaltyNow -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        isLeader -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (entry.isBlackMagician || hasPenaltyNow || isLeader) 1.5.dp else 1.dp,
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
                                label = stringResource(R.string.wizard_dealer_badge),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (!isFinished && entry.isBlackMagician) {
                            CompactRolePill(
                                label = stringResource(R.string.wizard_extreme_black_magician),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    val statusText: String
                    val statusColor: Color
                    when {
                        isFinished -> {
                            statusText = stringResource(
                                R.string.wizard_extreme_clean_summary,
                                cleanRoundsCount,
                                completedRoundsCount
                            )
                            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        entry.isBlackMagician -> {
                            statusText = stringResource(
                                R.string.wizard_extreme_black_magician_active,
                                otherBlackSeals,
                                roundPenalty
                            )
                            statusColor = if (roundPenalty == 0) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        }

                        isCleanNow -> {
                            statusText = stringResource(R.string.wizard_extreme_clean_round)
                            statusColor = MaterialTheme.colorScheme.secondary
                        }

                        else -> {
                            statusText = stringResource(R.string.wizard_extreme_penalty_points, roundPenalty)
                            statusColor = MaterialTheme.colorScheme.error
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
                        isFinished && isLeader -> MaterialTheme.colorScheme.secondary
                        totalScore == 0 -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Extreme Input Controls
            if (!isFinished && canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!entry.isBlackMagician) {
                        WizardExtremeSealTile(
                            label = stringResource(R.string.wizard_extreme_colored_seal),
                            pointsLabel = "×${WizardController.EXTREME_COLORED_SEAL_PENALTY}",
                            count = entry.coloredSeals,
                            dotColor = MaterialTheme.colorScheme.primary,
                            onDecrement = {
                                onSetSeals(entry.coloredSeals - 1, entry.blackSeals, entry.whiteSeals)
                            },
                            onIncrement = {
                                onSetSeals(entry.coloredSeals + 1, entry.blackSeals, entry.whiteSeals)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        WizardExtremeSealTile(
                            label = stringResource(R.string.wizard_extreme_black_seal),
                            pointsLabel = "×${WizardController.EXTREME_BLACK_SEAL_PENALTY}",
                            count = entry.blackSeals,
                            dotColor = MaterialTheme.colorScheme.onSurface,
                            onDecrement = {
                                onSetSeals(entry.coloredSeals, entry.blackSeals - 1, entry.whiteSeals)
                            },
                            onIncrement = {
                                onSetSeals(entry.coloredSeals, entry.blackSeals + 1, entry.whiteSeals)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        WizardExtremeSealTile(
                            label = stringResource(R.string.wizard_extreme_white_seal),
                            pointsLabel = "×${WizardController.EXTREME_WHITE_SEAL_PENALTY}",
                            count = entry.whiteSeals,
                            dotColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            dotBorderColor = MaterialTheme.colorScheme.outline,
                            onDecrement = {
                                onSetSeals(entry.coloredSeals, entry.blackSeals, entry.whiteSeals - 1)
                            },
                            onIncrement = {
                                onSetSeals(entry.coloredSeals, entry.blackSeals, entry.whiteSeals + 1)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Black Magician role toggle chip
                Surface(
                    onClick = onToggleBlackMagician,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    color = if (entry.isBlackMagician) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (entry.isBlackMagician) {
                        MaterialTheme.colorScheme.onTertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (entry.isBlackMagician) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.wizard_extreme_black_magician),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardExtremeSealTile(
    label: String,
    pointsLabel: String,
    count: Int,
    dotColor: Color,
    dotBorderColor: Color? = null,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = count > 0
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = dotColor,
                    border = dotBorderColor?.let { BorderStroke(1.dp, it) },
                    modifier = Modifier.size(10.dp)
                ) {}
                Text(
                    text = "$label $pointsLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onDecrement,
                    enabled = count > 0,
                    modifier = Modifier.size(28.dp),
                    shapes = IconButtonDefaults.shapes()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
                FilledTonalIconButton(
                    onClick = onIncrement,
                    enabled = count < WizardController.MAX_EXTREME_SEALS_PER_TYPE,
                    modifier = Modifier.size(28.dp),
                    shapes = IconButtonDefaults.shapes()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardPlayerCard(
    rank: Int,
    player: WizardPlayer,
    round: Int,
    maxTricks: Int,
    isExtendedMode: Boolean,
    phase: WizardRoundPhase,
    isFinished: Boolean,
    totalScore: Int,
    roundScore: Int?,
    entry: WizardPlayerEntry,
    exactHitsCount: Int,
    scoredRoundsCount: Int,
    isLeader: Boolean,
    isDealer: Boolean,
    isFirstBidder: Boolean,
    forbiddenBid: Int?,
    canCloudMinus: Boolean,
    canCloudPlus: Boolean,
    isGridExpanded: Boolean,
    canEdit: Boolean,
    onToggleGrid: () -> Unit,
    onSetBid: (Int?) -> Unit,
    onSetTricks: (Int?) -> Unit,
    onAdjustCloud: (Int) -> Unit
) {
    val isTricksPhase = phase == WizardRoundPhase.TRICKS
    val isExactHit = !isFinished && entry.isExactHit
    val isMiss = !isFinished && entry.isScored && !entry.isExactHit

    val borderColor = when {
        isExactHit -> MaterialTheme.colorScheme.secondary
        isMiss -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        isLeader -> MaterialTheme.colorScheme.tertiary
        isDealer && phase == WizardRoundPhase.BIDDING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val bidDisplayLabel = if (entry.bid != null && entry.cloudAdjustment != 0) {
        stringResource(
            R.string.wizard_bid_adjusted_label,
            entry.bid,
            formatSignedPoints(entry.cloudAdjustment),
            entry.effectiveBid ?: entry.bid
        )
    } else {
        stringResource(R.string.wizard_bid_label, entry.bid ?: 0)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isExactHit || isMiss || isLeader) 1.5.dp else 1.dp,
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
                                label = stringResource(R.string.wizard_dealer_badge),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (isFirstBidder) {
                            CompactRolePill(
                                label = stringResource(R.string.wizard_first_bidder_badge),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    val statusText: String
                    val statusColor: Color
                    when {
                        isFinished -> {
                            statusText = stringResource(
                                R.string.wizard_exact_summary,
                                exactHitsCount,
                                scoredRoundsCount
                            )
                            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        isTricksPhase && roundScore != null -> {
                            statusText = "$bidDisplayLabel • " +
                                "${stringResource(R.string.wizard_tricks_label, entry.tricks ?: 0)} • " +
                                formatSignedPoints(roundScore)
                            statusColor = if (isExactHit) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        }

                        isTricksPhase -> {
                            statusText = "$bidDisplayLabel • " +
                                stringResource(R.string.wizard_pick_tricks)
                            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        entry.bid != null -> {
                            statusText = bidDisplayLabel
                            statusColor = MaterialTheme.colorScheme.primary
                        }

                        forbiddenBid != null -> {
                            statusText = "${stringResource(R.string.wizard_tap_to_bid)} • " +
                                stringResource(R.string.wizard_cannot_bid_badge, forbiddenBid)
                            statusColor = MaterialTheme.colorScheme.error
                        }

                        else -> {
                            statusText = stringResource(R.string.wizard_tap_to_bid)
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

            // Wizard Extended (Cloud): inline ±1 bid adjustment during Tricks phase
            if (!isFinished && canEdit && isExtendedMode && isTricksPhase && entry.bid != null) {
                Surface(
                    shape = CircleShape,
                    color = if (entry.cloudAdjustment != 0) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (entry.cloudAdjustment != 0) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cloud,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.wizard_cloud_label),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { onAdjustCloud(-1) },
                                enabled = canCloudMinus,
                                modifier = Modifier.size(28.dp),
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (entry.cloudAdjustment == 0) {
                                    "0"
                                } else {
                                    formatSignedPoints(entry.cloudAdjustment)
                                },
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                                softWrap = false
                            )
                            FilledTonalIconButton(
                                onClick = { onAdjustCloud(+1) },
                                enabled = canCloudPlus,
                                modifier = Modifier.size(28.dp),
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Input Controls (Active Round + Editable)
            if (!isFinished && canEdit) {
                when (wizardInputLayoutFor(phase)) {
                    WizardInputLayout.NUMBER_GRID -> {
                        // Bidding phase: always show all selectable bid numbers directly
                        WizardNumberGrid(
                            maxSelectable = round,
                            activeValue = entry.bid,
                            forbiddenValue = forbiddenBid,
                            targetBidHint = null,
                            isTricksPhase = false,
                            isExactHit = false,
                            onValueSelected = onSetBid
                        )
                    }

                    WizardInputLayout.STEPPER_WITH_GRID -> {
                        // Tricks phase: +- stepper relative to bid first, with dropdown for full number grid
                        WizardStepperRow(
                            round = maxTricks,
                            value = entry.tricks,
                            forbiddenValue = null,
                            targetBid = entry.effectiveBid,
                            isTricksPhase = true,
                            isExactHit = isExactHit,
                            isGridExpanded = isGridExpanded,
                            onSetValue = onSetTricks,
                            onToggleGrid = onToggleGrid
                        )

                        AnimatedVisibility(visible = isGridExpanded) {
                            WizardNumberGrid(
                                maxSelectable = maxTricks,
                                activeValue = entry.tricks,
                                forbiddenValue = null,
                                targetBidHint = entry.effectiveBid,
                                isTricksPhase = true,
                                isExactHit = isExactHit,
                                onValueSelected = onSetTricks,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardNumberGrid(
    maxSelectable: Int,
    activeValue: Int?,
    forbiddenValue: Int?,
    targetBidHint: Int?,
    isTricksPhase: Boolean,
    isExactHit: Boolean,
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
                val isForbidden = forbiddenValue == value
                val isBidMatch = targetBidHint == value
                WizardNumberTile(
                    value = value,
                    selected = isSelected,
                    forbidden = isForbidden,
                    isTargetBid = isBidMatch,
                    isTricksPhase = isTricksPhase,
                    isExactHit = isExactHit && isSelected,
                    onClick = {
                        if (!isForbidden) {
                            onValueSelected(if (isSelected) null else value)
                        }
                    },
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
                        val isForbidden = forbiddenValue == value
                        val isBidMatch = targetBidHint == value
                        WizardNumberTile(
                            value = value,
                            selected = isSelected,
                            forbidden = isForbidden,
                            isTargetBid = isBidMatch,
                            isTricksPhase = isTricksPhase,
                            isExactHit = isExactHit && isSelected,
                            onClick = {
                                if (!isForbidden) {
                                    onValueSelected(if (isSelected) null else value)
                                }
                            },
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

internal fun wizardStepperNextUp(
    round: Int,
    value: Int?,
    forbiddenValue: Int?,
    targetBid: Int?,
    isTricksPhase: Boolean
): Int? {
    val start = if (isTricksPhase && targetBid != null) {
        (value ?: targetBid) + 1
    } else {
        (value ?: 0) + 1
    }
    return (start..round).firstOrNull { it != forbiddenValue }
}

internal fun wizardStepperNextDown(
    value: Int?,
    forbiddenValue: Int?,
    targetBid: Int?,
    isTricksPhase: Boolean,
    maxValue: Int = Int.MAX_VALUE
): Int? {
    val start = if (isTricksPhase && targetBid != null) {
        ((value ?: targetBid) - 1).coerceAtMost(maxValue)
    } else {
        ((value ?: 0) - 1).coerceAtMost(maxValue)
    }
    return (start downTo 0).firstOrNull { it != forbiddenValue }
}

internal fun wizardStepperPillText(
    value: Int?,
    forbiddenValue: Int?,
    targetBid: Int?,
    isTricksPhase: Boolean
): String {
    if (isTricksPhase && targetBid != null) {
        if (value == null) return "0"
        val diff = value - targetBid
        return if (diff >= 0) "+$diff" else diff.toString()
    }
    if (value == null) {
        return if (forbiddenValue == 0) "—" else "0"
    }
    return value.toString()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardStepperRow(
    round: Int,
    value: Int?,
    forbiddenValue: Int?,
    targetBid: Int?,
    isTricksPhase: Boolean,
    isExactHit: Boolean,
    isGridExpanded: Boolean,
    onSetValue: (Int?) -> Unit,
    onToggleGrid: () -> Unit
) {
    val isRelativeTricks = isTricksPhase && targetBid != null
    val lockInTarget = if (isRelativeTricks) targetBid else 0
    val lockInEnabled = if (isRelativeTricks) {
        lockInTarget in 0..round
    } else {
        forbiddenValue != 0
    }
    val isLockedInToTarget = value == lockInTarget && lockInEnabled

    val upTarget = wizardStepperNextUp(
        round = round,
        value = value,
        forbiddenValue = forbiddenValue,
        targetBid = targetBid,
        isTricksPhase = isTricksPhase
    )
    val downTarget = wizardStepperNextDown(
        value = value,
        forbiddenValue = forbiddenValue,
        targetBid = targetBid,
        isTricksPhase = isTricksPhase,
        maxValue = round
    )

    val pillText = wizardStepperPillText(
        value = value,
        forbiddenValue = forbiddenValue,
        targetBid = targetBid,
        isTricksPhase = isTricksPhase
    )

    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val pillBg by animateColorAsState(
        targetValue = when {
            value == null -> MaterialTheme.colorScheme.surfaceContainerHigh
            isTricksPhase && isExactHit -> MaterialTheme.colorScheme.secondaryContainer
            isTricksPhase -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = effectsSpec,
        label = "wizStepperPillBg"
    )
    val pillBorder by animateColorAsState(
        targetValue = when {
            value == null -> MaterialTheme.colorScheme.outlineVariant
            isTricksPhase && isExactHit -> MaterialTheme.colorScheme.secondary
            isTricksPhase -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = effectsSpec,
        label = "wizStepperPillBorder"
    )
    val pillFg by animateColorAsState(
        targetValue = when {
            value == null -> MaterialTheme.colorScheme.onSurfaceVariant
            isTricksPhase && isExactHit -> MaterialTheme.colorScheme.onSecondaryContainer
            isTricksPhase -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = effectsSpec,
        label = "wizStepperPillFg"
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (isGridExpanded) 180f else 0f,
        label = "wizGridArrowRotation"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Lock-in button: locks in the called bid in Tricks phase, or 0 in Bidding phase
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
            color = when {
                isLockedInToTarget && isRelativeTricks -> MaterialTheme.colorScheme.secondary
                isLockedInToTarget -> MaterialTheme.colorScheme.primary
                isRelativeTricks -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = when {
                isLockedInToTarget && isRelativeTricks -> MaterialTheme.colorScheme.onSecondary
                isLockedInToTarget -> MaterialTheme.colorScheme.onPrimary
                isRelativeTricks -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurface
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isLockedInToTarget && isRelativeTricks -> MaterialTheme.colorScheme.secondary
                    isLockedInToTarget -> MaterialTheme.colorScheme.primary
                    isRelativeTricks -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (lockInEnabled) Icons.Rounded.Check else Icons.Rounded.Block,
                    contentDescription = if (isRelativeTricks) {
                        stringResource(R.string.wizard_hit_bid_chip, lockInTarget)
                    } else {
                        null
                    },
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

        // Tactile - / Center Pill (0 / ±offset) / + Stepper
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

        // Icon-only down-arrow collapse button for the full number card grid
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
                        if (isGridExpanded) R.string.wizard_hide_numbers else R.string.wizard_all_numbers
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
private fun WizardNumberTile(
    value: Int,
    selected: Boolean,
    forbidden: Boolean,
    isTargetBid: Boolean,
    isTricksPhase: Boolean,
    isExactHit: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = when {
            forbidden -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            selected && isTricksPhase && isExactHit -> MaterialTheme.colorScheme.secondary
            selected && isTricksPhase -> MaterialTheme.colorScheme.error
            selected -> MaterialTheme.colorScheme.primary
            isTargetBid && isTricksPhase -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = effectsSpec,
        label = "wizTileBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            forbidden -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
            selected && isTricksPhase && isExactHit -> MaterialTheme.colorScheme.onSecondary
            selected && isTricksPhase -> MaterialTheme.colorScheme.onError
            selected -> MaterialTheme.colorScheme.onPrimary
            isTargetBid && isTricksPhase -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "wizTileFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            forbidden -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            selected && isTricksPhase && isExactHit -> MaterialTheme.colorScheme.secondary
            selected && isTricksPhase -> MaterialTheme.colorScheme.error
            selected -> MaterialTheme.colorScheme.primary
            isTargetBid && isTricksPhase -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = effectsSpec,
        label = "wizTileBorder"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 6.dp
            selected -> 14.dp
            else -> 10.dp
        },
        animationSpec = spatialSpec,
        label = "wizTileCorner"
    )

    Surface(
        onClick = onClick,
        enabled = !forbidden,
        modifier = modifier
            .height(42.dp)
            .alpha(if (forbidden) 0.55f else 1f),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (selected || (isTargetBid && isTricksPhase)) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 2.dp else 0.dp,
        interactionSource = interactionSource
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (forbidden) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            textDecoration = TextDecoration.LineThrough
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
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
