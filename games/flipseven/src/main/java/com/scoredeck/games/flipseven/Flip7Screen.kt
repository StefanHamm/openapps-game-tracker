package com.scoredeck.games.flipseven

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.scoredeck.core.ui.components.PillSegmentedControl
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton

private const val FLIP7_MAX_CUSTOM_TARGET = 99_999
private val FLIP7_PRESET_TARGETS = listOf(100, 200, 300)

@Composable
fun Flip7Screen(
    match: Flip7Match?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, Int?, Flip7DeckMode, Boolean) -> Unit,
    onToggleNumberCard: (String, Int) -> Unit,
    onToggleLucky13: (String) -> Unit,
    onApplyUnlucky7: (String) -> Unit,
    onToggleModifierCard: (String, Flip7ModifierCard) -> Unit,
    onSetFlip7AttackTarget: (String, String?) -> Unit,
    onToggleBust: (String) -> Unit,
    onClearHand: (String) -> Unit,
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
        Flip7LauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        Flip7LiveView(
            match = match,
            syncState = syncState,
            onToggleNumberCard = onToggleNumberCard,
            onToggleLucky13 = onToggleLucky13,
            onApplyUnlucky7 = onApplyUnlucky7,
            onToggleModifierCard = onToggleModifierCard,
            onSetFlip7AttackTarget = onSetFlip7AttackTarget,
            onToggleBust = onToggleBust,
            onClearHand = onClearHand,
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
private fun Flip7LauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, Int?, Flip7DeckMode, Boolean) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var targetScore by remember { mutableStateOf<Int?>(Flip7Controller.DEFAULT_TARGET_SCORE) }
    var customTargetSelected by remember { mutableStateOf(false) }
    var customTargetText by remember { mutableStateOf("") }
    var deckMode by remember { mutableStateOf(Flip7DeckMode.CLASSIC) }
    var brutalMode by remember { mutableStateOf(false) }
    val customTargetScore = customTargetText.toIntOrNull()?.takeIf { it in 1..FLIP7_MAX_CUSTOM_TARGET }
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
                    text = stringResource(R.string.flip7_all_games),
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
                    text = stringResource(R.string.flip7_launcher_title),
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
                            Flip7Controller.MIN_PLAYERS,
                            Flip7Controller.MAX_PLAYERS
                        )
                    )
                    MetaPillBadge(text = stringResource(R.string.flip7_launcher_subtitle))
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

        // Deck & Expansion Mode Card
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
                        text = stringResource(R.string.flip7_deck_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    PillSegmentedControl(
                        options = listOf(
                            Flip7DeckMode.CLASSIC to stringResource(R.string.flip7_mode_classic),
                            Flip7DeckMode.VENGEANCE to stringResource(R.string.flip7_mode_vengeance),
                            Flip7DeckMode.COMBINED to stringResource(R.string.flip7_mode_combined)
                        ),
                        selected = deckMode,
                        onSelect = { selected ->
                            deckMode = selected
                            if (!selected.hasVengeanceRules) {
                                brutalMode = false
                            }
                        }
                    )

                    Text(
                        text = when (deckMode) {
                            Flip7DeckMode.CLASSIC -> stringResource(R.string.flip7_mode_classic_desc)
                            Flip7DeckMode.VENGEANCE -> stringResource(R.string.flip7_mode_vengeance_desc)
                            Flip7DeckMode.COMBINED -> stringResource(R.string.flip7_mode_combined_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AnimatedVisibility(visible = deckMode.hasVengeanceRules) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.flip7_brutal_mode),
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.flip7_brutal_mode_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = brutalMode,
                                    onCheckedChange = { brutalMode = it }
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
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(CoreR.string.game_target_score),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FLIP7_PRESET_TARGETS.forEach { goal ->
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
                                val digits = raw.filter { it.isDigit() }.take(5)
                                customTargetText = when {
                                    digits.isEmpty() -> ""
                                    digits.all { it == '0' } -> "0"
                                    else -> digits.trimStart('0')
                                }
                            },
                            label = { Text(stringResource(CoreR.string.game_target_score)) },
                            placeholder = { Text(Flip7Controller.DEFAULT_TARGET_SCORE.toString()) },
                            supportingText = {
                                Text(stringResource(R.string.flip7_target_custom_hint))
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
                        onStartMatch(
                            it,
                            effectiveTargetScore,
                            deckMode,
                            brutalMode && deckMode.hasVengeanceRules
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Flip7LiveView(
    match: Flip7Match,
    syncState: LocalSyncUiState,
    onToggleNumberCard: (String, Int) -> Unit,
    onToggleLucky13: (String) -> Unit,
    onApplyUnlucky7: (String) -> Unit,
    onToggleModifierCard: (String, Flip7ModifierCard) -> Unit,
    onSetFlip7AttackTarget: (String, String?) -> Unit,
    onToggleBust: (String) -> Unit,
    onClearHand: (String) -> Unit,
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

    val canEdit = syncState.canEditScores
    val displayPlayers = remember(match.previousScores, match.players) {
        match.displayOrderedPlayers()
    }
    val leaderId = remember(match.previousScores, match.currentHands, match.players, match.deckMode, match.brutalMode) {
        match.leaderId()
    }
    val winner = remember(match.previousScores, match.currentHands, match.targetScore, match.deckMode, match.brutalMode) {
        match.winner()
    }

    var expandedPlayerId by remember(match.round, match.players) {
        mutableStateOf(displayPlayers.firstOrNull()?.id)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.flip7_game_title),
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
                        match.targetScore?.let { target ->
                            MetaPillBadge(
                                text = stringResource(CoreR.string.game_target_badge, target)
                            )
                        }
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
                    }

                    if (match.deckMode != Flip7DeckMode.CLASSIC) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = when (match.deckMode) {
                                        Flip7DeckMode.CLASSIC -> stringResource(R.string.flip7_mode_classic)
                                        Flip7DeckMode.VENGEANCE -> stringResource(R.string.flip7_mode_vengeance)
                                        Flip7DeckMode.COMBINED -> stringResource(R.string.flip7_mode_combined)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (match.isBrutalActive) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.flip7_brutal_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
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
                                horizontalPadding = 12.dp,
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
                                horizontalPadding = 14.dp,
                                modifier = Modifier.weight(1.25f)
                            )
                        }
                    }
                }
            }
        }

        // Winner Banner
        if (winner != null && match.targetScore != null) {
            item {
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
                                text = stringResource(CoreR.string.game_winner_title, winner.name),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    CoreR.string.game_winner_subtitle,
                                    match.targetScore,
                                    match.round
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

        // Player Score & Card Picker Cards
        items(displayPlayers, key = { player -> player.id }) { player ->
            val hand = match.handOf(player.id)
            val totalScore = match.totalScore(player.id)
            val roundScore = match.roundScore(player.id)
            val incomingPenalty = match.incomingFlip7Penalty(player.id)
            val rank = match.rankOf(player.id)
            val isLeader = player.id == leaderId
            val isExpanded = expandedPlayerId == player.id

            Flip7PlayerCard(
                rank = rank,
                player = player,
                allPlayers = match.players,
                deckMode = match.deckMode,
                brutalMode = match.isBrutalActive,
                totalScore = totalScore,
                roundScore = roundScore,
                incomingFlip7Penalty = incomingPenalty,
                hand = hand,
                targetScore = match.targetScore,
                isLeader = isLeader,
                isExpanded = isExpanded,
                canEdit = canEdit,
                onToggleExpand = {
                    expandedPlayerId = if (isExpanded) null else player.id
                },
                onToggleNumberCard = { value -> onToggleNumberCard(player.id, value) },
                onToggleLucky13 = { onToggleLucky13(player.id) },
                onApplyUnlucky7 = { onApplyUnlucky7(player.id) },
                onToggleModifierCard = { mod -> onToggleModifierCard(player.id, mod) },
                onSetFlip7AttackTarget = { targetId -> onSetFlip7AttackTarget(player.id, targetId) },
                onToggleBust = { onToggleBust(player.id) },
                onClearHand = { onClearHand(player.id) }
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
                                    Text(
                                        text = stringResource(CoreR.string.game_round_label, rec.roundNumber),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        match.players.forEach { p ->
                                            val d = rec.deltas[p.id] ?: 0
                                            MetaPillBadge(text = "${p.name}: ${formatSignedPoints(d)}")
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
private fun Flip7PlayerCard(
    rank: Int,
    player: Flip7Player,
    allPlayers: List<Flip7Player>,
    deckMode: Flip7DeckMode,
    brutalMode: Boolean,
    totalScore: Int,
    roundScore: Int,
    incomingFlip7Penalty: Int,
    hand: Flip7PlayerHand,
    targetScore: Int?,
    isLeader: Boolean,
    isExpanded: Boolean,
    canEdit: Boolean,
    onToggleExpand: () -> Unit,
    onToggleNumberCard: (Int) -> Unit,
    onToggleLucky13: () -> Unit,
    onApplyUnlucky7: () -> Unit,
    onToggleModifierCard: (Flip7ModifierCard) -> Unit,
    onSetFlip7AttackTarget: (String?) -> Unit,
    onToggleBust: () -> Unit,
    onClearHand: () -> Unit
) {
    val hasFlip7 = hand.hasFlip7Bonus(deckMode)
    val hasZeroPenalty = hand.hasZeroPenalty(deckMode)
    val cardCount = hand.numberCardCount(deckMode)
    val attackTargetName = hand.flip7AttackTargetId?.let { targetId ->
        allPlayers.firstOrNull { it.id == targetId }?.name
    }

    val borderColor = when {
        hand.busted || hasZeroPenalty -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        hasFlip7 -> MaterialTheme.colorScheme.secondary
        isExpanded && canEdit -> MaterialTheme.colorScheme.primary
        isLeader -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isExpanded && canEdit || isLeader || hasFlip7) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Player Header Row (tap to expand/collapse card tray)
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
                            overflow = TextOverflow.Ellipsis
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

                    val statusText = when {
                        hand.busted && roundScore < 0 -> stringResource(
                            R.string.flip7_busted_brutal_label,
                            roundScore.toString()
                        )
                        hand.busted -> stringResource(R.string.flip7_busted_label)
                        hasZeroPenalty -> stringResource(
                            R.string.flip7_zero_penalty_label,
                            roundScore.toString()
                        )
                        hasFlip7 && brutalMode && attackTargetName != null ->
                            "${formatSignedPoints(roundScore)} • ${stringResource(R.string.flip7_brutal_attack_status, attackTargetName)}"
                        hasFlip7 ->
                            "${formatSignedPoints(roundScore)} • ${stringResource(R.string.flip7_bonus_badge)}"
                        roundScore < 0 -> roundScore.toString()
                        roundScore > 0 -> "+$roundScore"
                        isExpanded && canEdit -> stringResource(R.string.flip7_pick_cards)
                        canEdit -> stringResource(R.string.flip7_tap_to_pick)
                        else -> "+0"
                    }
                    val statusColor = when {
                        hand.busted || hasZeroPenalty || roundScore < 0 -> MaterialTheme.colorScheme.error
                        hasFlip7 || roundScore > 0 -> MaterialTheme.colorScheme.secondary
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

            // Compact Selected Hand Summary (shown when collapsed or view-only and hand/penalty has items)
            if ((!isExpanded || !canEdit) && (!hand.isEmpty || incomingFlip7Penalty > 0)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (hand.busted) {
                        MiniCardChip(
                            label = stringResource(R.string.flip7_bust_button),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                        if (brutalMode) {
                            hand.modifiers.filter { it.flatPoints < 0 }.forEach { mod ->
                                MiniCardChip(
                                    label = mod.label,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    } else {
                        hand.numberCards.forEach { num ->
                            val isZeroDanger = num == 0 && hasZeroPenalty
                            MiniCardChip(
                                label = num.toString(),
                                containerColor = if (isZeroDanger) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (isZeroDanger) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }
                        if (deckMode.hasVengeanceRules && hand.hasLucky13) {
                            MiniCardChip(
                                label = "13★",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        hand.modifiers.forEach { mod ->
                            val (chipBg, chipFg) = when {
                                mod.isVengeance -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                                mod.isMultiplier -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            }
                            MiniCardChip(
                                label = mod.label,
                                containerColor = chipBg,
                                contentColor = chipFg
                            )
                        }
                        if (hasFlip7) {
                            if (brutalMode && attackTargetName != null) {
                                MiniCardChip(
                                    label = stringResource(R.string.flip7_brutal_attack_chip, attackTargetName),
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            } else {
                                MiniCardChip(
                                    label = "+15",
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            }
                        }
                    }
                    if (incomingFlip7Penalty > 0) {
                        MiniCardChip(
                            label = stringResource(R.string.flip7_incoming_penalty_chip, incomingFlip7Penalty),
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }

            // Progress Bar toward Target Score
            if (targetScore != null && targetScore > 0) {
                val progress = (totalScore.toFloat() / targetScore.toFloat()).coerceIn(0f, 1f)
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (isLeader) MaterialTheme.colorScheme.tertiary else Color(player.colorHex),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            // Expandable Flip 7 Card Selector Tray
            AnimatedVisibility(visible = isExpanded && canEdit) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Number Cards Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.flip7_number_cards),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (deckMode.hasVengeanceRules && !hasFlip7) {
                                MetaPillBadge(text = "${if (hand.busted) 0 else cardCount}/7")
                            }
                            if (hasFlip7) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (brutalMode && attackTargetName != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    }
                                ) {
                                    Text(
                                        text = if (brutalMode && attackTargetName != null) {
                                            stringResource(R.string.flip7_brutal_attack_chip, attackTargetName)
                                        } else {
                                            stringResource(R.string.flip7_bonus_badge)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (brutalMode && attackTargetName != null) {
                                            MaterialTheme.colorScheme.onError
                                        } else {
                                            MaterialTheme.colorScheme.onSecondary
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Symmetrical 7x2 Number Card Grid:
                    // Classic: 0..6, then 7..12 + Flip 7 counter tile
                    // Vengeance / Combined: 0..6, then 7..13
                    val atCardLimit = cardCount >= Flip7Controller.FLIP_SEVEN_CARD_COUNT
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            (0..6).forEach { value ->
                                val selected = value in hand.numberCards && !hand.busted
                                val isZeroWarning = value == 0 && deckMode.hasVengeanceRules && selected && !hasFlip7
                                NumberCardTile(
                                    value = value,
                                    selected = selected,
                                    enabled = selected || !atCardLimit || hand.busted,
                                    isFlip7Complete = hasFlip7,
                                    isWarning = isZeroWarning,
                                    onClick = { onToggleNumberCard(value) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val secondRowEnd = if (deckMode.hasVengeanceRules) 13 else 12
                            (7..secondRowEnd).forEach { value ->
                                val selected = value in hand.numberCards && !hand.busted
                                NumberCardTile(
                                    value = value,
                                    selected = selected,
                                    enabled = selected || !atCardLimit || hand.busted,
                                    isFlip7Complete = hasFlip7,
                                    isWarning = false,
                                    onClick = { onToggleNumberCard(value) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (!deckMode.hasVengeanceRules) {
                                Flip7CounterTile(
                                    count = if (hand.busted) 0 else cardCount,
                                    achieved = hasFlip7,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Vengeance / Combined Special Number Cards: Lucky 13 & Unlucky 7
                    if (deckMode.hasVengeanceRules) {
                        val lucky13Selected = hand.hasLucky13 && !hand.busted
                        val lucky13Enabled = lucky13Selected || !atCardLimit || hand.busted
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpecialActionCardTile(
                                label = stringResource(R.string.flip7_lucky_13),
                                badge = "+13",
                                icon = Icons.Rounded.Star,
                                selected = lucky13Selected,
                                enabled = lucky13Enabled,
                                accentContainer = MaterialTheme.colorScheme.tertiary,
                                accentContent = MaterialTheme.colorScheme.onTertiary,
                                onClick = onToggleLucky13,
                                modifier = Modifier.weight(1f)
                            )
                            SpecialActionCardTile(
                                label = stringResource(R.string.flip7_unlucky_7),
                                badge = "→ 7",
                                icon = Icons.Rounded.Bolt,
                                selected = false,
                                enabled = true,
                                accentContainer = MaterialTheme.colorScheme.error,
                                accentContent = MaterialTheme.colorScheme.onError,
                                onClick = onApplyUnlucky7,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Modifier Cards Section
                    if (deckMode.hasPositiveModifiers) {
                        Text(
                            text = if (deckMode == Flip7DeckMode.COMBINED) {
                                stringResource(R.string.flip7_positive_modifiers)
                            } else {
                                stringResource(R.string.flip7_modifiers)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Flip7ModifierCard.positiveCards.forEach { mod ->
                                val selected = mod in hand.modifiers && !hand.busted
                                ModifierCardTile(
                                    modifierCard = mod,
                                    selected = selected,
                                    onClick = { onToggleModifierCard(mod) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (deckMode.hasNegativeModifiers) {
                        Text(
                            text = if (deckMode == Flip7DeckMode.COMBINED) {
                                stringResource(R.string.flip7_negative_modifiers)
                            } else {
                                stringResource(R.string.flip7_modifiers)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Flip7ModifierCard.negativeCards.forEach { mod ->
                                val selected = mod in hand.modifiers && (!hand.busted || brutalMode)
                                ModifierCardTile(
                                    modifierCard = mod,
                                    selected = selected,
                                    onClick = { onToggleModifierCard(mod) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Brutal Mode Flip 7 Target Picker (+15 Self vs -15 Opponent)
                    if (brutalMode && hasFlip7 && allPlayers.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.flip7_brutal_attack_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SelectablePillChip(
                                    label = stringResource(R.string.flip7_brutal_self_bonus),
                                    selected = hand.flip7AttackTargetId == null,
                                    onClick = { onSetFlip7AttackTarget(null) }
                                )
                                allPlayers.filter { it.id != player.id }.forEach { opponent ->
                                    SelectablePillChip(
                                        label = stringResource(R.string.flip7_brutal_attack_chip, opponent.name),
                                        selected = hand.flip7AttackTargetId == opponent.id,
                                        leadingDotColor = Color(opponent.colorHex),
                                        onClick = { onSetFlip7AttackTarget(opponent.id) }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Action Bar: Bust, Clear, Incoming Penalty, and Live Score Breakdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val bustInteraction = remember { MutableInteractionSource() }
                        val bustPressed by bustInteraction.collectIsPressedAsState()
                        val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
                        val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
                        val bustBg by animateColorAsState(
                            targetValue = if (hand.busted) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            animationSpec = effectsSpec,
                            label = "bustBg"
                        )
                        val bustFg by animateColorAsState(
                            targetValue = if (hand.busted) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            animationSpec = effectsSpec,
                            label = "bustFg"
                        )
                        val bustCorner by animateDpAsState(
                            targetValue = when {
                                bustPressed -> 8.dp
                                hand.busted -> 20.dp
                                else -> 14.dp
                            },
                            animationSpec = spatialSpec,
                            label = "bustCorner"
                        )
                        Surface(
                            onClick = onToggleBust,
                            shape = RoundedCornerShape(bustCorner),
                            color = bustBg,
                            contentColor = bustFg,
                            border = BorderStroke(
                                1.dp,
                                if (hand.busted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                            ),
                            interactionSource = bustInteraction
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.flip7_bust_button),
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        OutlinedPillButton(
                            text = stringResource(R.string.flip7_clear_hand),
                            icon = Icons.Rounded.ClearAll,
                            enabled = !hand.isEmpty,
                            onClick = onClearHand,
                            height = 34.dp,
                            horizontalPadding = 11.dp
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        val breakdown = hand.breakdownText(
                            deckMode = deckMode,
                            brutalMode = brutalMode,
                            incomingFlip7Penalty = incomingFlip7Penalty
                        )
                        if (breakdown != null) {
                            val isNegativeOrZeroWarn = roundScore < 0 || hasZeroPenalty
                            Surface(
                                shape = CircleShape,
                                color = if (isNegativeOrZeroWarn) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            ) {
                                Text(
                                    text = breakdown,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNegativeOrZeroWarn) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSignedPoints(points: Int): String =
    if (points >= 0) "+$points" else points.toString()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NumberCardTile(
    value: Int,
    selected: Boolean,
    enabled: Boolean,
    isFlip7Complete: Boolean,
    isWarning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = when {
            selected && isWarning -> MaterialTheme.colorScheme.error
            selected && isFlip7Complete -> MaterialTheme.colorScheme.secondary
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = effectsSpec,
        label = "numCardBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            selected && isWarning -> MaterialTheme.colorScheme.onError
            selected && isFlip7Complete -> MaterialTheme.colorScheme.onSecondary
            selected -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "numCardFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && isWarning -> MaterialTheme.colorScheme.error
            selected && isFlip7Complete -> MaterialTheme.colorScheme.secondary
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = effectsSpec,
        label = "numCardBorder"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 6.dp
            selected -> 14.dp
            else -> 10.dp
        },
        animationSpec = spatialSpec,
        label = "numCardCorner"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.35f),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpecialActionCardTile(
    label: String,
    badge: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    enabled: Boolean,
    accentContainer: Color,
    accentContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = if (selected) accentContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = effectsSpec,
        label = "specialBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) accentContent else MaterialTheme.colorScheme.onSurface,
        animationSpec = effectsSpec,
        label = "specialFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentContainer else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = effectsSpec,
        label = "specialBorder"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 6.dp
            selected -> 16.dp
            else -> 10.dp
        },
        animationSpec = spatialSpec,
        label = "specialCorner"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(38.dp)
            .alpha(if (enabled) 1f else 0.35f),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 2.dp else 0.dp,
        interactionSource = interactionSource
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentContent else accentContainer,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = if (selected) accentContent.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Flip7CounterTile(
    count: Int,
    achieved: Boolean,
    modifier: Modifier = Modifier
) {
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val bgColor by animateColorAsState(
        targetValue = if (achieved) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = effectsSpec,
        label = "counterBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (achieved) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = effectsSpec,
        label = "counterFg"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (achieved) 14.dp else 10.dp,
        animationSpec = spatialSpec,
        label = "counterCorner"
    )

    Surface(
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(
            width = if (achieved) 1.5.dp else 1.dp,
            color = if (achieved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (achieved) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.flip7_bonus_badge),
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = "$count/7",
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModifierCardTile(
    modifierCard: Flip7ModifierCard,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = when {
            selected && modifierCard.isVengeance -> MaterialTheme.colorScheme.error
            selected && modifierCard.isMultiplier -> MaterialTheme.colorScheme.tertiary
            selected -> MaterialTheme.colorScheme.secondary
            modifierCard.isDivider -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            modifierCard.isVengeance -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
            modifierCard.isMultiplier -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = effectsSpec,
        label = "modCardBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            selected && modifierCard.isVengeance -> MaterialTheme.colorScheme.onError
            selected && modifierCard.isMultiplier -> MaterialTheme.colorScheme.onTertiary
            selected -> MaterialTheme.colorScheme.onSecondary
            modifierCard.isVengeance -> MaterialTheme.colorScheme.onErrorContainer
            modifierCard.isMultiplier -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "modCardFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && modifierCard.isVengeance -> MaterialTheme.colorScheme.error
            selected && modifierCard.isMultiplier -> MaterialTheme.colorScheme.tertiary
            selected -> MaterialTheme.colorScheme.secondary
            modifierCard.isVengeance -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
            modifierCard.isMultiplier -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = effectsSpec,
        label = "modCardBorder"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 6.dp
            selected -> 14.dp
            else -> 10.dp
        },
        animationSpec = spatialSpec,
        label = "modCardCorner"
    )

    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 2.dp else 0.dp,
        interactionSource = interactionSource
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = modifierCard.label,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun MiniCardChip(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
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
