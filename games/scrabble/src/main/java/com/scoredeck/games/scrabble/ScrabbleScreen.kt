package com.scoredeck.games.scrabble

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.ScoreGuardDialog
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton
import java.util.Locale

private enum class ScrabbleEntryMode {
    QUICK,
    WORD_CALC
}

private val TileWoodBg = Color(0xFFFEF3C7)
private val TileWoodFg = Color(0xFF451A03)
private val TileWoodBorder = Color(0xFFD97706)
private val TileDoubleLetterBg = Color(0xFFBAE6FD)
private val TileDoubleLetterFg = Color(0xFF0C4A6E)
private val TileDoubleLetterBorder = Color(0xFF0284C7)
private val TileTripleLetterBg = Color(0xFF1D4ED8)
private val TileTripleLetterFg = Color(0xFFFFFFFF)
private val TileTripleLetterBorder = Color(0xFF1E3A8A)

@Composable
fun ScrabbleScreen(
    match: ScrabbleMatch?,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, ScrabbleTileSet) -> Unit,
    onSelectActivePlayer: (String) -> Unit,
    onRecordPlay: (String, Int, String, Boolean) -> Unit,
    onPassTurn: (String) -> Unit,
    onSwapTiles: (String) -> Unit,
    onUndoLastTurn: () -> Unit,
    onOpenEndGameRacks: () -> Unit,
    onCancelEndGameRacks: () -> Unit,
    onSetWentOutPlayer: (String?) -> Unit,
    onSetRemainingRackPoints: (String, Int) -> Unit,
    onFinalizeMatch: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit = {},
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)? = null,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)? = null
) {
    if (match == null) {
        ScrabbleLauncherView(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame
        )
    } else {
        ScrabbleLiveView(
            match = match,
            syncState = syncState,
            onSelectActivePlayer = onSelectActivePlayer,
            onRecordPlay = onRecordPlay,
            onPassTurn = onPassTurn,
            onSwapTiles = onSwapTiles,
            onUndoLastTurn = onUndoLastTurn,
            onOpenEndGameRacks = onOpenEndGameRacks,
            onCancelEndGameRacks = onCancelEndGameRacks,
            onSetWentOutPlayer = onSetWentOutPlayer,
            onSetRemainingRackPoints = onSetRemainingRackPoints,
            onFinalizeMatch = onFinalizeMatch,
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
private fun ScrabbleLauncherView(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, ScrabbleTileSet) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    var selectedTileSet by remember {
        mutableStateOf(ScrabbleTileSet.fromLanguageCode(Locale.getDefault().language))
    }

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
                    text = stringResource(R.string.scrabble_all_games),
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
                    text = stringResource(R.string.scrabble_launcher_title),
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
                            ScrabbleController.MIN_PLAYERS,
                            ScrabbleController.MAX_PLAYERS
                        )
                    )
                    MetaPillBadge(text = stringResource(R.string.scrabble_launcher_subtitle))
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

                            if (grp.players.size !in ScrabbleController.MIN_PLAYERS..ScrabbleController.MAX_PLAYERS) {
                                Text(
                                    text = stringResource(
                                        R.string.scrabble_player_count_note,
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

        // Tile Values / Edition Card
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
                        text = stringResource(R.string.scrabble_tileset_section),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    PillSegmentedControl(
                        options = listOf(
                            ScrabbleTileSet.ENGLISH to stringResource(R.string.scrabble_tileset_en),
                            ScrabbleTileSet.GERMAN to stringResource(R.string.scrabble_tileset_de),
                            ScrabbleTileSet.SPANISH to stringResource(R.string.scrabble_tileset_es),
                            ScrabbleTileSet.FRENCH to stringResource(R.string.scrabble_tileset_fr)
                        ),
                        selected = selectedTileSet,
                        onSelect = { selectedTileSet = it }
                    )

                    Text(
                        text = when (selectedTileSet) {
                            ScrabbleTileSet.ENGLISH -> stringResource(R.string.scrabble_tileset_desc_en)
                            ScrabbleTileSet.GERMAN -> stringResource(R.string.scrabble_tileset_desc_de)
                            ScrabbleTileSet.SPANISH -> stringResource(R.string.scrabble_tileset_desc_es)
                            ScrabbleTileSet.FRENCH -> stringResource(R.string.scrabble_tileset_desc_fr)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = stringResource(R.string.scrabble_rules_hint),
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
                        onStartMatch(grp, selectedTileSet)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrabbleLiveView(
    match: ScrabbleMatch,
    syncState: LocalSyncUiState,
    onSelectActivePlayer: (String) -> Unit,
    onRecordPlay: (String, Int, String, Boolean) -> Unit,
    onPassTurn: (String) -> Unit,
    onSwapTiles: (String) -> Unit,
    onUndoLastTurn: () -> Unit,
    onOpenEndGameRacks: () -> Unit,
    onCancelEndGameRacks: () -> Unit,
    onSetWentOutPlayer: (String?) -> Unit,
    onSetRemainingRackPoints: (String, Int) -> Unit,
    onFinalizeMatch: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit
) {
    var showEndConfirm by remember { mutableStateOf(false) }
    var showMidRoundEnd by remember { mutableStateOf(false) }
    var historyExpanded by remember { mutableStateOf(false) }
    val requestEndGame = {
        if (match.playersMissingCurrentRound().isNotEmpty()) {
            showMidRoundEnd = true
        } else {
            onOpenEndGameRacks()
        }
    }

    val canEdit = syncState.canEditScores
    val leaders = remember(match.turns, match.finalRackAdjustment) { match.leaderIds() }
    val winners = remember(match.phase, match.turns, match.finalRackAdjustment) { match.winners() }
    val displayPlayers = remember(match.phase, match.players, match.turns, match.finalRackAdjustment) {
        if (match.isFinished) match.rankedPlayers() else match.players
    }
    val playerById = remember(match.players) { match.players.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Local Sync Banner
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
                                text = stringResource(R.string.scrabble_game_title),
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetaPillBadge(text = match.tileSet.code)
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${stringResource(R.string.scrabble_round_short, match.currentRoundNumber)} • " +
                                        stringResource(R.string.scrabble_turn_badge, match.turnCount + if (match.isFinished) 0 else 1),
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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

                    // Stalemate / Scoreless Turn Streak Pill
                    if (match.phase == ScrabbleMatchPhase.PLAYING && match.consecutiveScorelessTurns >= 2) {
                        val isStalemate = match.isStalemateReached
                        Surface(
                            onClick = { if (isStalemate && canEdit) requestEndGame() },
                            enabled = isStalemate && canEdit,
                            shape = CircleShape,
                            color = if (isStalemate) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (isStalemate) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        ) {
                            Text(
                                text = if (isStalemate) {
                                    stringResource(R.string.scrabble_stalemate_alert, match.consecutiveScorelessTurns)
                                } else {
                                    stringResource(R.string.scrabble_scoreless_count, match.consecutiveScorelessTurns)
                                },
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Action Row: Undo + Tally Racks
                    if (canEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TonalPillButton(
                                text = stringResource(CoreR.string.game_undo),
                                icon = Icons.AutoMirrored.Rounded.Undo,
                                enabled = match.canUndo,
                                onClick = onUndoLastTurn,
                                height = 46.dp,
                                horizontalPadding = 12.dp,
                                modifier = Modifier.weight(1f)
                            )
                            if (match.phase == ScrabbleMatchPhase.PLAYING) {
                                OutlinedPillButton(
                                    text = stringResource(R.string.scrabble_tally_racks),
                                    icon = Icons.Rounded.Flag,
                                    enabled = match.turns.isNotEmpty(),
                                    onClick = requestEndGame,
                                    height = 46.dp,
                                    horizontalPadding = 12.dp,
                                    modifier = Modifier.weight(1.25f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Winner Banner (Finished)
        if (match.isFinished && winners.isNotEmpty()) {
            item {
                val winnerNames = winners.joinToString(", ") { it.name }
                val winningScore = match.totalScore(winners.first().id)
                val titleText = if (winners.size > 1) {
                    stringResource(R.string.scrabble_winner_tie_title, winnerNames)
                } else {
                    stringResource(CoreR.string.game_winner_title, winnerNames)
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
                                text = stringResource(
                                    R.string.scrabble_winner_subtitle,
                                    winningScore,
                                    match.turnCount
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

        // End-Game Rack Settlement Card
        if (match.isEndGameRacks && canEdit) {
            item {
                ScrabbleEndGameRacksCard(
                    match = match,
                    onSetWentOutPlayer = onSetWentOutPlayer,
                    onSetRemainingRackPoints = onSetRemainingRackPoints,
                    onCancel = onCancelEndGameRacks,
                    onFinalize = onFinalizeMatch
                )
            }
        }

        // Active Turn Entry Card (Quick Score / Word Calculator)
        if (match.phase == ScrabbleMatchPhase.PLAYING && canEdit) {
            val activePlayer = match.activePlayer
            if (activePlayer != null) {
                item {
                    ScrabbleTurnEntryCard(
                        match = match,
                        activePlayer = activePlayer,
                        onSelectPlayer = onSelectActivePlayer,
                        onRecordPlay = onRecordPlay,
                        onPassTurn = onPassTurn,
                        onSwapTiles = onSwapTiles
                    )
                }
            }
        }

        // Player Scoreboard Cards
        items(displayPlayers, key = { player -> player.id }) { player ->
            val totalScore = match.totalScore(player.id)
            val rank = match.rankOf(player.id)
            val isLeader = player.id in leaders
            val isActive = match.phase == ScrabbleMatchPhase.PLAYING && player.id == match.activePlayerId

            ScrabblePlayerCard(
                rank = rank,
                player = player,
                totalScore = totalScore,
                wordCount = match.wordCount(player.id),
                bingoCount = match.bingoCount(player.id),
                lastTurn = match.lastTurnOf(player.id),
                rackDelta = if (match.isFinished) match.rackDelta(player.id) else null,
                isLeader = isLeader,
                isActive = isActive,
                canSelect = match.phase == ScrabbleMatchPhase.PLAYING && canEdit,
                onSelect = { onSelectActivePlayer(player.id) }
            )
        }

        // Expandable Turn Log Card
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
                                text = stringResource(R.string.scrabble_history_title),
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
                                "${match.turns.size}"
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
                            if (match.turns.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.scrabble_history_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                match.turns.asReversed().forEach { turn ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val p = playerById[turn.playerId]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "#${turn.turnNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(30.dp)
                                        )
                                        if (p != null) {
                                            PlayerAvatarBadge(
                                                name = p.name,
                                                colorHex = p.colorHex,
                                                size = 24.dp
                                            )
                                            Text(
                                                text = p.name,
                                                style = MaterialTheme.typography.labelLargeEmphasized,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        when (turn.kind) {
                                            ScrabbleTurnKind.PASS -> {
                                                MetaPillBadge(text = stringResource(R.string.scrabble_turn_pass))
                                            }

                                            ScrabbleTurnKind.SWAP -> {
                                                MetaPillBadge(text = stringResource(R.string.scrabble_turn_swap))
                                            }

                                            ScrabbleTurnKind.WORD -> {
                                                if (turn.word.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = TileWoodBg,
                                                        contentColor = TileWoodFg,
                                                        border = BorderStroke(1.dp, TileWoodBorder.copy(alpha = 0.5f))
                                                    ) {
                                                        Text(
                                                            text = turn.word,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                if (turn.isBingo) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.tertiaryContainer
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.scrabble_bingo_badge),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (turn.kind == ScrabbleTurnKind.WORD) {
                                                formatSignedPoints(turn.points)
                                            } else {
                                                "0"
                                            },
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                            color = if (turn.points > 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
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

    if (showMidRoundEnd) {
        val names = match.playersMissingCurrentRound().joinToString(", ") { it.name }
        ScoreGuardDialog(
            title = stringResource(R.string.scrabble_midround_title),
            body = stringResource(R.string.scrabble_midround_body, names),
            confirmLabel = stringResource(R.string.scrabble_midround_confirm),
            onConfirm = {
                showMidRoundEnd = false
                onOpenEndGameRacks()
            },
            onDismiss = { showMidRoundEnd = false }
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
private fun ScrabbleTurnEntryCard(
    match: ScrabbleMatch,
    activePlayer: ScrabblePlayer,
    onSelectPlayer: (String) -> Unit,
    onRecordPlay: (String, Int, String, Boolean) -> Unit,
    onPassTurn: (String) -> Unit,
    onSwapTiles: (String) -> Unit
) {
    var entryMode by remember { mutableStateOf(ScrabbleEntryMode.QUICK) }

    // Quick Score state
    var quickPointsText by remember(match.turnCount, activePlayer.id) { mutableStateOf("") }
    var quickWordText by remember(match.turnCount, activePlayer.id) { mutableStateOf("") }
    var quickIsBingo by remember(match.turnCount, activePlayer.id) { mutableStateOf(false) }

    // Word Calculator state
    var calcWordText by remember(match.turnCount, activePlayer.id) { mutableStateOf("") }
    var calcLetterBonuses by remember(match.turnCount, activePlayer.id) {
        mutableStateOf<List<ScrabbleLetterBonus>>(emptyList())
    }
    var calcDwCount by remember(match.turnCount, activePlayer.id) { mutableIntStateOf(0) }
    var calcTwCount by remember(match.turnCount, activePlayer.id) { mutableIntStateOf(0) }
    var calcCrossText by remember(match.turnCount, activePlayer.id) { mutableStateOf("") }
    var calcIsBingo by remember(match.turnCount, activePlayer.id) { mutableStateOf(false) }

    fun resetInputs() {
        quickPointsText = ""
        quickWordText = ""
        quickIsBingo = false
        calcWordText = ""
        calcLetterBonuses = emptyList()
        calcDwCount = 0
        calcTwCount = 0
        calcCrossText = ""
        calcIsBingo = false
    }

    val quickBase = quickPointsText.toIntOrNull()?.coerceIn(0, ScrabbleController.MAX_SINGLE_TURN_POINTS) ?: 0
    val quickTotal = quickBase + if (quickIsBingo) ScrabbleController.BINGO_BONUS else 0

    val calcCrossPoints = calcCrossText.toIntOrNull()?.coerceIn(0, ScrabbleController.MAX_SINGLE_TURN_POINTS) ?: 0
    val breakdown = remember(
        calcWordText,
        match.tileSet,
        calcLetterBonuses,
        calcDwCount,
        calcTwCount,
        calcCrossPoints,
        calcIsBingo
    ) {
        ScrabbleWordCalculator.calculate(
            rawWord = calcWordText,
            tileSet = match.tileSet,
            letterBonuses = calcLetterBonuses,
            doubleWordCount = calcDwCount,
            tripleWordCount = calcTwCount,
            crossWordPoints = calcCrossPoints,
            isBingo = calcIsBingo
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active Player Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayerAvatarBadge(
                    name = activePlayer.name,
                    colorHex = activePlayer.colorHex,
                    size = 38.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activePlayer.name,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.scrabble_playing_now),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (match.players.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        match.players.forEach { p ->
                            val isSelected = p.id == activePlayer.id
                            Surface(
                                onClick = { onSelectPlayer(p.id) },
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                }
                            ) {
                                Text(
                                    text = p.name.take(3),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Entry Mode Toggle
            PillSegmentedControl(
                options = listOf(
                    ScrabbleEntryMode.QUICK to stringResource(R.string.scrabble_mode_quick),
                    ScrabbleEntryMode.WORD_CALC to stringResource(R.string.scrabble_mode_word)
                ),
                selected = entryMode,
                onSelect = { entryMode = it }
            )

            when (entryMode) {
                ScrabbleEntryMode.QUICK -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickPointsText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(4)
                                quickPointsText = digits
                            },
                            label = { Text(stringResource(R.string.scrabble_points_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.95f)
                        )
                        OutlinedTextField(
                            value = quickWordText,
                            onValueChange = { raw ->
                                quickWordText = ScrabbleWordCalculator.sanitizeWordInput(raw)
                            },
                            label = { Text(stringResource(R.string.scrabble_word_optional_label)) },
                            placeholder = { Text(stringResource(R.string.scrabble_word_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.25f)
                        )
                    }

                    // Quick +pts & Bingo chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5, 10, 15, 20).forEach { increment ->
                            Surface(
                                onClick = {
                                    val updated = (quickBase + increment)
                                        .coerceAtMost(ScrabbleController.MAX_SINGLE_TURN_POINTS)
                                    quickPointsText = updated.toString()
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Text(
                                    text = "+$increment",
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        SelectablePillChip(
                            label = stringResource(R.string.scrabble_bingo_chip),
                            selected = quickIsBingo,
                            onClick = { quickIsBingo = !quickIsBingo }
                        )
                        if (quickPointsText.isNotEmpty() || quickWordText.isNotEmpty() || quickIsBingo) {
                            Surface(
                                onClick = {
                                    quickPointsText = ""
                                    quickWordText = ""
                                    quickIsBingo = false
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.scrabble_clear_input),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    val canSubmitQuick = quickTotal > 0 || quickWordText.isNotBlank()
                    val ctaText = when {
                        !canSubmitQuick -> stringResource(R.string.scrabble_enter_score_cta)
                        quickWordText.isNotBlank() -> stringResource(
                            R.string.scrabble_record_word_play,
                            quickWordText,
                            quickTotal
                        )

                        else -> stringResource(R.string.scrabble_record_play, quickTotal)
                    }

                    PrimaryPillButton(
                        text = ctaText,
                        icon = Icons.Rounded.Add,
                        enabled = canSubmitQuick,
                        onClick = {
                            onRecordPlay(activePlayer.id, quickTotal, quickWordText, quickIsBingo)
                            resetInputs()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ScrabbleEntryMode.WORD_CALC -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = calcWordText,
                            onValueChange = { raw ->
                                val sanitized = ScrabbleWordCalculator.sanitizeWordInput(raw)
                                calcWordText = sanitized
                                calcLetterBonuses = List(sanitized.length) { idx ->
                                    calcLetterBonuses.getOrElse(idx) { ScrabbleLetterBonus.NONE }
                                }
                            },
                            label = { Text(stringResource(R.string.scrabble_word_label)) },
                            placeholder = { Text(stringResource(R.string.scrabble_word_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.35f)
                        )
                        OutlinedTextField(
                            value = calcCrossText,
                            onValueChange = { raw ->
                                calcCrossText = raw.filter { it.isDigit() }.take(3)
                            },
                            label = { Text(stringResource(R.string.scrabble_cross_points_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.95f)
                        )
                    }

                    // Interactive Scrabble Letter Tiles
                    if (breakdown.normalizedWord.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                breakdown.normalizedWord.forEachIndexed { idx, ch ->
                                    val bonus = calcLetterBonuses.getOrElse(idx) { ScrabbleLetterBonus.NONE }
                                    val faceValue = if (ch == '?' || ch == '*') 0 else match.tileSet.letterValue(ch)
                                    val effectiveValue = faceValue * bonus.multiplier
                                    ScrabbleLetterTileButton(
                                        letter = ch,
                                        points = effectiveValue,
                                        bonus = bonus,
                                        onClick = {
                                            val updated = calcLetterBonuses.toMutableList()
                                            while (updated.size <= idx) updated.add(ScrabbleLetterBonus.NONE)
                                            updated[idx] = bonus.next()
                                            calcLetterBonuses = updated
                                        }
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.scrabble_tap_tile_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Word Multipliers & Bingo
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectablePillChip(
                            label = if (calcDwCount == 2) {
                                stringResource(R.string.scrabble_dw2_chip)
                            } else {
                                stringResource(R.string.scrabble_dw_chip)
                            },
                            selected = calcDwCount > 0,
                            onClick = { calcDwCount = (calcDwCount + 1) % 3 }
                        )
                        SelectablePillChip(
                            label = if (calcTwCount == 2) {
                                stringResource(R.string.scrabble_tw2_chip)
                            } else {
                                stringResource(R.string.scrabble_tw_chip)
                            },
                            selected = calcTwCount > 0,
                            onClick = { calcTwCount = (calcTwCount + 1) % 3 }
                        )
                        SelectablePillChip(
                            label = stringResource(R.string.scrabble_bingo_chip),
                            selected = calcIsBingo,
                            onClick = { calcIsBingo = !calcIsBingo }
                        )
                    }

                    // Live formula preview
                    if (breakdown.normalizedWord.isNotEmpty() || breakdown.totalPoints > 0) {
                        val formula = buildString {
                            append(breakdown.letterBasePoints)
                            if (breakdown.wordMultiplier > 1) {
                                append(" × ${breakdown.wordMultiplier}")
                            }
                            if (breakdown.crossWordPoints > 0) {
                                append(" + ${breakdown.crossWordPoints}")
                            }
                            if (breakdown.bingoBonus > 0) {
                                append(" + ${breakdown.bingoBonus}")
                            }
                            append(" = ${breakdown.totalPoints}")
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = formula,
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    val canSubmitCalc = breakdown.normalizedWord.isNotEmpty() || breakdown.totalPoints > 0
                    val calcCtaText = when {
                        !canSubmitCalc -> stringResource(R.string.scrabble_enter_score_cta)
                        breakdown.normalizedWord.isNotEmpty() -> stringResource(
                            R.string.scrabble_record_word_play,
                            breakdown.normalizedWord,
                            breakdown.totalPoints
                        )

                        else -> stringResource(R.string.scrabble_record_play, breakdown.totalPoints)
                    }

                    PrimaryPillButton(
                        text = calcCtaText,
                        icon = Icons.Rounded.Add,
                        enabled = canSubmitCalc,
                        onClick = {
                            onRecordPlay(
                                activePlayer.id,
                                breakdown.totalPoints,
                                breakdown.normalizedWord,
                                calcIsBingo
                            )
                            resetInputs()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Secondary Turn Actions: Pass & Swap Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedPillButton(
                    text = stringResource(R.string.scrabble_pass_turn),
                    icon = Icons.Rounded.SkipNext,
                    onClick = {
                        onPassTurn(activePlayer.id)
                        resetInputs()
                    },
                    height = 42.dp,
                    horizontalPadding = 12.dp,
                    modifier = Modifier.weight(1f)
                )
                OutlinedPillButton(
                    text = stringResource(R.string.scrabble_swap_tiles),
                    icon = Icons.Rounded.SwapHoriz,
                    onClick = {
                        onSwapTiles(activePlayer.id)
                        resetInputs()
                    },
                    height = 42.dp,
                    horizontalPadding = 12.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrabbleLetterTileButton(
    letter: Char,
    points: Int,
    bonus: ScrabbleLetterBonus,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = when (bonus) {
            ScrabbleLetterBonus.NONE -> TileWoodBg
            ScrabbleLetterBonus.DOUBLE_LETTER -> TileDoubleLetterBg
            ScrabbleLetterBonus.TRIPLE_LETTER -> TileTripleLetterBg
            ScrabbleLetterBonus.BLANK -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = effectsSpec,
        label = "scrabbleTileBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when (bonus) {
            ScrabbleLetterBonus.NONE -> TileWoodFg
            ScrabbleLetterBonus.DOUBLE_LETTER -> TileDoubleLetterFg
            ScrabbleLetterBonus.TRIPLE_LETTER -> TileTripleLetterFg
            ScrabbleLetterBonus.BLANK -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = effectsSpec,
        label = "scrabbleTileFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when (bonus) {
            ScrabbleLetterBonus.NONE -> TileWoodBorder
            ScrabbleLetterBonus.DOUBLE_LETTER -> TileDoubleLetterBorder
            ScrabbleLetterBonus.TRIPLE_LETTER -> TileTripleLetterBorder
            ScrabbleLetterBonus.BLANK -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = effectsSpec,
        label = "scrabbleTileBorder"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) 6.dp else 10.dp,
        animationSpec = spatialSpec,
        label = "scrabbleTileCorner"
    )

    Surface(
        onClick = onClick,
        modifier = Modifier.size(width = 46.dp, height = 52.dp),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(1.5.dp, borderColor),
        shadowElevation = if (bonus == ScrabbleLetterBonus.BLANK) 0.dp else 1.5.dp,
        interactionSource = interactionSource
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            if (bonus.shortLabel.isNotEmpty()) {
                Text(
                    text = bonus.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }
            Text(
                text = letter.toString(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.Center)
            )
            Text(
                text = points.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrabbleEndGameRacksCard(
    match: ScrabbleMatch,
    onSetWentOutPlayer: (String?) -> Unit,
    onSetRemainingRackPoints: (String, Int) -> Unit,
    onCancel: () -> Unit,
    onFinalize: () -> Unit
) {
    var showBlankRacks by remember { mutableStateOf(false) }
    val rawInputs = remember(match.players) {
        mutableStateMapOf<String, String>().apply {
            match.players.forEach { p ->
                val pts = match.rackDraftPoints[p.id] ?: 0
                put(p.id, if (pts > 0) pts.toString() else "")
            }
        }
    }
    val previewDeltas = remember(match.rackDraftWentOutPlayerId, match.rackDraftPoints) {
        match.previewRackDeltas()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.scrabble_endgame_title),
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            Text(
                text = stringResource(R.string.scrabble_endgame_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = stringResource(R.string.scrabble_who_went_out),
                style = MaterialTheme.typography.labelLargeEmphasized
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectablePillChip(
                    label = stringResource(R.string.scrabble_nobody_went_out),
                    selected = match.rackDraftWentOutPlayerId == null,
                    onClick = { onSetWentOutPlayer(null) }
                )
                match.players.forEach { p ->
                    SelectablePillChip(
                        label = p.name,
                        selected = match.rackDraftWentOutPlayerId == p.id,
                        leadingDotColor = Color(p.colorHex),
                        onClick = {
                            onSetWentOutPlayer(p.id)
                            rawInputs[p.id] = ""
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            match.players.forEach { p ->
                val isWentOut = match.rackDraftWentOutPlayerId == p.id
                val delta = previewDeltas[p.id] ?: 0
                val projectedTotal = match.playScore(p.id) + delta

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlayerAvatarBadge(name = p.name, colorHex = p.colorHex, size = 32.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatSignedPoints(delta)} → $projectedTotal",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                delta > 0 -> MaterialTheme.colorScheme.secondary
                                delta < 0 -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    if (isWentOut) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.scrabble_went_out_badge),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = rawInputs[p.id].orEmpty(),
                            onValueChange = { raw ->
                                val filtered = raw.take(12)
                                rawInputs[p.id] = filtered
                                val parsed = ScrabbleWordCalculator.parseRackInput(filtered, match.tileSet)
                                onSetRemainingRackPoints(p.id, parsed)
                            },
                            label = { Text(stringResource(R.string.scrabble_rack_input_label)) },
                            placeholder = { Text(stringResource(R.string.scrabble_rack_input_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(152.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedPillButton(
                    text = stringResource(R.string.scrabble_back_to_game),
                    onClick = onCancel,
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                )
                PrimaryPillButton(
                    text = stringResource(R.string.scrabble_finalize_match),
                    icon = Icons.Rounded.CheckCircle,
                    onClick = {
                        val missing = match.players.any { player ->
                            player.id != match.rackDraftWentOutPlayerId &&
                                rawInputs[player.id].isNullOrBlank()
                        }
                        if (missing) showBlankRacks = true else onFinalize()
                    },
                    modifier = Modifier.weight(1.35f)
                )
            }
        }
    }

    if (showBlankRacks) {
        val names = match.players
            .filter { player ->
                player.id != match.rackDraftWentOutPlayerId && rawInputs[player.id].isNullOrBlank()
            }
            .joinToString(", ") { it.name }
        ScoreGuardDialog(
            title = stringResource(R.string.scrabble_blank_racks_title),
            body = stringResource(R.string.scrabble_blank_racks_body, names),
            confirmLabel = stringResource(R.string.scrabble_blank_racks_confirm),
            onConfirm = {
                showBlankRacks = false
                onFinalize()
            },
            onDismiss = { showBlankRacks = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrabblePlayerCard(
    rank: Int,
    player: ScrabblePlayer,
    totalScore: Int,
    wordCount: Int,
    bingoCount: Int,
    lastTurn: ScrabbleTurnRecord?,
    rackDelta: Int?,
    isLeader: Boolean,
    isActive: Boolean,
    canSelect: Boolean,
    onSelect: () -> Unit
) {
    val borderColor = when {
        isActive -> MaterialTheme.colorScheme.primary
        isLeader -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onSelect,
        enabled = canSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isActive || isLeader) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                    if (isActive) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.scrabble_up_next_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (bingoCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stars,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = bingoCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                val wordsLabel = when (wordCount) {
                    0 -> null
                    1 -> stringResource(R.string.scrabble_word_single)
                    else -> stringResource(R.string.scrabble_words_summary, wordCount)
                }

                val lastPlayText = when {
                    rackDelta != null && rackDelta != 0 -> stringResource(
                        R.string.scrabble_rack_delta_summary,
                        formatSignedPoints(rackDelta)
                    )

                    lastTurn == null -> stringResource(R.string.scrabble_no_plays_yet)
                    lastTurn.kind == ScrabbleTurnKind.PASS -> stringResource(R.string.scrabble_turn_pass)
                    lastTurn.kind == ScrabbleTurnKind.SWAP -> stringResource(R.string.scrabble_turn_swap)
                    lastTurn.word.isNotBlank() -> "${lastTurn.word} ${formatSignedPoints(lastTurn.points)}"
                    else -> formatSignedPoints(lastTurn.points)
                }

                val subtitleText = if (wordsLabel != null) {
                    "$wordsLabel • $lastPlayText"
                } else {
                    lastPlayText
                }

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    isLeader -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun formatSignedPoints(points: Int): String =
    if (points >= 0) "+$points" else points.toString()
