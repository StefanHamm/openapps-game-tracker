package com.scoredeck.games.skyjo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton
import kotlin.math.abs

private const val SKYJO_MAX_CUSTOM_TARGET = 9_999
private val SKYJO_PRESET_TARGETS = listOf(50, 100, 150, 200)

private enum class SkyjoInputMode {
    QUICK,
    CARDS
}

@Composable
fun SkyjoScreen(
    match: SkyjoMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, Int?, SkyjoVariant, Boolean) -> Unit,
    onSetManualScore: (String, Int?) -> Unit,
    onAddCard: (String, Int) -> Unit,
    onRemoveLastCard: (String) -> Unit,
    onRemoveCardValue: (String, Int) -> Unit,
    onAdjustStarLine3: (String, Int) -> Unit,
    onAdjustStarLine4: (String, Int) -> Unit,
    onMarkClearedZero: (String) -> Unit,
    onClearEntry: (String) -> Unit,
    onToggleFinisher: (String) -> Unit,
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
        SkyjoLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        SkyjoLiveView(
            match = match,
            syncState = syncState,
            onSetManualScore = onSetManualScore,
            onAddCard = onAddCard,
            onRemoveLastCard = onRemoveLastCard,
            onRemoveCardValue = onRemoveCardValue,
            onAdjustStarLine3 = onAdjustStarLine3,
            onAdjustStarLine4 = onAdjustStarLine4,
            onMarkClearedZero = onMarkClearedZero,
            onClearEntry = onClearEntry,
            onToggleFinisher = onToggleFinisher,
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
private fun SkyjoLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, Int?, SkyjoVariant, Boolean) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var targetScore by remember { mutableStateOf<Int?>(SkyjoController.DEFAULT_TARGET_SCORE) }
    var customTargetSelected by remember { mutableStateOf(false) }
    var customTargetText by remember { mutableStateOf("") }
    var variant by remember { mutableStateOf(SkyjoVariant.CLASSIC) }
    var doubleOnTie by remember { mutableStateOf(true) }

    val customTargetScore = customTargetText.toIntOrNull()?.takeIf { it in 1..SKYJO_MAX_CUSTOM_TARGET }
    val effectiveTargetScore = if (customTargetSelected) customTargetScore else targetScore
    val targetReady = !customTargetSelected || customTargetScore != null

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
                    text = stringResource(R.string.skyjo_all_games),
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
                        SkyjoController.MIN_PLAYERS,
                        SkyjoController.MAX_PLAYERS
                    )
                )
                MetaPillBadge(text = stringResource(CoreR.string.game_lowest_wins))
                MetaPillBadge(text = stringResource(R.string.skyjo_launcher_subtitle))
            }
        }

        // Group Selector Card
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
                        }
                    }
                }
            }
        }

        // Edition & Rules Card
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
                        text = stringResource(R.string.skyjo_rules_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    PillSegmentedControl(
                        options = listOf(
                            SkyjoVariant.CLASSIC to stringResource(R.string.skyjo_variant_classic),
                            SkyjoVariant.ACTION to stringResource(R.string.skyjo_variant_action)
                        ),
                        selected = variant,
                        onSelect = { variant = it }
                    )

                    Text(
                        text = when (variant) {
                            SkyjoVariant.CLASSIC -> stringResource(R.string.skyjo_variant_classic_desc)
                            SkyjoVariant.ACTION -> stringResource(R.string.skyjo_variant_action_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.skyjo_double_on_tie),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.skyjo_double_on_tie_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = doubleOnTie,
                            onCheckedChange = { doubleOnTie = it }
                        )
                    }
                }
            }
        }

        // End Threshold (Target Score) Card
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
                        text = stringResource(R.string.skyjo_target_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SKYJO_PRESET_TARGETS.forEach { goal ->
                            SelectablePillChip(
                                label = goal.toString(),
                                selected = !customTargetSelected && targetScore == goal,
                                onClick = {
                                    customTargetSelected = false
                                    targetScore = goal
                                }
                            )
                        }
                        SelectablePillChip(
                            label = stringResource(CoreR.string.game_target_none),
                            selected = !customTargetSelected && targetScore == null,
                            onClick = {
                                customTargetSelected = false
                                targetScore = null
                            }
                        )
                        SelectablePillChip(
                            label = stringResource(CoreR.string.game_custom_points),
                            selected = customTargetSelected,
                            onClick = { customTargetSelected = true }
                        )
                    }
                    AnimatedVisibility(visible = customTargetSelected) {
                        OutlinedTextField(
                            value = customTargetText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(4)
                                customTargetText = when {
                                    digits.isEmpty() -> ""
                                    digits.all { it == '0' } -> "0"
                                    else -> digits.trimStart('0')
                                }
                            },
                            label = { Text(stringResource(R.string.skyjo_target_section)) },
                            placeholder = { Text(SkyjoController.DEFAULT_TARGET_SCORE.toString()) },
                            supportingText = {
                                Text(stringResource(R.string.skyjo_target_custom_hint))
                            },
                            isError = customTargetText.isNotEmpty() && customTargetScore == null,
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            PrimaryPillButton(
                text = stringResource(CoreR.string.game_start_button),
                icon = Icons.Rounded.PlayArrow,
                enabled = selectedGroup != null && targetReady,
                onClick = {
                    selectedGroup?.let {
                        onStartMatch(it, effectiveTargetScore, variant, doubleOnTie)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyjoLiveView(
    match: SkyjoMatch,
    syncState: LocalSyncUiState,
    onSetManualScore: (String, Int?) -> Unit,
    onAddCard: (String, Int) -> Unit,
    onRemoveLastCard: (String) -> Unit,
    onRemoveCardValue: (String, Int) -> Unit,
    onAdjustStarLine3: (String, Int) -> Unit,
    onAdjustStarLine4: (String, Int) -> Unit,
    onMarkClearedZero: (String) -> Unit,
    onClearEntry: (String) -> Unit,
    onToggleFinisher: (String) -> Unit,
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
    var inputMode by remember { mutableStateOf(SkyjoInputMode.QUICK) }

    val canEdit = syncState.canEditScores
    val displayPlayers = remember(match.previousScores, match.players) {
        match.displayOrderedPlayers()
    }
    val leaderIds = remember(
        match.previousScores,
        match.currentEntries,
        match.currentFinisherId,
        match.players,
        match.variant,
        match.doubleOnTie
    ) {
        match.leaderIds()
    }
    val targetReachedRound = remember(
        match.previousScores,
        match.currentEntries,
        match.currentFinisherId,
        match.targetScore,
        match.history,
        match.variant,
        match.doubleOnTie
    ) {
        match.targetReachedRound()
    }
    val winners = remember(targetReachedRound, match.previousScores, match.currentEntries, match.currentFinisherId) {
        match.winners()
    }

    var expandedPlayerId by remember(match.round, match.players) {
        mutableStateOf(displayPlayers.firstOrNull()?.id)
    }

    fun advanceToNextPlayer(currentId: String) {
        val currentIdx = displayPlayers.indexOfFirst { it.id == currentId }
        if (currentIdx < 0) {
            expandedPlayerId = null
            return
        }
        val orderedAfter = displayPlayers.drop(currentIdx + 1) + displayPlayers.take(currentIdx)
        val nextUnentered = orderedAfter.firstOrNull { !match.entryOf(it.id).isEntered }
        expandedPlayerId = when {
            nextUnentered != null -> nextUnentered.id
            currentIdx < displayPlayers.lastIndex -> displayPlayers[currentIdx + 1].id
            else -> null
        }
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

        // Compact Match Header Card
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(CoreR.string.game_round_label, match.round),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        match.targetScore?.let { target ->
                            MetaPillBadge(
                                text = stringResource(CoreR.string.game_target_badge, target)
                            )
                        }
                        MetaPillBadge(text = stringResource(CoreR.string.game_lowest_wins))
                        if (match.variant.hasActionBonuses) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.skyjo_variant_action),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (!match.doubleOnTie) {
                            MetaPillBadge(text = stringResource(R.string.skyjo_tie_safe_badge))
                        }
                    }

                    // One-tap Round Finisher picker
                    if (canEdit) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.skyjo_finisher_prompt),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                displayPlayers.forEach { player ->
                                    val isSelected = match.currentFinisherId == player.id
                                    val isDoubled = isSelected && match.isDoubledInCurrentRound(player.id)
                                    SkyjoFinisherChip(
                                        player = player,
                                        selected = isSelected,
                                        doubled = isDoubled,
                                        onClick = { onToggleFinisher(player.id) }
                                    )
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
                                onClick = {
                                    if (match.hasInProgressEntries) {
                                        showDiscardRound = true
                                    } else {
                                        onPreviousRound()
                                    }
                                },
                                height = 50.dp,
                                horizontalPadding = 10.dp,
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryPillButton(
                                text = stringResource(CoreR.string.game_next_round),
                                icon = Icons.Rounded.FastForward,
                                onClick = {
                                    if (match.playersMissingRoundEntry().isNotEmpty()) {
                                        showIncompleteRound = true
                                    } else {
                                        onNextRound()
                                    }
                                },
                                horizontalPadding = 10.dp,
                                modifier = Modifier.weight(1.06f)
                            )
                        }
                    }
                }
            }
        }

        // Winner Banner
        if (targetReachedRound != null && winners.isNotEmpty() && match.targetScore != null) {
            item {
                val winnerTitle = if (winners.size == 1) {
                    stringResource(CoreR.string.game_winner_title, winners.first().name)
                } else {
                    stringResource(
                        R.string.skyjo_winner_tie_title,
                        winners.joinToString(" & ") { it.name }
                    )
                }
                val winningScore = match.totalScore(winners.first().id)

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
                                text = winnerTitle,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.skyjo_winner_subtitle,
                                    match.targetScore,
                                    targetReachedRound,
                                    winningScore
                                ),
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

        // Input Mode Switcher (Quick Score vs Card Tally)
        if (canEdit) {
            item {
                PillSegmentedControl(
                    options = listOf(
                        SkyjoInputMode.QUICK to stringResource(R.string.skyjo_mode_quick),
                        SkyjoInputMode.CARDS to stringResource(R.string.skyjo_mode_cards)
                    ),
                    selected = inputMode,
                    onSelect = { inputMode = it }
                )
            }
        }

        // Player Score Cards
        items(displayPlayers, key = { player -> player.id }) { player ->
            val entry = match.entryOf(player.id)
            val rawScore = match.rawRoundScore(player.id)
            val roundScore = match.roundScore(player.id)
            val totalScore = match.totalScore(player.id)
            val rank = match.rankOf(player.id)
            val isLeader = player.id in leaderIds
            val isFinisher = match.currentFinisherId == player.id
            val isDoubled = match.isDoubledInCurrentRound(player.id)
            val isProtected = match.isProtectedFromDoubling(player.id)
            val isExpanded = expandedPlayerId == player.id
            val hasOtherUnentered = displayPlayers.any {
                it.id != player.id && !match.entryOf(it.id).isEntered
            }
            val isLastPlayer = displayPlayers.lastOrNull()?.id == player.id
            val showNextLabel = hasOtherUnentered || !isLastPlayer

            SkyjoPlayerCard(
                rank = rank,
                roundNumber = match.round,
                player = player,
                variant = match.variant,
                entry = entry,
                rawScore = rawScore,
                roundScore = roundScore,
                totalScore = totalScore,
                targetScore = match.targetScore,
                isLeader = isLeader,
                isFinisher = isFinisher,
                isDoubled = isDoubled,
                isProtected = isProtected,
                isExpanded = isExpanded,
                canEdit = canEdit,
                inputMode = inputMode,
                showNextLabel = showNextLabel,
                onToggleExpand = {
                    expandedPlayerId = if (isExpanded) null else player.id
                },
                onSetManualScore = { value -> onSetManualScore(player.id, value) },
                onAddCard = { card -> onAddCard(player.id, card) },
                onRemoveLastCard = { onRemoveLastCard(player.id) },
                onRemoveCardValue = { card -> onRemoveCardValue(player.id, card) },
                onAdjustStarLine3 = { delta -> onAdjustStarLine3(player.id, delta) },
                onAdjustStarLine4 = { delta -> onAdjustStarLine4(player.id, delta) },
                onMarkClearedZero = { onMarkClearedZero(player.id) },
                onClearEntry = { onClearEntry(player.id) },
                onToggleFinisher = { onToggleFinisher(player.id) },
                onNextPlayer = { advanceToNextPlayer(player.id) }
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
                                    val finisherName = rec.finisherId?.let { fid ->
                                        match.players.firstOrNull { it.id == fid }?.name
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(CoreR.string.game_round_label, rec.roundNumber),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                        if (finisherName != null) {
                                            Text(
                                                text = "${stringResource(R.string.skyjo_finisher_badge)}: $finisherName",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        match.players.forEach { p ->
                                            val delta = rec.deltas[p.id] ?: 0
                                            val wasDoubled = rec.doubledPlayerId == p.id
                                            val label = buildString {
                                                append("${p.name}: ${formatSignedPoints(delta)}")
                                                if (wasDoubled) append(" ×2")
                                            }
                                            if (wasDoubled) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.errorContainer
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            } else if (delta <= 0) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            } else {
                                                MetaPillBadge(text = label)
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

@Composable
private fun SkyjoFinisherChip(
    player: SkyjoPlayer,
    selected: Boolean,
    doubled: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            doubled -> MaterialTheme.colorScheme.errorContainer
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "finisherChipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            doubled -> MaterialTheme.colorScheme.onErrorContainer
            selected -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "finisherChipFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            doubled -> MaterialTheme.colorScheme.error
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "finisherChipBorder"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bgColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(player.colorHex))
                )
            }
            Text(
                text = if (doubled) "${player.name} ×2" else player.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyjoPlayerCard(
    rank: Int,
    roundNumber: Int,
    player: SkyjoPlayer,
    variant: SkyjoVariant,
    entry: SkyjoRoundEntry,
    rawScore: Int,
    roundScore: Int,
    totalScore: Int,
    targetScore: Int?,
    isLeader: Boolean,
    isFinisher: Boolean,
    isDoubled: Boolean,
    isProtected: Boolean,
    isExpanded: Boolean,
    canEdit: Boolean,
    inputMode: SkyjoInputMode,
    showNextLabel: Boolean,
    onToggleExpand: () -> Unit,
    onSetManualScore: (Int?) -> Unit,
    onAddCard: (Int) -> Unit,
    onRemoveLastCard: () -> Unit,
    onRemoveCardValue: (Int) -> Unit,
    onAdjustStarLine3: (Int) -> Unit,
    onAdjustStarLine4: (Int) -> Unit,
    onMarkClearedZero: () -> Unit,
    onClearEntry: () -> Unit,
    onToggleFinisher: () -> Unit,
    onNextPlayer: () -> Unit
) {
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val overLimit = targetScore != null && targetScore > 0 && totalScore >= targetScore
    val borderColor = when {
        isDoubled || overLimit -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
        isExpanded && canEdit -> MaterialTheme.colorScheme.primary
        isLeader -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if ((isExpanded && canEdit) || isLeader || isDoubled || overLimit) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Player Header Row (tap to expand/collapse)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = canEdit, onClick = onToggleExpand)
                    .padding(vertical = 2.dp),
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
                        if (isFinisher) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = stringResource(R.string.skyjo_finisher_badge),
                                tint = if (isDoubled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    val doubledLabel = stringResource(R.string.skyjo_doubled_badge)
                    val finisherLabel = stringResource(R.string.skyjo_finisher_badge)
                    val safeLabel = stringResource(R.string.skyjo_safe_non_positive)

                    val statusText = when {
                        isDoubled -> "$rawScore × 2 = ${formatSignedPoints(roundScore)} • $doubledLabel"
                        entry.isEntered && isProtected ->
                            "${formatSignedPoints(roundScore)} • $finisherLabel ($safeLabel)"
                        entry.isEntered && isFinisher ->
                            "${formatSignedPoints(roundScore)} • $finisherLabel"
                        entry.isEntered -> formatSignedPoints(roundScore)
                        isExpanded && canEdit -> stringResource(R.string.skyjo_enter_score)
                        canEdit -> stringResource(R.string.skyjo_tap_to_score)
                        else -> "—"
                    }
                    val statusColor = when {
                        isDoubled -> MaterialTheme.colorScheme.error
                        entry.isEntered && roundScore <= 0 -> MaterialTheme.colorScheme.secondary
                        entry.isEntered && roundScore >= 20 -> MaterialTheme.colorScheme.error
                        entry.isEntered -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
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
                        overLimit -> MaterialTheme.colorScheme.error
                        isLeader -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
                if (canEdit) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Collapsed card/badge summary when collapsed or view-only
            if ((!isExpanded || !canEdit) && (entry.cards.isNotEmpty() || entry.starLines3 > 0 || entry.starLines4 > 0 || isDoubled)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    entry.cards.forEach { card ->
                        val palette = skyjoCardColors(card, isDarkTheme)
                        SkyjoMiniChip(
                            label = card.toString(),
                            containerColor = palette.selectedBg,
                            contentColor = palette.selectedFg
                        )
                    }
                    if (variant.hasActionBonuses) {
                        repeat(entry.starLines3) {
                            SkyjoMiniChip(
                                label = stringResource(R.string.skyjo_star_line_3),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        repeat(entry.starLines4) {
                            SkyjoMiniChip(
                                label = stringResource(R.string.skyjo_star_line_4),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    if (isDoubled) {
                        SkyjoMiniChip(
                            label = stringResource(R.string.skyjo_doubled_badge),
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }

            // Danger / Threshold bar toward Target Score (100)
            if (targetScore != null && targetScore > 0) {
                val progress = (totalScore.coerceAtLeast(0).toFloat() / targetScore.toFloat()).coerceIn(0f, 1f)
                val barColor = when {
                    progress >= 0.85f -> MaterialTheme.colorScheme.error
                    progress >= 0.65f -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.secondary
                }
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            // Expandable Score Entry Tray
            AnimatedVisibility(visible = isExpanded && canEdit) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    when (inputMode) {
                        SkyjoInputMode.QUICK -> {
                            SkyjoQuickKeypad(
                                playerId = player.id,
                                roundNumber = roundNumber,
                                variant = variant,
                                entry = entry,
                                rawScore = rawScore,
                                roundScore = roundScore,
                                isFinisher = isFinisher,
                                isDoubled = isDoubled,
                                showNextLabel = showNextLabel,
                                onSetManualScore = onSetManualScore,
                                onClearEntry = onClearEntry,
                                onToggleFinisher = onToggleFinisher,
                                onNextPlayer = onNextPlayer
                            )
                        }

                        SkyjoInputMode.CARDS -> {
                            SkyjoCardTallyTray(
                                variant = variant,
                                entry = entry,
                                rawScore = rawScore,
                                roundScore = roundScore,
                                isFinisher = isFinisher,
                                isDoubled = isDoubled,
                                isDarkTheme = isDarkTheme,
                                showNextLabel = showNextLabel,
                                onAddCard = onAddCard,
                                onRemoveLastCard = onRemoveLastCard,
                                onRemoveCardValue = onRemoveCardValue,
                                onAdjustStarLine3 = onAdjustStarLine3,
                                onAdjustStarLine4 = onAdjustStarLine4,
                                onMarkClearedZero = onMarkClearedZero,
                                onClearEntry = onClearEntry,
                                onToggleFinisher = onToggleFinisher,
                                onNextPlayer = onNextPlayer
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyjoQuickKeypad(
    playerId: String,
    roundNumber: Int,
    variant: SkyjoVariant,
    entry: SkyjoRoundEntry,
    rawScore: Int,
    roundScore: Int,
    isFinisher: Boolean,
    isDoubled: Boolean,
    showNextLabel: Boolean,
    onSetManualScore: (Int?) -> Unit,
    onClearEntry: () -> Unit,
    onToggleFinisher: () -> Unit,
    onNextPlayer: () -> Unit
) {
    var pendingNegative by remember(playerId, roundNumber) { mutableStateOf(false) }

    LaunchedEffect(entry.manualScore) {
        if (entry.manualScore != null && entry.manualScore != 0) {
            pendingNegative = false
        }
    }

    fun onDigit(digit: Int) {
        val currentManual = entry.manualScore
        if (currentManual == null) {
            if (pendingNegative) {
                if (digit == 0) {
                    onSetManualScore(0)
                } else {
                    pendingNegative = false
                    onSetManualScore(-digit)
                }
            } else {
                onSetManualScore(digit)
            }
            return
        }
        if (currentManual == 0) {
            if (pendingNegative) {
                if (digit > 0) {
                    pendingNegative = false
                    onSetManualScore(-digit)
                }
            } else {
                onSetManualScore(digit)
            }
            return
        }
        val absCurrent = abs(currentManual)
        if (absCurrent >= 100) return
        val nextAbs = absCurrent * 10 + digit
        onSetManualScore(if (currentManual < 0) -nextAbs else nextAbs)
    }

    fun onToggleSign() {
        val currentManual = entry.manualScore
        when {
            currentManual != null && currentManual != 0 -> {
                pendingNegative = false
                onSetManualScore(-currentManual)
            }
            entry.isEntered && rawScore != 0 -> {
                pendingNegative = false
                onSetManualScore(-rawScore)
            }
            else -> {
                pendingNegative = !pendingNegative
            }
        }
    }

    fun onBackspace() {
        val currentManual = entry.manualScore
        if (currentManual == null) {
            if (pendingNegative) {
                pendingNegative = false
            } else if (entry.isEntered) {
                onClearEntry()
            }
            return
        }
        if (abs(currentManual) < 10) {
            pendingNegative = false
            onClearEntry()
        } else {
            onSetManualScore(currentManual / 10)
        }
    }

    fun onNudge(delta: Int) {
        val base = if (entry.isEntered) entry.rawScore(variant) else 0
        pendingNegative = false
        onSetManualScore(
            (base + delta).coerceIn(SkyjoController.MIN_MANUAL_SCORE, SkyjoController.MAX_MANUAL_SCORE)
        )
    }

    val displayText = when {
        pendingNegative && (entry.manualScore == null || entry.manualScore == 0) -> "−"
        entry.isEntered -> rawScore.toString()
        else -> "—"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Live readout + Ended-round toggle + Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDoubled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = when {
                            isDoubled -> MaterialTheme.colorScheme.error
                            entry.isEntered && rawScore <= 0 -> MaterialTheme.colorScheme.secondary
                            entry.isEntered -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                    if (isDoubled) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = "×2 = $roundScore",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = onToggleFinisher,
                shape = CircleShape,
                color = when {
                    isDoubled -> MaterialTheme.colorScheme.errorContainer
                    isFinisher -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = when {
                    isDoubled -> MaterialTheme.colorScheme.onErrorContainer
                    isFinisher -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    if (isFinisher) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.height(44.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.skyjo_finisher_badge),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (entry.isEntered || pendingNegative) {
                Surface(
                    onClick = {
                        pendingNegative = false
                        onClearEntry()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ClearAll,
                            contentDescription = stringResource(R.string.skyjo_clear),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Tactile 4x4 Calculator Keypad (handles negatives & rapid scoring effortlessly)
        val keyGap = 6.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            SkyjoKeypadButton(label = "7", onClick = { onDigit(7) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(label = "8", onClick = { onDigit(8) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(label = "9", onClick = { onDigit(9) }, modifier = Modifier.weight(1f))
            SkyjoKeypadIconButton(
                icon = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = stringResource(R.string.skyjo_undo_card),
                onClick = ::onBackspace,
                tonal = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            SkyjoKeypadButton(label = "4", onClick = { onDigit(4) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(label = "5", onClick = { onDigit(5) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(label = "6", onClick = { onDigit(6) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(
                label = "−1",
                onClick = { onNudge(-1) },
                tonal = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            SkyjoKeypadButton(label = "1", onClick = { onDigit(1) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(label = "2", onClick = { onDigit(2) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(label = "3", onClick = { onDigit(3) }, modifier = Modifier.weight(1f))
            SkyjoKeypadButton(
                label = "+1",
                onClick = { onNudge(1) },
                tonal = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            SkyjoKeypadButton(
                label = "+/−",
                onClick = ::onToggleSign,
                highlighted = pendingNegative || (entry.isEntered && rawScore < 0),
                tonal = true,
                modifier = Modifier.weight(1f)
            )
            SkyjoKeypadButton(label = "0", onClick = { onDigit(0) }, modifier = Modifier.weight(1f))
            Surface(
                onClick = onNextPlayer,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .weight(2f)
                    .height(46.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            if (showNextLabel) R.string.skyjo_next_player else R.string.skyjo_done_player
                        ),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (showNextLabel) {
                            Icons.AutoMirrored.Rounded.ArrowForward
                        } else {
                            Icons.Rounded.Check
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyjoKeypadButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tonal: Boolean = false,
    highlighted: Boolean = false
) {
    val containerColor = when {
        highlighted -> MaterialTheme.colorScheme.secondaryContainer
        tonal -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        highlighted -> MaterialTheme.colorScheme.onSecondaryContainer
        tonal -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        contentColor = contentColor,
        border = if (highlighted) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
        } else {
            null
        },
        modifier = modifier.height(46.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SkyjoKeypadIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tonal: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (tonal) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (tonal) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = modifier.height(46.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyjoCardTallyTray(
    variant: SkyjoVariant,
    entry: SkyjoRoundEntry,
    rawScore: Int,
    roundScore: Int,
    isFinisher: Boolean,
    isDoubled: Boolean,
    isDarkTheme: Boolean,
    showNextLabel: Boolean,
    onAddCard: (Int) -> Unit,
    onRemoveLastCard: () -> Unit,
    onRemoveCardValue: (Int) -> Unit,
    onAdjustStarLine3: (Int) -> Unit,
    onAdjustStarLine4: (Int) -> Unit,
    onMarkClearedZero: () -> Unit,
    onClearEntry: () -> Unit,
    onToggleFinisher: () -> Unit,
    onNextPlayer: () -> Unit
) {
    val cardCount = entry.cardCount()
    val atMaxCards = cardCount >= SkyjoController.MAX_GRID_CARDS

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header + quick Undo / Cleared(0) / Clear actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(
                    R.string.skyjo_cards_header,
                    cardCount,
                    SkyjoController.MAX_GRID_CARDS
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (entry.cards.isNotEmpty()) {
                    Surface(
                        onClick = onRemoveLastCard,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.skyjo_undo_card),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (entry.isEntered) {
                    Surface(
                        onClick = onClearEntry,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Text(
                            text = stringResource(R.string.skyjo_clear),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                } else {
                    Surface(
                        onClick = onMarkClearedZero,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.skyjo_cleared_zero),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Authentic 5x3 Skyjo Color-Coded Card Grid (-2..12)
        val rows = SkyjoController.CARD_VALUES.chunked(5)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { rowValues ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowValues.forEach { cardValue ->
                        val count = entry.countOfCard(cardValue)
                        SkyjoDeckCardTile(
                            value = cardValue,
                            count = count,
                            enabled = !atMaxCards,
                            isDarkTheme = isDarkTheme,
                            onClick = { onAddCard(cardValue) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Picked cards strip (tap any chip to remove one copy)
        if (entry.cards.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                entry.cards.forEach { cardValue ->
                    val palette = skyjoCardColors(cardValue, isDarkTheme)
                    Surface(
                        onClick = { onRemoveCardValue(cardValue) },
                        shape = RoundedCornerShape(8.dp),
                        color = palette.selectedBg,
                        contentColor = palette.selectedFg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = cardValue.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Skyjo Action Star Lines (-10 for 3★, -15 for 4★)
        if (variant.hasActionBonuses) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.skyjo_star_lines_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkyjoStarLineStepper(
                        label = stringResource(R.string.skyjo_star_line_3),
                        count = entry.starLines3,
                        maxCount = SkyjoController.MAX_STAR_LINES_3,
                        onDecrement = { onAdjustStarLine3(-1) },
                        onIncrement = { onAdjustStarLine3(1) },
                        modifier = Modifier.weight(1f)
                    )
                    SkyjoStarLineStepper(
                        label = stringResource(R.string.skyjo_star_line_4),
                        count = entry.starLines4,
                        maxCount = SkyjoController.MAX_STAR_LINES_4,
                        onDecrement = { onAdjustStarLine4(-1) },
                        onIncrement = { onAdjustStarLine4(1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Breakdown line if doubled or multi-item
        entry.breakdownText(variant = variant, doubled = isDoubled)?.let { breakdown ->
            Text(
                text = breakdown,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDoubled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Footer actions: Ended round toggle + Next player
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedPillButton(
                text = stringResource(R.string.skyjo_finisher_button),
                icon = Icons.Rounded.Flag,
                contentColor = when {
                    isDoubled -> MaterialTheme.colorScheme.error
                    isFinisher -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                onClick = onToggleFinisher,
                height = 42.dp,
                horizontalPadding = 12.dp,
                modifier = Modifier.weight(1f)
            )
            TonalPillButton(
                text = stringResource(
                    if (showNextLabel) R.string.skyjo_next_player else R.string.skyjo_done_player
                ),
                icon = if (showNextLabel) {
                    Icons.AutoMirrored.Rounded.ArrowForward
                } else {
                    Icons.Rounded.Check
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = onNextPlayer,
                height = 42.dp,
                horizontalPadding = 14.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SkyjoDeckCardTile(
    value: Int,
    count: Int,
    enabled: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = skyjoCardColors(value, isDarkTheme)
    val selected = count > 0
    val containerColor = if (selected) palette.selectedBg else palette.idleBg
    val contentColor = if (selected) palette.selectedFg else palette.idleFg
    val borderColor = if (selected) palette.border else palette.border.copy(alpha = 0.45f)

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = if (selected) 7.dp else 0.dp)
            )
            if (count > 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp)
                ) {
                    Text(
                        text = "×$count",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SkyjoStarLineStepper(
    label: String,
    count: Int,
    maxCount: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = count > 0
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (active) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = onDecrement,
                enabled = count > 0,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (count > 0) "$label ×$count" else label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                onClick = onIncrement,
                enabled = count < maxCount,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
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

@Composable
private fun SkyjoMiniChip(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

private data class SkyjoCardPalette(
    val idleBg: Color,
    val idleFg: Color,
    val selectedBg: Color,
    val selectedFg: Color,
    val border: Color
)

/** Official Skyjo card color tiers (-2..-1 Indigo, 0 Sky, 1..4 Green, 5..8 Yellow, 9..12 Red). */
private fun skyjoCardColors(value: Int, darkTheme: Boolean): SkyjoCardPalette = when {
    value < 0 -> if (darkTheme) {
        SkyjoCardPalette(
            idleBg = Color(0xFF172554),
            idleFg = Color(0xFFBFDBFE),
            selectedBg = Color(0xFF2563EB),
            selectedFg = Color.White,
            border = Color(0xFF60A5FA)
        )
    } else {
        SkyjoCardPalette(
            idleBg = Color(0xFFDBEAFE),
            idleFg = Color(0xFF1E3A8A),
            selectedBg = Color(0xFF2563EB),
            selectedFg = Color.White,
            border = Color(0xFF3B82F6)
        )
    }

    value == 0 -> if (darkTheme) {
        SkyjoCardPalette(
            idleBg = Color(0xFF082F49),
            idleFg = Color(0xFFBAE6FD),
            selectedBg = Color(0xFF0284C7),
            selectedFg = Color.White,
            border = Color(0xFF38BDF8)
        )
    } else {
        SkyjoCardPalette(
            idleBg = Color(0xFFE0F2FE),
            idleFg = Color(0xFF0C4A6E),
            selectedBg = Color(0xFF0284C7),
            selectedFg = Color.White,
            border = Color(0xFF0EA5E9)
        )
    }

    value in 1..4 -> if (darkTheme) {
        SkyjoCardPalette(
            idleBg = Color(0xFF052E16),
            idleFg = Color(0xFFBBF7D0),
            selectedBg = Color(0xFF16A34A),
            selectedFg = Color.White,
            border = Color(0xFF4ADE80)
        )
    } else {
        SkyjoCardPalette(
            idleBg = Color(0xFFDCFCE7),
            idleFg = Color(0xFF14532D),
            selectedBg = Color(0xFF16A34A),
            selectedFg = Color.White,
            border = Color(0xFF22C55E)
        )
    }

    value in 5..8 -> if (darkTheme) {
        SkyjoCardPalette(
            idleBg = Color(0xFF422006),
            idleFg = Color(0xFFFEF08A),
            selectedBg = Color(0xFFD97706),
            selectedFg = Color.White,
            border = Color(0xFFFACC15)
        )
    } else {
        SkyjoCardPalette(
            idleBg = Color(0xFFFEF9C3),
            idleFg = Color(0xFF713F12),
            selectedBg = Color(0xFFD97706),
            selectedFg = Color.White,
            border = Color(0xFFEAB308)
        )
    }

    else -> if (darkTheme) {
        SkyjoCardPalette(
            idleBg = Color(0xFF450A0A),
            idleFg = Color(0xFFFECACA),
            selectedBg = Color(0xFFDC2626),
            selectedFg = Color.White,
            border = Color(0xFFF87171)
        )
    } else {
        SkyjoCardPalette(
            idleBg = Color(0xFFFEE2E2),
            idleFg = Color(0xFF7F1D1D),
            selectedBg = Color(0xFFDC2626),
            selectedFg = Color.White,
            border = Color(0xFFEF4444)
        )
    }
}

private fun formatSignedPoints(points: Int): String =
    if (points > 0) "+$points" else points.toString()
