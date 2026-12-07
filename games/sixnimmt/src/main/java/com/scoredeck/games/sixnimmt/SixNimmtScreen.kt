package com.scoredeck.games.sixnimmt

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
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
import androidx.compose.ui.graphics.vector.ImageVector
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

private const val SIXNIMMT_MAX_CUSTOM_TARGET = 9_999
private val SIXNIMMT_PRESET_TARGETS = listOf(33, 66, 100)

private enum class SixNimmtInputMode {
    QUICK,
    CARDS
}

@Composable
fun SixNimmtScreen(
    match: SixNimmtMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, Int?, SixNimmtVariant) -> Unit,
    onSetManualScore: (String, Int?) -> Unit,
    onAdjustManualDelta: (String, Int) -> Unit,
    onAddBullheadCard: (String, Int) -> Unit,
    onRemoveLastCard: (String) -> Unit,
    onRemoveCardTier: (String, Int) -> Unit,
    onMarkCleanZero: (String) -> Unit,
    onClearEntry: (String) -> Unit,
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
        SixNimmtLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        SixNimmtLiveView(
            match = match,
            syncState = syncState,
            onSetManualScore = onSetManualScore,
            onAdjustManualDelta = onAdjustManualDelta,
            onAddBullheadCard = onAddBullheadCard,
            onRemoveLastCard = onRemoveLastCard,
            onRemoveCardTier = onRemoveCardTier,
            onMarkCleanZero = onMarkCleanZero,
            onClearEntry = onClearEntry,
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
private fun SixNimmtLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, Int?, SixNimmtVariant) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var targetScore by remember { mutableStateOf<Int?>(SixNimmtController.DEFAULT_TARGET_SCORE) }
    var customTargetSelected by remember { mutableStateOf(false) }
    var customTargetText by remember { mutableStateOf("") }
    var variant by remember { mutableStateOf(SixNimmtVariant.CLASSIC) }

    val customTargetScore = customTargetText.toIntOrNull()?.takeIf { it in 1..SIXNIMMT_MAX_CUSTOM_TARGET }
    val effectiveTargetScore = if (customTargetSelected) customTargetScore else targetScore
    val targetReady = !customTargetSelected || customTargetScore != null

    LaunchedEffect(groups) {
        if (groups.none { it.id == selectedGroupId }) {
            selectedGroupId = groups.firstOrNull()?.id
        }
    }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.sixnimmt_all_games),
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
                        SixNimmtController.MIN_PLAYERS,
                        SixNimmtController.MAX_PLAYERS
                    )
                )
                MetaPillBadge(text = stringResource(CoreR.string.game_lowest_wins))
                MetaPillBadge(text = stringResource(R.string.sixnimmt_launcher_subtitle))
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
                            if (grp.players.size < SixNimmtController.MIN_PLAYERS ||
                                grp.players.size > SixNimmtController.MAX_PLAYERS
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.sixnimmt_player_count_note,
                                        grp.players.size
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mode & Deck Card (Classic vs Tactics / Profi)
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
                        text = stringResource(R.string.sixnimmt_rules_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    PillSegmentedControl(
                        options = listOf(
                            SixNimmtVariant.CLASSIC to stringResource(R.string.sixnimmt_variant_classic),
                            SixNimmtVariant.TACTICS to stringResource(R.string.sixnimmt_variant_tactics)
                        ),
                        selected = variant,
                        onSelect = { variant = it }
                    )

                    val variantDesc = when (variant) {
                        SixNimmtVariant.CLASSIC -> stringResource(R.string.sixnimmt_variant_classic_desc)
                        SixNimmtVariant.TACTICS -> {
                            val count = selectedGroup?.players?.size
                            if (count != null && count >= SixNimmtController.MIN_PLAYERS) {
                                stringResource(
                                    R.string.sixnimmt_variant_tactics_desc,
                                    SixNimmtRules.tacticsMaxCard(count),
                                    count
                                )
                            } else {
                                stringResource(R.string.sixnimmt_variant_tactics_generic_desc)
                            }
                        }
                    }
                    Text(
                        text = variantDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Bullhead Limit Card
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
                        text = stringResource(R.string.sixnimmt_target_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SIXNIMMT_PRESET_TARGETS.forEach { preset ->
                            SelectablePillChip(
                                label = preset.toString(),
                                selected = !customTargetSelected && targetScore == preset,
                                onClick = {
                                    customTargetSelected = false
                                    targetScore = preset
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
                            onClick = {
                                if (!customTargetSelected) {
                                    customTargetSelected = true
                                    if (customTargetText.isBlank()) {
                                        customTargetText = (targetScore ?: SixNimmtController.DEFAULT_TARGET_SCORE).toString()
                                    }
                                }
                            }
                        )
                    }
                    if (customTargetSelected) {
                        OutlinedTextField(
                            value = customTargetText,
                            onValueChange = { input ->
                                val digits = input.filter(Char::isDigit).take(4)
                                customTargetText = digits
                            },
                            singleLine = true,
                            label = { Text(stringResource(R.string.sixnimmt_target_section)) },
                            placeholder = { Text("66") },
                            supportingText = {
                                Text(stringResource(R.string.sixnimmt_target_custom_hint))
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Compact Bullhead Value Quick Guide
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
                        text = stringResource(R.string.sixnimmt_guide_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SixNimmtRules.BULLHEAD_TIERS.forEach { tier ->
                            val palette = bullheadTierColors(tier, isDarkTheme)
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = palette.bg,
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = tier.toString(),
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        color = palette.fg,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = stringResource(tierHintRes(tier)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.fg.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Start Match CTA
        item {
            PrimaryPillButton(
                text = stringResource(CoreR.string.game_start_button),
                icon = Icons.Rounded.PlayArrow,
                enabled = selectedGroup != null && targetReady,
                onClick = {
                    selectedGroup?.let { grp ->
                        onStartMatch(grp, effectiveTargetScore, variant)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SixNimmtLiveView(
    match: SixNimmtMatch,
    syncState: LocalSyncUiState,
    onSetManualScore: (String, Int?) -> Unit,
    onAdjustManualDelta: (String, Int) -> Unit,
    onAddBullheadCard: (String, Int) -> Unit,
    onRemoveLastCard: (String) -> Unit,
    onRemoveCardTier: (String, Int) -> Unit,
    onMarkCleanZero: (String) -> Unit,
    onClearEntry: (String) -> Unit,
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
    var inputMode by remember { mutableStateOf(SixNimmtInputMode.QUICK) }

    val canEdit = syncState.canEditScores
    val displayPlayers = remember(match.previousScores, match.players) {
        match.displayOrderedPlayers()
    }
    val leaderIds = remember(match.previousScores, match.currentEntries, match.players) {
        match.leaderIds()
    }
    val targetReachedRound = remember(
        match.previousScores,
        match.currentEntries,
        match.targetScore,
        match.history
    ) {
        match.targetReachedRound()
    }
    val winners = remember(targetReachedRound, match.previousScores, match.currentEntries) {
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

    val roundSum = match.roundBullheadSum()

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
                        if (match.variant.isTactics) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.sixnimmt_tactics_deck_badge,
                                        match.deckMaxCard
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (roundSum > 0) {
                            MetaPillBadge(
                                text = stringResource(R.string.sixnimmt_round_sum_badge, roundSum)
                            )
                        }
                    }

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
                        R.string.sixnimmt_winner_tie_title,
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
                                    R.string.sixnimmt_winner_subtitle,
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

        // Input Mode Switcher (Keypad vs Bullhead Cards)
        if (canEdit) {
            item {
                PillSegmentedControl(
                    options = listOf(
                        SixNimmtInputMode.QUICK to stringResource(R.string.sixnimmt_mode_quick),
                        SixNimmtInputMode.CARDS to stringResource(R.string.sixnimmt_mode_cards)
                    ),
                    selected = inputMode,
                    onSelect = { inputMode = it }
                )
            }
        }

        // Player Score Cards
        items(displayPlayers, key = { player -> player.id }) { player ->
            val entry = match.entryOf(player.id)
            val roundBullheads = match.roundBullheads(player.id)
            val totalScore = match.totalScore(player.id)
            val rank = match.rankOf(player.id)
            val isLeader = player.id in leaderIds
            val isExpanded = expandedPlayerId == player.id
            val hasOtherUnentered = displayPlayers.any {
                it.id != player.id && !match.entryOf(it.id).isEntered
            }
            val isLastPlayer = displayPlayers.lastOrNull()?.id == player.id
            val showNextLabel = hasOtherUnentered || !isLastPlayer

            SixNimmtPlayerCard(
                rank = rank,
                player = player,
                entry = entry,
                roundBullheads = roundBullheads,
                totalScore = totalScore,
                targetScore = match.targetScore,
                isLeader = isLeader,
                isExpanded = isExpanded,
                canEdit = canEdit,
                inputMode = inputMode,
                showNextLabel = showNextLabel,
                onToggleExpand = {
                    expandedPlayerId = if (isExpanded) null else player.id
                },
                onSetManualScore = { value -> onSetManualScore(player.id, value) },
                onAdjustManualDelta = { delta -> onAdjustManualDelta(player.id, delta) },
                onAddBullheadCard = { tier -> onAddBullheadCard(player.id, tier) },
                onRemoveLastCard = { onRemoveLastCard(player.id) },
                onRemoveCardTier = { tier -> onRemoveCardTier(player.id, tier) },
                onMarkCleanZero = { onMarkCleanZero(player.id) },
                onClearEntry = { onClearEntry(player.id) },
                onNextPlayer = { advanceToNextPlayer(player.id) }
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
                                    val recSum = rec.deltas.values.sum()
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
                                        Text(
                                            text = "+$recSum",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        match.players.forEach { p ->
                                            val delta = rec.deltas[p.id] ?: 0
                                            val took55 = rec.entries[p.id]?.caughtCard55 == true
                                            val scoreText = if (delta == 0) "0" else "+$delta"
                                            val label = buildString {
                                                append("${p.name}: $scoreText")
                                                if (took55) append(" • 55!")
                                            }
                                            when {
                                                delta >= 15 || took55 -> {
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
                                                            modifier = Modifier.padding(
                                                                horizontal = 10.dp,
                                                                vertical = 4.dp
                                                            )
                                                        )
                                                    }
                                                }

                                                delta == 0 -> {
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
                                                            modifier = Modifier.padding(
                                                                horizontal = 10.dp,
                                                                vertical = 4.dp
                                                            )
                                                        )
                                                    }
                                                }

                                                else -> MetaPillBadge(text = label)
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

        // Bottom Controls (Host only)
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
private fun SixNimmtPlayerCard(
    rank: Int,
    player: SixNimmtPlayer,
    entry: SixNimmtRoundEntry,
    roundBullheads: Int,
    totalScore: Int,
    targetScore: Int?,
    isLeader: Boolean,
    isExpanded: Boolean,
    canEdit: Boolean,
    inputMode: SixNimmtInputMode,
    showNextLabel: Boolean,
    onToggleExpand: () -> Unit,
    onSetManualScore: (Int?) -> Unit,
    onAdjustManualDelta: (Int) -> Unit,
    onAddBullheadCard: (Int) -> Unit,
    onRemoveLastCard: () -> Unit,
    onRemoveCardTier: (Int) -> Unit,
    onMarkCleanZero: () -> Unit,
    onClearEntry: () -> Unit,
    onNextPlayer: () -> Unit
) {
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val overLimit = targetScore != null && targetScore > 0 && totalScore >= targetScore
    val borderColor = when {
        overLimit -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
        isExpanded && canEdit -> MaterialTheme.colorScheme.primary
        isLeader -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if ((isExpanded && canEdit) || isLeader || overLimit) 1.5.dp else 1.dp,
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
                        if (entry.caughtCard55) {
                            SixNimmtMiniChip(
                                label = stringResource(R.string.sixnimmt_card55_badge),
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    val cleanLabel = stringResource(R.string.sixnimmt_clean_badge)
                    val statusText = when {
                        entry.isEntered && roundBullheads == 0 -> "0 • $cleanLabel"
                        entry.isEntered -> "+$roundBullheads"
                        isExpanded && canEdit -> stringResource(R.string.sixnimmt_enter_score)
                        canEdit -> stringResource(R.string.sixnimmt_tap_to_score)
                        else -> "—"
                    }
                    val statusColor = when {
                        entry.isEntered && roundBullheads == 0 -> MaterialTheme.colorScheme.secondary
                        entry.isEntered && roundBullheads >= 15 -> MaterialTheme.colorScheme.error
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

            // Collapsed card-tally chip summary when collapsed or view-only
            if ((!isExpanded || !canEdit) && entry.bullheadCards.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SixNimmtRules.BULLHEAD_TIERS.forEach { tier ->
                        val count = entry.countOfTier(tier)
                        if (count > 0) {
                            val palette = bullheadTierColors(tier, isDarkTheme)
                            SixNimmtMiniChip(
                                label = "${count}×${tier}",
                                containerColor = palette.selectedBg,
                                contentColor = palette.selectedFg
                            )
                        }
                    }
                }
            }

            // Bullhead limit danger progress bar (toward 66)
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
                        SixNimmtInputMode.QUICK -> {
                            SixNimmtQuickKeypad(
                                entry = entry,
                                roundBullheads = roundBullheads,
                                showNextLabel = showNextLabel,
                                onSetManualScore = onSetManualScore,
                                onAdjustManualDelta = onAdjustManualDelta,
                                onMarkCleanZero = onMarkCleanZero,
                                onClearEntry = onClearEntry,
                                onNextPlayer = onNextPlayer
                            )
                        }

                        SixNimmtInputMode.CARDS -> {
                            SixNimmtBullheadCardTray(
                                entry = entry,
                                roundBullheads = roundBullheads,
                                isDarkTheme = isDarkTheme,
                                showNextLabel = showNextLabel,
                                onAddBullheadCard = onAddBullheadCard,
                                onRemoveLastCard = onRemoveLastCard,
                                onRemoveCardTier = onRemoveCardTier,
                                onMarkCleanZero = onMarkCleanZero,
                                onClearEntry = onClearEntry,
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
private fun SixNimmtQuickKeypad(
    entry: SixNimmtRoundEntry,
    roundBullheads: Int,
    showNextLabel: Boolean,
    onSetManualScore: (Int?) -> Unit,
    onAdjustManualDelta: (Int) -> Unit,
    onMarkCleanZero: () -> Unit,
    onClearEntry: () -> Unit,
    onNextPlayer: () -> Unit
) {
    fun onDigit(digit: Int) {
        val currentManual = entry.manualScore
        if (currentManual == null || currentManual == 0) {
            onSetManualScore(digit)
            return
        }
        if (currentManual >= 100) return
        onSetManualScore(currentManual * 10 + digit)
    }

    fun onBackspace() {
        val currentManual = entry.manualScore
        if (currentManual == null) {
            if (entry.isEntered) onClearEntry()
            return
        }
        if (currentManual < 10) {
            onClearEntry()
        } else {
            onSetManualScore(currentManual / 10)
        }
    }

    val displayText = when {
        entry.isEntered && roundBullheads == 0 -> "0"
        entry.isEntered -> "+$roundBullheads"
        else -> "—"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Live readout + 0 Clean + Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            entry.isEntered && roundBullheads == 0 -> MaterialTheme.colorScheme.secondary
                            entry.isEntered && roundBullheads >= 15 -> MaterialTheme.colorScheme.error
                            entry.isEntered -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                    if (entry.isEntered && roundBullheads == 0) {
                        SixNimmtMiniChip(
                            label = stringResource(R.string.sixnimmt_clean_badge),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Surface(
                onClick = onMarkCleanZero,
                shape = CircleShape,
                color = if (entry.isEntered && roundBullheads == 0) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (entry.isEntered && roundBullheads == 0) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    if (entry.isEntered && roundBullheads == 0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier.height(44.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.sixnimmt_clean_zero_short),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (entry.isEntered) {
                Surface(
                    onClick = onClearEntry,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ClearAll,
                            contentDescription = stringResource(R.string.sixnimmt_clear),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // One-tap bullhead tier quick-add bar (+1, +2, +3, +5, +7) for mid-round row captures
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SixNimmtRules.BULLHEAD_TIERS.forEach { tier ->
                Surface(
                    onClick = { onAdjustManualDelta(tier) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "+$tier",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Tactile 4x4 numeric keypad
        val keyGap = 6.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            SixNimmtKeypadButton(label = "7", onClick = { onDigit(7) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(label = "8", onClick = { onDigit(8) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(label = "9", onClick = { onDigit(9) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadIconButton(
                icon = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = stringResource(R.string.sixnimmt_undo_card),
                onClick = ::onBackspace,
                tonal = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            SixNimmtKeypadButton(label = "4", onClick = { onDigit(4) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(label = "5", onClick = { onDigit(5) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(label = "6", onClick = { onDigit(6) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(
                label = "−1",
                onClick = { onAdjustManualDelta(-1) },
                tonal = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            SixNimmtKeypadButton(label = "1", onClick = { onDigit(1) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(label = "2", onClick = { onDigit(2) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(label = "3", onClick = { onDigit(3) }, modifier = Modifier.weight(1f))
            SixNimmtKeypadButton(
                label = "0",
                onClick = { onDigit(0) },
                modifier = Modifier.weight(1f)
            )
        }

        PrimaryPillButton(
            text = if (showNextLabel) {
                stringResource(R.string.sixnimmt_next_player)
            } else {
                stringResource(R.string.sixnimmt_done_player)
            },
            icon = if (showNextLabel) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
            onClick = onNextPlayer,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SixNimmtBullheadCardTray(
    entry: SixNimmtRoundEntry,
    roundBullheads: Int,
    isDarkTheme: Boolean,
    showNextLabel: Boolean,
    onAddBullheadCard: (Int) -> Unit,
    onRemoveLastCard: () -> Unit,
    onRemoveCardTier: (Int) -> Unit,
    onMarkCleanZero: () -> Unit,
    onClearEntry: () -> Unit,
    onNextPlayer: () -> Unit
) {
    val breakdown = entry.breakdownText()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header row: card count + Undo + Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sixnimmt_cards_header, entry.cardCount()),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (breakdown != null) {
                    Text(
                        text = breakdown,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (entry.bullheadCards.isNotEmpty()) {
                    Surface(
                        onClick = onRemoveLastCard,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.sixnimmt_undo_card),
                                style = MaterialTheme.typography.labelMedium,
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
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ClearAll,
                                contentDescription = stringResource(R.string.sixnimmt_clear),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Row 1: 1, 2, 3 bullhead cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1, 2, 3).forEach { tier ->
                SixNimmtBullheadTierCard(
                    tier = tier,
                    count = entry.countOfTier(tier),
                    isDarkTheme = isDarkTheme,
                    onClick = { onAddBullheadCard(tier) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 2: 5, 7 bullhead cards (wider emphasis for high-penalty cards)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(5, 7).forEach { tier ->
                SixNimmtBullheadTierCard(
                    tier = tier,
                    count = entry.countOfTier(tier),
                    isDarkTheme = isDarkTheme,
                    onClick = { onAddBullheadCard(tier) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Tappable grouped chips to remove a single card of any tapped tier
        if (entry.bullheadCards.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SixNimmtRules.BULLHEAD_TIERS.forEach { tier ->
                    val count = entry.countOfTier(tier)
                    if (count > 0) {
                        val palette = bullheadTierColors(tier, isDarkTheme)
                        Surface(
                            onClick = { onRemoveCardTier(tier) },
                            shape = CircleShape,
                            color = palette.selectedBg,
                            contentColor = palette.selectedFg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${count}×${tier}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom row: 0 (Clean) + Next/Done
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedPillButton(
                text = stringResource(R.string.sixnimmt_clean_zero_short),
                onClick = onMarkCleanZero,
                contentColor = if (entry.isEntered && roundBullheads == 0) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                height = 50.dp,
                horizontalPadding = 12.dp,
                modifier = Modifier.weight(1f)
            )
            PrimaryPillButton(
                text = if (showNextLabel) {
                    stringResource(R.string.sixnimmt_next_player)
                } else {
                    stringResource(R.string.sixnimmt_done_player)
                },
                icon = if (showNextLabel) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
                onClick = onNextPlayer,
                horizontalPadding = 12.dp,
                modifier = Modifier.weight(1.1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SixNimmtBullheadTierCard(
    tier: Int,
    count: Int,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = bullheadTierColors(tier, isDarkTheme)
    val selected = count > 0

    Surface(
        onClick = onClick,
        modifier = modifier.height(68.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.selectedBg else palette.bg,
        contentColor = if (selected) palette.selectedFg else palette.fg,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.selectedBg else palette.border
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "+$tier",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = stringResource(tierHintRes(tier)),
                    style = MaterialTheme.typography.labelSmall,
                    color = (if (selected) palette.selectedFg else palette.fg).copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (count > 0) {
                Surface(
                    shape = CircleShape,
                    color = if (isDarkTheme) Color(0xFF0F172A) else Color.White,
                    contentColor = palette.selectedBg,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                ) {
                    Text(
                        text = "×$count",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SixNimmtKeypadButton(
    label: String,
    onClick: () -> Unit,
    tonal: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (tonal) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (tonal) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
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
private fun SixNimmtKeypadIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tonal: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (tonal) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (tonal) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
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

@Composable
private fun SixNimmtMiniChip(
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

private data class BullheadTierPalette(
    val bg: Color,
    val fg: Color,
    val border: Color,
    val selectedBg: Color,
    val selectedFg: Color
)

private fun bullheadTierColors(tier: Int, isDark: Boolean): BullheadTierPalette = when (tier) {
    1 -> if (isDark) {
        BullheadTierPalette(
            bg = Color(0xFF1E293B),
            fg = Color(0xFFE2E8F0),
            border = Color(0xFF334155),
            selectedBg = Color(0xFF475569),
            selectedFg = Color.White
        )
    } else {
        BullheadTierPalette(
            bg = Color(0xFFF1F5F9),
            fg = Color(0xFF334155),
            border = Color(0xFFCBD5E1),
            selectedBg = Color(0xFF475569),
            selectedFg = Color.White
        )
    }

    2 -> if (isDark) {
        BullheadTierPalette(
            bg = Color(0xFF0C2D48),
            fg = Color(0xFF7DD3FC),
            border = Color(0xFF0369A1),
            selectedBg = Color(0xFF0284C7),
            selectedFg = Color.White
        )
    } else {
        BullheadTierPalette(
            bg = Color(0xFFE0F2FE),
            fg = Color(0xFF0369A1),
            border = Color(0xFF7DD3FC),
            selectedBg = Color(0xFF0284C7),
            selectedFg = Color.White
        )
    }

    3 -> if (isDark) {
        BullheadTierPalette(
            bg = Color(0xFF3B2706),
            fg = Color(0xFFFDE047),
            border = Color(0xFFA16207),
            selectedBg = Color(0xFFD97706),
            selectedFg = Color.White
        )
    } else {
        BullheadTierPalette(
            bg = Color(0xFFFEF3C7),
            fg = Color(0xFF92400E),
            border = Color(0xFFFCD34D),
            selectedBg = Color(0xFFD97706),
            selectedFg = Color.White
        )
    }

    5 -> if (isDark) {
        BullheadTierPalette(
            bg = Color(0xFF431407),
            fg = Color(0xFFFDBA74),
            border = Color(0xFFC2410C),
            selectedBg = Color(0xFFEA580C),
            selectedFg = Color.White
        )
    } else {
        BullheadTierPalette(
            bg = Color(0xFFFFEDD5),
            fg = Color(0xFF9A3412),
            border = Color(0xFFFDBA74),
            selectedBg = Color(0xFFEA580C),
            selectedFg = Color.White
        )
    }

    else -> if (isDark) { // 7 bullheads (Card 55)
        BullheadTierPalette(
            bg = Color(0xFF450A0A),
            fg = Color(0xFFFCA5A5),
            border = Color(0xFFB91C1C),
            selectedBg = Color(0xFFDC2626),
            selectedFg = Color.White
        )
    } else {
        BullheadTierPalette(
            bg = Color(0xFFFEE2E2),
            fg = Color(0xFF991B1B),
            border = Color(0xFFFCA5A5),
            selectedBg = Color(0xFFDC2626),
            selectedFg = Color.White
        )
    }
}

private fun tierHintRes(tier: Int): Int = when (tier) {
    1 -> R.string.sixnimmt_tier_1_hint
    2 -> R.string.sixnimmt_tier_2_hint
    3 -> R.string.sixnimmt_tier_3_hint
    5 -> R.string.sixnimmt_tier_5_hint
    else -> R.string.sixnimmt_tier_7_hint
}
