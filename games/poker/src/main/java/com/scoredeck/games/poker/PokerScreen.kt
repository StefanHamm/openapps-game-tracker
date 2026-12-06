package com.scoredeck.games.poker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.LiveStatsChip
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PlayerOrderPreviewSection
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton
import kotlinx.coroutines.delay

@Composable
fun PokerScreen(
    match: PokerMatch?,
    canUndo: Boolean,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, Int, Int, Int, Int) -> Unit,
    onAdjustChips: (String, Int) -> Unit,
    onSetExactChips: (String, Int) -> Unit,
    onRebuy: (String, Int) -> Unit,
    onAdjustBuyIn: (String, Int) -> Unit,
    onAdjustHandsWon: (String, Int) -> Unit,
    onToggleSittingOut: (String) -> Unit,
    onNextDealer: () -> Unit,
    onSetDealer: (String) -> Unit,
    onSetBlinds: (Int, Int, Int) -> Unit,
    onSetChipUnit: (Int) -> Unit,
    onApplySidePot: (List<PotContributionInput>, Map<Int, List<String>>, Int, Boolean) -> Unit,
    onApplyQuickSplit: (Int, List<String>, Boolean) -> Unit,
    onUndo: () -> Unit,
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
        PokerLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
    } else {
        PokerLiveView(
            match = match,
            canUndo = canUndo,
            syncState = syncState,
            onAdjustChips = onAdjustChips,
            onSetExactChips = onSetExactChips,
            onRebuy = onRebuy,
            onAdjustHandsWon = onAdjustHandsWon,
            onToggleSittingOut = onToggleSittingOut,
            onNextDealer = onNextDealer,
            onSetDealer = onSetDealer,
            onSetBlinds = onSetBlinds,
            onSetChipUnit = onSetChipUnit,
            onApplySidePot = onApplySidePot,
            onApplyQuickSplit = onApplyQuickSplit,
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
private fun PokerLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, Int, Int, Int, Int) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?,
    onUpdateGroupOrder: (String, List<String>) -> Unit
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var startingStack by remember { mutableIntStateOf(PokerRules.DEFAULT_STARTING_STACK) }
    var customStackText by remember { mutableStateOf("") }
    var selectedBlinds by remember { mutableStateOf(PokerRules.DEFAULT_SMALL_BLIND to PokerRules.DEFAULT_BIG_BLIND) }
    var chipUnit by remember { mutableIntStateOf(PokerRules.DEFAULT_CHIP_UNIT) }

    LaunchedEffect(groups) {
        if (groups.none { it.id == selectedGroupId }) {
            selectedGroupId = groups.firstOrNull()?.id
        }
    }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val validPlayerCount = selectedGroup != null &&
        selectedGroup.players.size in PokerRules.MIN_PLAYERS..PokerRules.MAX_PLAYERS
    val effectiveStack = customStackText.toIntOrNull()?.coerceAtLeast(0) ?: startingStack

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.poker_all_games),
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onSwitchGame,
                    height = 38.dp
                )
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetaPillBadge(
                    text = stringResource(
                        CoreR.string.game_player_range_badge,
                        PokerRules.MIN_PLAYERS,
                        PokerRules.MAX_PLAYERS
                    )
                )
                MetaPillBadge(
                    text = stringResource(R.string.poker_stack_badge, effectiveStack)
                )
                MetaPillBadge(
                    text = stringResource(R.string.poker_blinds_badge, selectedBlinds.first, selectedBlinds.second)
                )
            }
        }

        // Group picker card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(CoreR.string.game_choose_group),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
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
                                    selected = group.id == selectedGroupId,
                                    leadingDotColor = Color(group.accentColorHex),
                                    onClick = { selectedGroupId = group.id }
                                )
                            }
                        }

                        if (selectedGroup != null && !validPlayerCount) {
                            Text(
                                text = stringResource(R.string.poker_player_count, selectedGroup.players.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        if (selectedGroup != null && selectedGroup.players.size >= 2) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            PlayerOrderPreviewSection(
                                group = selectedGroup,
                                onSaveOrder = { orderedIds ->
                                    onUpdateGroupOrder(selectedGroup.id, orderedIds)
                                },
                                title = stringResource(R.string.poker_seating_order_title),
                                sheetSubtitle = stringResource(R.string.poker_seating_order_hint),
                                roleLabelForIndex = { index, total ->
                                    when {
                                        total == 2 && index == 0 -> stringResource(R.string.poker_role_dealer_sb_short)
                                        total == 2 && index == 1 -> stringResource(R.string.poker_role_bb_short)
                                        index == 0 -> stringResource(R.string.poker_role_dealer_short)
                                        index == 1 -> stringResource(R.string.poker_role_sb_short)
                                        index == 2 -> stringResource(R.string.poker_role_bb_short)
                                        else -> null
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Starting Stack & Blinds setup card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.poker_starting_stack_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PokerRules.STARTING_STACK_PRESETS.forEach { preset ->
                            SelectablePillChip(
                                label = preset.toString(),
                                selected = customStackText.isEmpty() && startingStack == preset,
                                onClick = {
                                    startingStack = preset
                                    customStackText = ""
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customStackText,
                        onValueChange = { customStackText = it.filter(Char::isDigit).take(7) },
                        label = { Text(stringResource(R.string.poker_custom_stack_label)) },
                        placeholder = { Text(startingStack.toString()) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Text(
                        text = stringResource(R.string.poker_blinds_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PokerRules.BLIND_LEVEL_PRESETS.take(5).forEach { pair ->
                            SelectablePillChip(
                                label = "${pair.first} / ${pair.second}",
                                selected = selectedBlinds == pair,
                                onClick = { selectedBlinds = pair }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Text(
                        text = stringResource(R.string.poker_chip_unit_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PokerRules.CHIP_UNIT_PRESETS.forEach { unit ->
                            SelectablePillChip(
                                label = unit.toString(),
                                selected = chipUnit == unit,
                                onClick = { chipUnit = unit }
                            )
                        }
                    }
                }
            }
        }

        // Start button
        item {
            PrimaryPillButton(
                text = stringResource(CoreR.string.game_start_button),
                icon = Icons.Rounded.PlayArrow,
                enabled = validPlayerCount,
                onClick = {
                    val group = selectedGroup ?: return@PrimaryPillButton
                    onStartMatch(
                        group,
                        effectiveStack,
                        selectedBlinds.first,
                        selectedBlinds.second,
                        chipUnit
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PokerLiveView(
    match: PokerMatch,
    canUndo: Boolean,
    syncState: LocalSyncUiState,
    onAdjustChips: (String, Int) -> Unit,
    onSetExactChips: (String, Int) -> Unit,
    onRebuy: (String, Int) -> Unit,
    onAdjustHandsWon: (String, Int) -> Unit,
    onToggleSittingOut: (String) -> Unit,
    onNextDealer: () -> Unit,
    onSetDealer: (String) -> Unit,
    onSetBlinds: (Int, Int, Int) -> Unit,
    onSetChipUnit: (Int) -> Unit,
    onApplySidePot: (List<PotContributionInput>, Map<Int, List<String>>, Int, Boolean) -> Unit,
    onApplyQuickSplit: (Int, List<String>, Boolean) -> Unit,
    onUndo: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit
) {
    val canEdit = !syncState.isGuestViewOnly
    val roles = remember(match.players, match.dealerIndex) { match.seatRoles() }
    val leaders = remember(match.players, match.hasRecordedChanges) { match.leaderIds() }

    var showPotCalculator by remember { mutableStateOf(false) }
    var showSettlement by remember { mutableStateOf(false) }
    var showTools by remember { mutableStateOf(false) }
    var editingSeatId by remember { mutableStateOf<String?>(null) }
    var showEndConfirm by remember { mutableStateOf(false) }
    var historyExpanded by remember { mutableStateOf(false) }

    // Local Blind Level Countdown Timer
    var timerDurationMinutes by remember { mutableIntStateOf(15) }
    var timerRemainingSeconds by remember { mutableIntStateOf(15 * 60) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerRemainingSeconds > 0) {
            delay(1000L)
            timerRemainingSeconds = (timerRemainingSeconds - 1).coerceAtLeast(0)
            if (timerRemainingSeconds == 0) {
                timerRunning = false
            }
        }
    }

    val stepSmall = match.bigBlind.coerceAtLeast(1)
    val stepLarge = (match.bigBlind * 5).coerceAtLeast(stepSmall * 2)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sync status banner if connected
        if (syncState.isActive) {
            item {
                PokerSyncBanner(
                    syncState = syncState,
                    onManage = onOpenLocalSync
                )
            }
        }

        // Top table summary badges
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                val blindsLabel = if (match.ante > 0) {
                    stringResource(R.string.poker_blinds_ante_badge, match.smallBlind, match.bigBlind, match.ante)
                } else {
                    stringResource(R.string.poker_blinds_badge, match.smallBlind, match.bigBlind)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showTools = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = blindsLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Active timer badge (when running or expired)
                if (timerRunning || timerRemainingSeconds != timerDurationMinutes * 60) {
                    val isExpired = timerRemainingSeconds == 0
                    Surface(
                        shape = CircleShape,
                        color = if (isExpired) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showTools = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (isExpired) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                            Text(
                                text = formatTimerClock(timerRemainingSeconds),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isExpired) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Chips on table & balance check pill
                val balanced = match.chipDiscrepancy == 0
                Surface(
                    shape = CircleShape,
                    color = if (balanced) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showSettlement = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (balanced) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (balanced) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                        Text(
                            text = if (balanced) {
                                stringResource(R.string.poker_table_total_badge, match.totalChipsOnTable)
                            } else {
                                stringResource(
                                    R.string.poker_table_mismatch_badge,
                                    match.totalChipsOnTable,
                                    formatSignedChips(match.chipDiscrepancy)
                                )
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (balanced) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (onOpenLiveStats != null && match.hasRecordedChanges) {
                    LiveStatsChip(onClick = onOpenLiveStats)
                }
            }
        }

        // Hero Action Bar: Pot Calculator + Tabletop quick actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryPillButton(
                    text = stringResource(R.string.poker_open_pot_calc),
                    icon = Icons.Rounded.Calculate,
                    onClick = { showPotCalculator = true },
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canEdit) {
                        TonalPillButton(
                            text = stringResource(R.string.poker_next_dealer),
                            icon = Icons.Rounded.Casino,
                            onClick = onNextDealer,
                            height = 38.dp,
                            horizontalPadding = 12.dp
                        )
                    }
                    OutlinedPillButton(
                        text = stringResource(R.string.poker_cash_out_button),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        onClick = { showSettlement = true },
                        height = 38.dp,
                        horizontalPadding = 12.dp
                    )
                    OutlinedPillButton(
                        text = stringResource(R.string.poker_tools_button),
                        icon = Icons.Rounded.Timer,
                        onClick = { showTools = true },
                        height = 38.dp,
                        horizontalPadding = 12.dp
                    )
                    if (canEdit && canUndo) {
                        OutlinedPillButton(
                            text = stringResource(CoreR.string.game_undo),
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            onClick = onUndo,
                            height = 38.dp,
                            horizontalPadding = 12.dp
                        )
                    }
                }
            }
        }

        // Player chip & win counter cards
        items(items = match.players, key = { it.id }) { seat ->
            val role = roles[seat.id]
            val isLeader = seat.id in leaders
            PokerPlayerCard(
                seat = seat,
                role = role,
                isLeader = isLeader,
                canEdit = canEdit,
                stepSmall = stepSmall,
                stepLarge = stepLarge,
                defaultRebuy = match.startingStack.coerceAtLeast(1),
                onAdjustChips = { delta -> onAdjustChips(seat.id, delta) },
                onIncrementWin = { onAdjustHandsWon(seat.id, 1) },
                onQuickRebuy = { onRebuy(seat.id, match.startingStack.coerceAtLeast(1)) },
                onOpenEdit = { if (canEdit) editingSeatId = seat.id }
            )
        }

        // Collapsible Recent Pots card (only shown when calculator pots have been applied)
        if (match.potHistory.isNotEmpty()) {
            item {
                PokerRecentPotsCard(
                    match = match,
                    expanded = historyExpanded,
                    onToggleExpanded = { historyExpanded = !historyExpanded }
                )
            }
        }

        // Session controls footer
        item {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canEdit) {
                    OutlinedPillButton(
                        text = stringResource(CoreR.string.game_reset_scores),
                        icon = Icons.Rounded.Replay,
                        onClick = onRematch,
                        height = 40.dp
                    )
                }
                OutlinedPillButton(
                    text = stringResource(CoreR.string.game_end),
                    icon = Icons.Rounded.Stop,
                    contentColor = MaterialTheme.colorScheme.error,
                    onClick = { showEndConfirm = true },
                    height = 40.dp
                )
            }
        }
    }

    // Pot Calculator Sheet (Side Pots & Split Pots + Quick Split)
    if (showPotCalculator) {
        PokerPotCalculatorSheet(
            match = match,
            canEdit = canEdit,
            onSetChipUnit = onSetChipUnit,
            onApplySidePot = onApplySidePot,
            onApplyQuickSplit = onApplyQuickSplit,
            onDismiss = { showPotCalculator = false }
        )
    }

    // Cash-Out / Settlement Sheet
    if (showSettlement) {
        PokerSettlementSheet(
            match = match,
            canEdit = canEdit,
            onSetExactChips = onSetExactChips,
            onDismiss = { showSettlement = false }
        )
    }

    // Tools Sheet (Blinds, Timer, Hand Rankings)
    if (showTools) {
        PokerToolsSheet(
            match = match,
            canEdit = canEdit,
            timerRemainingSeconds = timerRemainingSeconds,
            timerDurationMinutes = timerDurationMinutes,
            timerRunning = timerRunning,
            onToggleTimer = {
                if (timerRemainingSeconds == 0) {
                    timerRemainingSeconds = timerDurationMinutes * 60
                }
                timerRunning = !timerRunning
            },
            onResetTimer = {
                timerRunning = false
                timerRemainingSeconds = timerDurationMinutes * 60
            },
            onSetTimerDurationMinutes = { mins ->
                timerDurationMinutes = mins
                timerRunning = false
                timerRemainingSeconds = mins * 60
            },
            onSetBlinds = onSetBlinds,
            onDismiss = { showTools = false }
        )
    }

    // Player Edit Dialog
    val editingSeat = editingSeatId?.let { match.seat(it) }
    if (editingSeat != null) {
        val isDealer = roles[editingSeat.id] == PokerSeatRole.DEALER ||
            roles[editingSeat.id] == PokerSeatRole.DEALER_SMALL_BLIND
        PokerPlayerEditDialog(
            seat = editingSeat,
            defaultRebuyAmount = match.startingStack.coerceAtLeast(1),
            isDealer = isDealer,
            onSetExactChips = { exact -> onSetExactChips(editingSeat.id, exact) },
            onRebuy = { amt -> onRebuy(editingSeat.id, amt) },
            onAdjustHandsWon = { delta -> onAdjustHandsWon(editingSeat.id, delta) },
            onSetDealer = { onSetDealer(editingSeat.id) },
            onToggleSittingOut = { onToggleSittingOut(editingSeat.id) },
            onDismiss = { editingSeatId = null }
        )
    }

    // End Session Confirmation Dialog
    if (showEndConfirm) {
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text(stringResource(CoreR.string.game_end_confirm_title)) },
            text = { Text(stringResource(CoreR.string.game_end_confirm_body)) },
            confirmButton = {
                if (match.hasRecordedChanges) {
                    TonalPillButton(
                        text = stringResource(CoreR.string.game_save_and_end),
                        icon = Icons.Rounded.Save,
                        onClick = {
                            showEndConfirm = false
                            onSaveAndEndMatch()
                        }
                    )
                } else {
                    TextButton(
                        onClick = {
                            showEndConfirm = false
                            onEndMatch()
                        }
                    ) {
                        Text(stringResource(CoreR.string.game_end))
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (match.hasRecordedChanges) {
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PokerPlayerCard(
    seat: PokerSeat,
    role: PokerSeatRole?,
    isLeader: Boolean,
    canEdit: Boolean,
    stepSmall: Int,
    stepLarge: Int,
    defaultRebuy: Int,
    onAdjustChips: (Int) -> Unit,
    onIncrementWin: () -> Unit,
    onQuickRebuy: () -> Unit,
    onOpenEdit: () -> Unit
) {
    val netColor = when {
        seat.netProfit > 0 -> MaterialTheme.colorScheme.primary
        seat.netProfit < 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isLeader && !seat.sittingOut) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isLeader && !seat.sittingOut) 1.5.dp else 1.dp,
            color = if (isLeader && !seat.sittingOut) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (seat.sittingOut) 0.62f else 1f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Avatar, Name, Role badge, Wins counter pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerAvatarBadge(
                    name = seat.name,
                    colorHex = seat.colorHex,
                    size = 36.dp
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = seat.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (role != null) {
                            PokerRoleBadge(role = role)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.poker_buyin_count_inline, seat.buyInCount, seat.totalBuyIn),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (seat.sittingOut) {
                            Text(
                                text = stringResource(R.string.poker_sitting_out_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Tappable Wins pill (+1 win on tap when editable!)
                Surface(
                    shape = CircleShape,
                    color = if (seat.handsWon > 0) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = canEdit) { onIncrementWin() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = stringResource(R.string.poker_wins_label),
                            modifier = Modifier.size(14.dp),
                            tint = if (seat.handsWon > 0) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = "${seat.handsWon}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (seat.handsWon > 0) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Middle Row: Tappable Chip Stack + Net Profit/Loss
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = canEdit) { onOpenEdit() }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${seat.chips}",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (seat.isBusted) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                    if (canEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.poker_edit_player_cd),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                val netLabel = when {
                    seat.netProfit == 0 -> stringResource(R.string.poker_net_even)
                    else -> formatSignedChips(seat.netProfit)
                }
                Surface(
                    shape = CircleShape,
                    color = netColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = netLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = netColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Bottom Row: Quick chip adjustments or quick Rebuy when busted
            if (canEdit) {
                if (seat.isBusted) {
                    TonalPillButton(
                        text = stringResource(R.string.poker_rebuy_quick, defaultRebuy),
                        icon = Icons.Rounded.Add,
                        onClick = onQuickRebuy,
                        modifier = Modifier.fillMaxWidth(),
                        height = 38.dp
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickChipDeltaButton(
                            label = "−$stepLarge",
                            enabled = seat.chips > 0,
                            onClick = { onAdjustChips(-stepLarge) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickChipDeltaButton(
                            label = "−$stepSmall",
                            enabled = seat.chips > 0,
                            onClick = { onAdjustChips(-stepSmall) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickChipDeltaButton(
                            label = "+$stepSmall",
                            positive = true,
                            onClick = { onAdjustChips(stepSmall) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickChipDeltaButton(
                            label = "+$stepLarge",
                            positive = true,
                            onClick = { onAdjustChips(stepLarge) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickChipDeltaButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    positive: Boolean = false,
    enabled: Boolean = true
) {
    Surface(
        shape = CircleShape,
        color = if (positive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (positive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PokerRoleBadge(role: PokerSeatRole) {
    val (labelRes, containerColor, contentColor) = when (role) {
        PokerSeatRole.DEALER -> Triple(
            R.string.poker_role_dealer_short,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimary
        )
        PokerSeatRole.DEALER_SMALL_BLIND -> Triple(
            R.string.poker_role_dealer_sb_short,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimary
        )
        PokerSeatRole.SMALL_BLIND -> Triple(
            R.string.poker_role_sb_short,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        PokerSeatRole.BIG_BLIND -> Triple(
            R.string.poker_role_bb_short,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
    }

    Surface(
        shape = CircleShape,
        color = containerColor
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PokerRecentPotsCard(
    match: PokerMatch,
    expanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.poker_recent_pots_title, match.potHistory.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    match.potHistory.asReversed().take(10).forEach { entry ->
                        val winnerNames = entry.winnerIds
                            .mapNotNull { match.seat(it)?.name }
                            .joinToString(" & ")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${entry.handNumber} · $winnerNames",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.potCount > 1 || entry.winnerIds.size > 1) {
                                    val detail = buildList {
                                        if (entry.potCount > 1) add(stringResource(R.string.poker_pots_count_short, entry.potCount))
                                        if (entry.winnerIds.size > 1) add(stringResource(R.string.poker_split_ways_badge, entry.winnerIds.size))
                                    }.joinToString(" · ")
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${entry.totalPot}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PokerSyncBanner(
    syncState: LocalSyncUiState,
    onManage: () -> Unit
) {
    val label = when {
        syncState.isHost -> stringResource(CoreR.string.sync_banner_hosting, syncState.connectedPeers.size)
        syncState.isGuestViewOnly -> stringResource(CoreR.string.sync_banner_view_only, syncState.hostName.orEmpty())
        else -> stringResource(CoreR.string.sync_banner_collab, syncState.hostName.orEmpty())
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onManage)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (syncState.isGuestViewOnly) Icons.Rounded.Visibility else Icons.Rounded.WifiTethering,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(CoreR.string.sync_banner_manage),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
