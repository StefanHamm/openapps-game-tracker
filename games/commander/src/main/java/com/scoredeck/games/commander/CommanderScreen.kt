package com.scoredeck.games.commander

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PlayerOrderSheet
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.SelectablePillChip
import com.scoredeck.core.ui.components.TonalPillButton
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

private val CommanderGold = Color(0xFFFBBF24)
private val CommanderEmerald = Color(0xFF34D399)
private val CommanderPoison = Color(0xFFA855F7)
private val CommanderCrimson = Color(0xFFEF4444)

private data class DiceRollSummary(
    val label: String,
    val valueText: String,
    val firstPlayerRolls: Map<String, Int> = emptyMap(),
    val winnerName: String? = null
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CommanderScreen(
    match: CommanderMatch?,
    canUndo: Boolean,
    groups: List<PlayerGroup>,
    syncState: LocalSyncUiState,
    onStartMatch: (PlayerGroup, Int, List<String>, CommanderTableLayout, Boolean) -> Unit,
    onAdjustLife: (String, Int) -> Unit,
    onAdjustCommanderDamage: (String, String, Int) -> Unit,
    onAdjustPoison: (String, Int) -> Unit,
    onAdjustCommanderCasts: (String, Int) -> Unit,
    onToggleMonarch: (String) -> Unit,
    onToggleInitiative: (String) -> Unit,
    onToggleConceded: (String) -> Unit,
    onSwapSeats: (String, String) -> Unit,
    onSetFirstPlayer: (String?) -> Unit,
    onSetTableLayout: (CommanderTableLayout) -> Unit,
    onSetLinkCommanderDamageToLife: (Boolean) -> Unit,
    onNextTurn: () -> Unit,
    onUndo: () -> Unit,
    onRematch: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?,
    onUpdateGroupOrder: (String, List<String>) -> Unit = { _, _ -> }
) {
    if (match == null) {
        CommanderSetup(
            groups = groups,
            onStartMatch = onStartMatch,
            onGoToGroups = onGoToGroups,
            onSwitchGame = onSwitchGame,
            onUpdateGroupOrder = onUpdateGroupOrder
        )
        return
    }

    val canEdit = syncState.canEditScores
    var selectedPlayerId by remember { mutableStateOf<String?>(null) }
    var showHubMenu by remember { mutableStateOf(false) }
    var showEndConfirm by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var dismissedVictoryForWinnerId by remember { mutableStateOf<String?>(null) }
    var lastDiceRoll by remember { mutableStateOf<DiceRollSummary?>(null) }

    val soleWinner = match.soleWinner()
    LaunchedEffect(soleWinner?.id) {
        if (soleWinner == null) {
            dismissedVictoryForWinnerId = null
        }
    }

    // Clear selected player if they no longer exist after a sync snapshot replacement.
    LaunchedEffect(match.players) {
        val currentId = selectedPlayerId
        if (currentId != null && match.seat(currentId) == null) {
            selectedPlayerId = null
        }
    }

    val openOverlays: @Composable (inDialog: Boolean) -> Unit = { inDialog ->
        CommanderOverlays(
            match = match,
            canEdit = canEdit,
            canUndo = canUndo,
            isFullscreen = isFullscreen,
            inFullscreenDialog = inDialog,
            selectedPlayerId = selectedPlayerId,
            showHubMenu = showHubMenu,
            showEndConfirm = showEndConfirm,
            lastDiceRoll = lastDiceRoll,
            onSelectPlayer = { selectedPlayerId = it },
            onDismissPlayer = { selectedPlayerId = null },
            onDismissHub = { showHubMenu = false },
            onToggleFullscreen = {
                showHubMenu = false
                isFullscreen = !isFullscreen
            },
            onAdjustLife = onAdjustLife,
            onAdjustCommanderDamage = onAdjustCommanderDamage,
            onAdjustPoison = onAdjustPoison,
            onAdjustCommanderCasts = onAdjustCommanderCasts,
            onToggleMonarch = onToggleMonarch,
            onToggleInitiative = onToggleInitiative,
            onToggleConceded = onToggleConceded,
            onSwapSeats = onSwapSeats,
            onSetFirstPlayer = onSetFirstPlayer,
            onSetTableLayout = onSetTableLayout,
            onSetLinkCommanderDamageToLife = onSetLinkCommanderDamageToLife,
            onNextTurn = onNextTurn,
            onUndo = onUndo,
            onRematch = {
                lastDiceRoll = null
                dismissedVictoryForWinnerId = null
                showHubMenu = false
                onRematch()
            },
            onRequestEndMatch = {
                showHubMenu = false
                showEndConfirm = true
            },
            onDismissEndConfirm = { showEndConfirm = false },
            onSaveAndEndMatch = {
                showEndConfirm = false
                isFullscreen = false
                onSaveAndEndMatch()
            },
            onEndMatch = {
                showEndConfirm = false
                isFullscreen = false
                onEndMatch()
            },
            onOpenLiveStats = onOpenLiveStats?.let { open ->
                {
                    showHubMenu = false
                    isFullscreen = false
                    open()
                }
            },
            onOpenLocalSync = {
                showHubMenu = false
                isFullscreen = false
                onOpenLocalSync()
            },
            onUpdateDiceRoll = { lastDiceRoll = it }
        )
    }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .safeDrawingPadding()
                    .padding(6.dp)
            ) {
                CommanderTabletopBoard(
                    match = match,
                    canEdit = canEdit,
                    soleWinner = soleWinner?.takeIf { it.id != dismissedVictoryForWinnerId },
                    onAdjustLife = onAdjustLife,
                    onSelectPlayer = { selectedPlayerId = it },
                    onOpenHub = { showHubMenu = true },
                    onDismissVictory = { dismissedVictoryForWinnerId = soleWinner?.id },
                    onSaveAndEndMatch = {
                        isFullscreen = false
                        onSaveAndEndMatch()
                    },
                    onRematch = {
                        lastDiceRoll = null
                        dismissedVictoryForWinnerId = null
                        onRematch()
                    },
                    modifier = Modifier.fillMaxSize()
                )
                openOverlays(true)
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (syncState.isHost || syncState.isGuest) {
            val bannerText = when {
                syncState.isHost -> stringResource(CoreR.string.sync_banner_hosting, syncState.connectedPeers.size)
                syncState.isGuestViewOnly -> stringResource(CoreR.string.sync_banner_view_only, syncState.hostName.orEmpty())
                else -> stringResource(CoreR.string.sync_banner_collab, syncState.hostName.orEmpty())
            }
            Surface(
                onClick = onOpenLocalSync,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (syncState.isGuestViewOnly) Icons.Rounded.Visibility else Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        CommanderTabletopBoard(
            match = match,
            canEdit = canEdit,
            soleWinner = soleWinner?.takeIf { it.id != dismissedVictoryForWinnerId },
            onAdjustLife = onAdjustLife,
            onSelectPlayer = { selectedPlayerId = it },
            onOpenHub = { showHubMenu = true },
            onDismissVictory = { dismissedVictoryForWinnerId = soleWinner?.id },
            onSaveAndEndMatch = onSaveAndEndMatch,
            onRematch = {
                lastDiceRoll = null
                dismissedVictoryForWinnerId = null
                onRematch()
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }

    openOverlays(false)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CommanderSetup(
    groups: List<PlayerGroup>,
    onStartMatch: (PlayerGroup, Int, List<String>, CommanderTableLayout, Boolean) -> Unit,
    onGoToGroups: () -> Unit,
    onSwitchGame: (() -> Unit)?,
    onUpdateGroupOrder: (String, List<String>) -> Unit
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id) }
    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId } ?: groups.firstOrNull()
    var startingLife by remember { mutableIntStateOf(CommanderRules.DEFAULT_STARTING_LIFE) }
    var tableLayout by remember { mutableStateOf(CommanderTableLayout.SIDE_BY_SIDE) }
    var linkCommanderLife by remember { mutableStateOf(true) }
    var seatOrderIds by remember(selectedGroup?.id, selectedGroup?.players) {
        mutableStateOf(selectedGroup?.players?.map { it.id }.orEmpty())
    }
    var showOrderSheet by remember(selectedGroup?.id) { mutableStateOf(false) }

    val orderedPlayers = remember(selectedGroup, seatOrderIds) {
        val players = selectedGroup?.players.orEmpty()
        val byId = players.associateBy { it.id }
        buildList {
            seatOrderIds.forEach { id -> byId[id]?.let(::add) }
            players.forEach { p -> if (none { it.id == p.id }) add(p) }
        }
    }
    var anchorSeatIndex by remember(selectedGroup?.id, orderedPlayers.size) {
        mutableIntStateOf(0)
    }
    val validCount = orderedPlayers.size in CommanderRules.MIN_PLAYERS..CommanderRules.MAX_PLAYERS

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onSwitchGame != null) {
            item {
                OutlinedPillButton(
                    text = stringResource(R.string.commander_all_games),
                    onClick = onSwitchGame,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    height = 38.dp
                )
            }
        }

        // Group selection card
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
                        Text(
                            text = stringResource(CoreR.string.game_choose_group),
                            style = MaterialTheme.typography.titleMediumEmphasized
                        )
                        MetaPillBadge(
                            text = stringResource(
                                CoreR.string.game_player_range_badge,
                                CommanderRules.MIN_PLAYERS,
                                CommanderRules.MAX_PLAYERS
                            )
                        )
                    }

                    if (groups.isEmpty()) {
                        Text(
                            text = stringResource(CoreR.string.game_no_groups_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TonalPillButton(
                            text = stringResource(CoreR.string.game_go_to_groups),
                            onClick = onGoToGroups,
                            icon = Icons.Rounded.Groups
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groups.forEach { group ->
                                SelectablePillChip(
                                    label = "${group.name} (${group.players.size})",
                                    selected = group.id == selectedGroup?.id,
                                    onClick = { selectedGroupId = group.id },
                                    leadingDotColor = Color(group.accentColorHex)
                                )
                            }
                        }

                        if (selectedGroup != null && !validCount) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.commander_player_count, orderedPlayers.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Starting life & rules card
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
                        text = stringResource(R.string.commander_starting_life),
                        style = MaterialTheme.typography.titleMediumEmphasized
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CommanderRules.STARTING_LIFE_PRESETS.forEach { preset ->
                            val label = when (preset) {
                                40 -> stringResource(R.string.commander_preset_edh)
                                30 -> stringResource(R.string.commander_preset_brawl)
                                else -> stringResource(R.string.commander_preset_standard)
                            }
                            SelectablePillChip(
                                label = label,
                                selected = startingLife == preset,
                                onClick = { startingLife = preset }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.commander_link_cmdr_life),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.commander_link_cmdr_life_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = linkCommanderLife,
                            onCheckedChange = { linkCommanderLife = it }
                        )
                    }
                }
            }
        }

        // Tabletop Seating Preview & Swap
        if (selectedGroup != null && validCount) {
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
                            Text(
                                text = stringResource(R.string.commander_seating_title),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedPillButton(
                                text = stringResource(CoreR.string.player_order_reorder_button),
                                onClick = { showOrderSheet = true },
                                icon = Icons.Rounded.SwapVert,
                                height = 34.dp,
                                horizontalPadding = 12.dp
                            )
                            OutlinedPillButton(
                                text = stringResource(R.string.commander_shuffle_seats),
                                onClick = {
                                    seatOrderIds = orderedPlayers.map { it.id }.shuffled()
                                },
                                icon = Icons.Rounded.Shuffle,
                                height = 34.dp,
                                horizontalPadding = 12.dp
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.commander_seating_hint,
                                orderedPlayers.first().name
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (orderedPlayers.size == 4) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.commander_layout_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SelectablePillChip(
                                        label = stringResource(R.string.commander_layout_side),
                                        selected = tableLayout == CommanderTableLayout.SIDE_BY_SIDE,
                                        onClick = { tableLayout = CommanderTableLayout.SIDE_BY_SIDE }
                                    )
                                    SelectablePillChip(
                                        label = stringResource(R.string.commander_layout_face),
                                        selected = tableLayout == CommanderTableLayout.FACE_TO_FACE,
                                        onClick = { tableLayout = CommanderTableLayout.FACE_TO_FACE }
                                    )
                                }
                            }
                        }

                        SetupSeatingPreview(
                            players = orderedPlayers,
                            tableLayout = tableLayout,
                            anchorSeatIndex = anchorSeatIndex,
                            onSelectAnchorSeat = { tappedSeatIndex ->
                                anchorSeatIndex = tappedSeatIndex
                            }
                        )
                    }
                }
            }

            item {
                PrimaryPillButton(
                    text = stringResource(CoreR.string.game_start_button),
                    onClick = {
                        val seatedPlayers = mapPlayersClockwiseFromAnchor(
                            playerSequence = orderedPlayers,
                            anchorSeatIndex = anchorSeatIndex
                        )
                        onStartMatch(
                            selectedGroup,
                            startingLife,
                            seatedPlayers.map { it.id },
                            tableLayout,
                            linkCommanderLife
                        )
                    },
                    icon = Icons.Rounded.PlayArrow,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showOrderSheet && selectedGroup != null) {
        PlayerOrderSheet(
            groupName = selectedGroup.name,
            players = orderedPlayers,
            onSaveOrder = { orderedIds ->
                seatOrderIds = orderedIds
                onUpdateGroupOrder(selectedGroup.id, orderedIds)
                showOrderSheet = false
            },
            onDismiss = { showOrderSheet = false }
        )
    }
}

@Composable
private fun SetupSeatingPreview(
    players: List<Player>,
    tableLayout: CommanderTableLayout,
    anchorSeatIndex: Int,
    onSelectAnchorSeat: (Int) -> Unit
) {
    val rows = remember(players.size, tableLayout) {
        buildCommanderSeatGrid(players.size, tableLayout)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val phoneWidth = minOf(maxWidth, 236.dp)
        val phoneHeight = if (rows.size >= 3) phoneWidth * 1.68f else phoneWidth * 1.56f

        // Portrait phone outline so the long sides are always vertical and match the real screen.
        Surface(
            modifier = Modifier
                .width(phoneWidth)
                .height(phoneHeight),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top screen bezel cues (earpiece + front camera)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    )
                }

                // Miniature tabletop screen
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(5.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rows.forEach { rowSpec ->
                            Row(
                                modifier = Modifier
                                    .weight(rowSpec.heightWeight)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rowSpec.cells.forEach { cell ->
                                    val orderIndex = clockwiseOrderIndexForSeat(
                                        seatIndex = cell.seatIndex,
                                        anchorSeatIndex = anchorSeatIndex,
                                        playerCount = players.size
                                    )
                                    val player = players[orderIndex]
                                    val isAnchor = orderIndex == 0
                                    val playerColor = Color(player.colorHex)
                                    val onPlayerColor = if (playerColor.luminance() > 0.52f) {
                                        Color(0xFF111827)
                                    } else {
                                        Color.White
                                    }

                                    Surface(
                                        onClick = { onSelectAnchorSeat(cell.seatIndex) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isAnchor) {
                                            playerColor.copy(alpha = 0.28f)
                                        } else {
                                            playerColor.copy(alpha = 0.13f)
                                        },
                                        border = BorderStroke(
                                            width = if (isAnchor) 2.5.dp else 1.dp,
                                            color = if (isAnchor) {
                                                playerColor
                                            } else {
                                                playerColor.copy(alpha = 0.45f)
                                            }
                                        )
                                    ) {
                                        RotatedBox(
                                            degrees = cell.rotationDegrees,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(
                                                        top = 8.dp,
                                                        bottom = 5.dp,
                                                        start = 6.dp,
                                                        end = 6.dp
                                                    ),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(
                                                        4.dp,
                                                        Alignment.CenterVertically
                                                    )
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (isAnchor) {
                                                            playerColor
                                                        } else {
                                                            playerColor.copy(alpha = 0.18f)
                                                        },
                                                        border = BorderStroke(
                                                            width = 1.dp,
                                                            color = if (isAnchor) {
                                                                playerColor
                                                            } else {
                                                                playerColor.copy(alpha = 0.55f)
                                                            }
                                                        )
                                                    ) {
                                                        Text(
                                                            text = "${orderIndex + 1}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isAnchor) {
                                                                onPlayerColor
                                                            } else {
                                                                playerColor
                                                            },
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(
                                                                horizontal = 7.dp,
                                                                vertical = 1.dp
                                                            )
                                                        )
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        PlayerAvatarBadge(
                                                            name = player.name,
                                                            colorHex = player.colorHex,
                                                            size = 18.dp
                                                        )
                                                        Text(
                                                            text = player.name,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = if (isAnchor) {
                                                                FontWeight.Bold
                                                            } else {
                                                                FontWeight.SemiBold
                                                            },
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                // Edge indicator along the phone border this seat faces
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 28.dp, height = 3.5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            playerColor.copy(
                                                                alpha = if (isAnchor) 0.95f else 0.5f
                                                            )
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Center clockwise turn-order indicator matching the live center hub
                    Surface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(30.dp),
                        shape = CircleShape,
                        color = Color(0xFF121826),
                        contentColor = CommanderGold,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.5.dp, CommanderGold.copy(alpha = 0.85f))
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Bottom screen bezel cue (gesture bar)
                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                )
            }
        }
    }
}

/**
 * Rotates [content] by 0°, 90°, -90°, or 180° while properly swapping width/height constraints
 * for quarter turns so rotated tabletop panels fill their cells cleanly without clipping.
 */
@Composable
private fun RotatedBox(
    degrees: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val swapAxes = abs(degrees) == 90
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val childConstraints = if (swapAxes) {
            Constraints(
                minWidth = constraints.minHeight,
                maxWidth = constraints.maxHeight,
                minHeight = constraints.minWidth,
                maxHeight = constraints.maxWidth
            )
        } else {
            constraints
        }
        val placeables = measurables.map { it.measure(childConstraints) }
        val layoutWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else if (swapAxes) {
            placeables.maxOfOrNull { it.height } ?: 0
        } else {
            placeables.maxOfOrNull { it.width } ?: 0
        }
        val layoutHeight = if (constraints.hasBoundedHeight) {
            constraints.maxHeight
        } else if (swapAxes) {
            placeables.maxOfOrNull { it.width } ?: 0
        } else {
            placeables.maxOfOrNull { it.height } ?: 0
        }
        layout(layoutWidth, layoutHeight) {
            placeables.forEach { placeable ->
                val x = (layoutWidth - placeable.width) / 2
                val y = (layoutHeight - placeable.height) / 2
                if (degrees == 0) {
                    placeable.place(x, y)
                } else {
                    placeable.placeWithLayer(x, y) {
                        rotationZ = degrees.toFloat()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CommanderTabletopBoard(
    match: CommanderMatch,
    canEdit: Boolean,
    soleWinner: CommanderSeat?,
    onAdjustLife: (String, Int) -> Unit,
    onSelectPlayer: (String) -> Unit,
    onOpenHub: () -> Unit,
    onDismissVictory: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onRematch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(match.players.size, match.tableLayout) {
        buildCommanderSeatGrid(match.players.size, match.tableLayout)
    }
    val denseMode = match.players.size >= 5

    Box(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEach { rowSpec ->
                Row(
                    modifier = Modifier
                        .weight(rowSpec.heightWeight)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSpec.cells.forEach { cell ->
                        val seat = match.players.getOrNull(cell.seatIndex) ?: return@forEach
                        CommanderSeatPanel(
                            seat = seat,
                            match = match,
                            rotationDegrees = cell.rotationDegrees,
                            canEdit = canEdit,
                            dense = denseMode,
                            onAdjustLife = { delta -> onAdjustLife(seat.id, delta) },
                            onOpenPlayerSheet = { onSelectPlayer(seat.id) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Center floating hub pill for tabletop controls, dice, fullscreen, undo, rematch
        Surface(
            onClick = onOpenHub,
            modifier = Modifier
                .align(Alignment.Center)
                .size(56.dp),
            shape = CircleShape,
            color = Color(0xFF121826),
            contentColor = CommanderGold,
            shadowElevation = 8.dp,
            border = BorderStroke(2.dp, CommanderGold.copy(alpha = 0.85f))
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = stringResource(R.string.commander_hub_title),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.commander_turn_short, match.turn),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        // Victory overlay pill when 1 player remains standing
        if (soleWinner != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp,
                border = BorderStroke(2.dp, CommanderGold)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = CommanderGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.commander_victory_banner, soleWinner.name),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            textAlign = TextAlign.Center
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PrimaryPillButton(
                            text = stringResource(CoreR.string.game_finish_save),
                            onClick = onSaveAndEndMatch,
                            horizontalPadding = 16.dp
                        )
                        if (canEdit) {
                            TonalPillButton(
                                text = stringResource(CoreR.string.game_reset_scores),
                                onClick = onRematch,
                                icon = Icons.Rounded.Replay
                            )
                        }
                    }
                    TextButton(onClick = onDismissVictory) {
                        Text(text = stringResource(R.string.commander_keep_playing))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CommanderSeatPanel(
    seat: CommanderSeat,
    match: CommanderMatch,
    rotationDegrees: Int,
    canEdit: Boolean,
    dense: Boolean,
    onAdjustLife: (Int) -> Unit,
    onOpenPlayerSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val playerAccent = Color(seat.colorHex)
    val baseSurface = MaterialTheme.colorScheme.surface
    val tintAlpha = if (seat.isEliminated) 0.08f else 0.22f
    val panelColor = playerAccent.copy(alpha = tintAlpha).compositeOver(baseSurface)
    val borderColor = when {
        seat.isEliminated -> CommanderCrimson.copy(alpha = 0.7f)
        match.monarchPlayerId == seat.id -> CommanderGold
        else -> playerAccent.copy(alpha = 0.7f)
    }

    var pendingDelta by remember(seat.id) { mutableIntStateOf(0) }
    var deltaNonce by remember(seat.id) { mutableIntStateOf(0) }
    LaunchedEffect(pendingDelta, deltaNonce) {
        if (pendingDelta != 0) {
            delay(2200)
            pendingDelta = 0
        }
    }

    fun applyDelta(delta: Int) {
        if (!canEdit) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pendingDelta += delta
        deltaNonce += 1
        onAdjustLife(delta)
    }

    Surface(
        modifier = modifier.clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = panelColor,
        border = BorderStroke(
            width = if (match.monarchPlayerId == seat.id || seat.isEliminated) 2.dp else 1.5.dp,
            color = borderColor
        )
    ) {
        RotatedBox(
            degrees = rotationDegrees,
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (seat.isEliminated) 0.72f else 1f)
            ) {
                val panelWidth = maxWidth
                val panelHeight = maxHeight
                val isWide = panelWidth > panelHeight
                val compactHeight = panelHeight < 185.dp || dense
                val narrowWide = isWide && panelWidth < 250.dp
                val spacious = panelWidth >= 310.dp && panelHeight >= 220.dp

                val lifeFontSize = when {
                    narrowWide -> 42.sp
                    isWide && panelHeight < 175.dp -> 52.sp
                    isWide && panelHeight < 210.dp -> 58.sp
                    spacious -> 68.sp
                    panelWidth < 180.dp -> 54.sp
                    else -> 62.sp
                }

                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                    if (isWide) {
                        val stepColWidth = when {
                            narrowWide -> 50.dp
                            spacious -> 78.dp
                            panelWidth < 310.dp -> 62.dp
                            else -> 68.dp
                        }
                        val showCountersLabel = !narrowWide
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    horizontal = if (narrowWide) 8.dp else 10.dp,
                                    vertical = if (compactHeight) 6.dp else 10.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(if (compactHeight) 4.dp else 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SeatPlayerHeaderPill(
                                seat = seat,
                                match = match,
                                playerAccent = playerAccent,
                                baseSurface = baseSurface,
                                compact = compactHeight,
                                onClick = onOpenPlayerSheet,
                                modifier = Modifier
                                    .wrapContentWidth()
                                    .widthIn(max = (panelWidth - 72.dp).coerceAtLeast(112.dp))
                            )

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(if (narrowWide) 6.dp else 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (canEdit) {
                                    Column(
                                        modifier = Modifier
                                            .width(stepColWidth)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        QuickStepPill(
                                            text = "−1",
                                            compact = narrowWide,
                                            onClick = { applyDelta(-1) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                        )
                                        QuickStepPill(
                                            text = "−5",
                                            compact = narrowWide,
                                            onClick = { applyDelta(-5) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        LifeTotalDisplay(
                                            life = seat.life,
                                            pendingDelta = pendingDelta,
                                            fontSize = lifeFontSize,
                                            deltaSlotHeight = if (compactHeight) 14.dp else 18.dp
                                        )
                                    }

                                    CommanderCountersChip(
                                        seat = seat,
                                        showLabel = showCountersLabel,
                                        compact = narrowWide,
                                        onClick = onOpenPlayerSheet
                                    )
                                }

                                if (canEdit) {
                                    Column(
                                        modifier = Modifier
                                            .width(stepColWidth)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        QuickStepPill(
                                            text = "+1",
                                            compact = narrowWide,
                                            onClick = { applyDelta(1) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                        )
                                        QuickStepPill(
                                            text = "+5",
                                            compact = narrowWide,
                                            onClick = { applyDelta(5) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Portrait / tall seat (e.g. 4-player Face-to-Face)
                        val narrowPortrait = panelWidth < 180.dp
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    horizontal = if (narrowPortrait) 8.dp else 12.dp,
                                    vertical = 10.dp
                                ),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SeatPlayerHeaderPill(
                                seat = seat,
                                match = match,
                                playerAccent = playerAccent,
                                baseSurface = baseSurface,
                                compact = narrowPortrait,
                                onClick = onOpenPlayerSheet,
                                modifier = Modifier.wrapContentWidth()
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                LifeTotalDisplay(
                                    life = seat.life,
                                    pendingDelta = pendingDelta,
                                    fontSize = lifeFontSize,
                                    deltaSlotHeight = 18.dp
                                )
                            }

                            if (canEdit) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        QuickStepPill(
                                            text = "−1",
                                            compact = narrowPortrait,
                                            onClick = { applyDelta(-1) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                        )
                                        QuickStepPill(
                                            text = "+1",
                                            compact = narrowPortrait,
                                            onClick = { applyDelta(1) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        QuickStepPill(
                                            text = "−5",
                                            compact = narrowPortrait,
                                            onClick = { applyDelta(-5) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                        )
                                        QuickStepPill(
                                            text = "+5",
                                            compact = narrowPortrait,
                                            onClick = { applyDelta(5) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            CommanderCountersChip(
                                seat = seat,
                                showLabel = true,
                                compact = false,
                                onClick = onOpenPlayerSheet
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeatPlayerHeaderPill(
    seat: CommanderSeat,
    match: CommanderMatch,
    playerAccent: Color,
    baseSurface: Color,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = baseSurface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, playerAccent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 4.dp else 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PlayerAvatarBadge(
                name = seat.name,
                colorHex = seat.colorHex,
                size = if (compact) 18.dp else 22.dp
            )
            Text(
                text = seat.name,
                style = if (compact) {
                    MaterialTheme.typography.labelLarge
                } else {
                    MaterialTheme.typography.titleSmall
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (match.firstPlayerId == seat.id) {
                SeatMiniBadge(
                    text = stringResource(R.string.commander_first_badge),
                    color = playerAccent
                )
            }
            if (match.monarchPlayerId == seat.id) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = stringResource(R.string.commander_monarch),
                    tint = CommanderGold,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (match.initiativePlayerId == seat.id) {
                Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = stringResource(R.string.commander_initiative),
                    tint = CommanderEmerald,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (seat.isEliminated) {
                SeatMiniBadge(
                    text = stringResource(R.string.commander_ko),
                    color = CommanderCrimson
                )
            }
        }
    }
}

@Composable
private fun LifeTotalDisplay(
    life: Int,
    pendingDelta: Int,
    fontSize: androidx.compose.ui.unit.TextUnit,
    deltaSlotHeight: Dp
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.height(deltaSlotHeight),
            contentAlignment = Alignment.Center
        ) {
            if (pendingDelta != 0) {
                Text(
                    text = if (pendingDelta > 0) "+$pendingDelta" else "$pendingDelta",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    color = if (pendingDelta > 0) CommanderEmerald else CommanderCrimson
                )
            }
        }
        Text(
            text = life.toString(),
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            lineHeight = fontSize,
            color = if (life <= 0) CommanderCrimson else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun QuickStepPill(
    text: String,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val negative = text.startsWith("-") || text.startsWith("−")
    val accent = if (negative) CommanderCrimson else CommanderEmerald
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = text,
                style = if (compact) {
                    MaterialTheme.typography.labelLarge
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CommanderCountersChip(
    seat: CommanderSeat,
    showLabel: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val maxCmdr = seat.maxCommanderDamageTaken
    val hasAnySecondary = maxCmdr > 0 || seat.poison > 0 || seat.commanderCasts > 0
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .height(if (compact) 34.dp else 38.dp)
                .widthIn(min = if (compact) 52.dp else 104.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.commander_counters_button),
                modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasAnySecondary) {
                if (showLabel) {
                    Text(
                        text = stringResource(R.string.commander_counters_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                if (maxCmdr > 0) {
                    SeatMiniBadge(
                        text = "⚔$maxCmdr",
                        color = if (maxCmdr >= CommanderRules.LETHAL_COMMANDER_DAMAGE) {
                            CommanderCrimson
                        } else {
                            CommanderGold
                        }
                    )
                }
                if (seat.poison > 0) {
                    SeatMiniBadge(
                        text = "☠${seat.poison}",
                        color = if (seat.poison >= CommanderRules.LETHAL_POISON_COUNTERS) {
                            CommanderCrimson
                        } else {
                            CommanderPoison
                        }
                    )
                }
                if (seat.commanderCasts > 0) {
                    SeatMiniBadge(
                        text = "+${seat.commanderTaxMana}",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SeatMiniBadge(
    text: String,
    color: Color
) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CommanderOverlays(
    match: CommanderMatch,
    canEdit: Boolean,
    canUndo: Boolean,
    isFullscreen: Boolean,
    inFullscreenDialog: Boolean,
    selectedPlayerId: String?,
    showHubMenu: Boolean,
    showEndConfirm: Boolean,
    lastDiceRoll: DiceRollSummary?,
    onSelectPlayer: (String) -> Unit,
    onDismissPlayer: () -> Unit,
    onDismissHub: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onAdjustLife: (String, Int) -> Unit,
    onAdjustCommanderDamage: (String, String, Int) -> Unit,
    onAdjustPoison: (String, Int) -> Unit,
    onAdjustCommanderCasts: (String, Int) -> Unit,
    onToggleMonarch: (String) -> Unit,
    onToggleInitiative: (String) -> Unit,
    onToggleConceded: (String) -> Unit,
    onSwapSeats: (String, String) -> Unit,
    onSetFirstPlayer: (String?) -> Unit,
    onSetTableLayout: (CommanderTableLayout) -> Unit,
    onSetLinkCommanderDamageToLife: (Boolean) -> Unit,
    onNextTurn: () -> Unit,
    onUndo: () -> Unit,
    onRematch: () -> Unit,
    onRequestEndMatch: () -> Unit,
    onDismissEndConfirm: () -> Unit,
    onSaveAndEndMatch: () -> Unit,
    onEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit,
    onUpdateDiceRoll: (DiceRollSummary) -> Unit
) {
    val selectedSeat = selectedPlayerId?.let { match.seat(it) }

    if (selectedSeat != null) {
        if (inFullscreenDialog) {
            OverlaySheetContainer(onDismiss = onDismissPlayer) {
                PlayerCommanderSheetContent(
                    match = match,
                    selectedSeat = selectedSeat,
                    canEdit = canEdit,
                    onSelectPlayer = onSelectPlayer,
                    onClose = onDismissPlayer,
                    onAdjustLife = onAdjustLife,
                    onAdjustCommanderDamage = onAdjustCommanderDamage,
                    onAdjustPoison = onAdjustPoison,
                    onAdjustCommanderCasts = onAdjustCommanderCasts,
                    onToggleMonarch = onToggleMonarch,
                    onToggleInitiative = onToggleInitiative,
                    onToggleConceded = onToggleConceded,
                    onSwapSeats = onSwapSeats,
                    onSetLinkCommanderDamageToLife = onSetLinkCommanderDamageToLife
                )
            }
        } else {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = onDismissPlayer,
                sheetState = sheetState
            ) {
                PlayerCommanderSheetContent(
                    match = match,
                    selectedSeat = selectedSeat,
                    canEdit = canEdit,
                    onSelectPlayer = onSelectPlayer,
                    onClose = onDismissPlayer,
                    onAdjustLife = onAdjustLife,
                    onAdjustCommanderDamage = onAdjustCommanderDamage,
                    onAdjustPoison = onAdjustPoison,
                    onAdjustCommanderCasts = onAdjustCommanderCasts,
                    onToggleMonarch = onToggleMonarch,
                    onToggleInitiative = onToggleInitiative,
                    onToggleConceded = onToggleConceded,
                    onSwapSeats = onSwapSeats,
                    onSetLinkCommanderDamageToLife = onSetLinkCommanderDamageToLife
                )
            }
        }
    }

    if (showHubMenu) {
        if (inFullscreenDialog) {
            OverlaySheetContainer(onDismiss = onDismissHub) {
                CommanderHubSheetContent(
                    match = match,
                    canEdit = canEdit,
                    canUndo = canUndo,
                    isFullscreen = isFullscreen,
                    lastDiceRoll = lastDiceRoll,
                    onClose = onDismissHub,
                    onToggleFullscreen = onToggleFullscreen,
                    onNextTurn = onNextTurn,
                    onUndo = onUndo,
                    onSetTableLayout = onSetTableLayout,
                    onSetFirstPlayer = onSetFirstPlayer,
                    onUpdateDiceRoll = onUpdateDiceRoll,
                    onRematch = onRematch,
                    onRequestEndMatch = onRequestEndMatch,
                    onOpenLiveStats = onOpenLiveStats,
                    onOpenLocalSync = onOpenLocalSync
                )
            }
        } else {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = onDismissHub,
                sheetState = sheetState
            ) {
                CommanderHubSheetContent(
                    match = match,
                    canEdit = canEdit,
                    canUndo = canUndo,
                    isFullscreen = isFullscreen,
                    lastDiceRoll = lastDiceRoll,
                    onClose = onDismissHub,
                    onToggleFullscreen = onToggleFullscreen,
                    onNextTurn = onNextTurn,
                    onUndo = onUndo,
                    onSetTableLayout = onSetTableLayout,
                    onSetFirstPlayer = onSetFirstPlayer,
                    onUpdateDiceRoll = onUpdateDiceRoll,
                    onRematch = onRematch,
                    onRequestEndMatch = onRequestEndMatch,
                    onOpenLiveStats = onOpenLiveStats,
                    onOpenLocalSync = onOpenLocalSync
                )
            }
        }
    }

    if (showEndConfirm) {
        AlertDialog(
            onDismissRequest = onDismissEndConfirm,
            title = { Text(stringResource(CoreR.string.game_end_confirm_title)) },
            text = { Text(stringResource(CoreR.string.game_end_confirm_body)) },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onEndMatch) {
                        Text(stringResource(CoreR.string.game_discard))
                    }
                    if (match.hasRecordedChanges) {
                        TextButton(onClick = onSaveAndEndMatch) {
                            Text(stringResource(CoreR.string.game_save_and_end))
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissEndConfirm) {
                    Text(stringResource(CoreR.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun OverlaySheetContainer(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Box(modifier = Modifier.padding(top = 12.dp)) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerCommanderSheetContent(
    match: CommanderMatch,
    selectedSeat: CommanderSeat,
    canEdit: Boolean,
    onSelectPlayer: (String) -> Unit,
    onClose: () -> Unit,
    onAdjustLife: (String, Int) -> Unit,
    onAdjustCommanderDamage: (String, String, Int) -> Unit,
    onAdjustPoison: (String, Int) -> Unit,
    onAdjustCommanderCasts: (String, Int) -> Unit,
    onToggleMonarch: (String) -> Unit,
    onToggleInitiative: (String) -> Unit,
    onToggleConceded: (String) -> Unit,
    onSwapSeats: (String, String) -> Unit,
    onSetLinkCommanderDamageToLife: (Boolean) -> Unit
) {
    val opponents = remember(match.players, selectedSeat.id) {
        match.players.filter { it.id != selectedSeat.id }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                PlayerAvatarBadge(
                    name = selectedSeat.name,
                    colorHex = selectedSeat.colorHex,
                    size = 34.dp
                )
                Text(
                    text = selectedSeat.name,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(CoreR.string.action_close)
                )
            }
        }

        // Player switcher row — select any user directly
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            match.players.forEach { seat ->
                SelectablePillChip(
                    label = "${seat.name} (${seat.life})",
                    selected = seat.id == selectedSeat.id,
                    onClick = { onSelectPlayer(seat.id) },
                    leadingDotColor = Color(seat.colorHex)
                )
            }
        }

        // Quick life total control
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.commander_life_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SheetDeltaChip("-10", enabled = canEdit) { onAdjustLife(selectedSeat.id, -10) }
                        SheetDeltaChip("-5", enabled = canEdit) { onAdjustLife(selectedSeat.id, -5) }
                        SheetDeltaChip("-1", enabled = canEdit) { onAdjustLife(selectedSeat.id, -1) }
                    }
                    Text(
                        text = selectedSeat.life.toString(),
                        style = MaterialTheme.typography.headlineLargeEmphasized.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (selectedSeat.life <= 0) CommanderCrimson else MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SheetDeltaChip("+1", enabled = canEdit) { onAdjustLife(selectedSeat.id, 1) }
                        SheetDeltaChip("+5", enabled = canEdit) { onAdjustLife(selectedSeat.id, 5) }
                        SheetDeltaChip("+10", enabled = canEdit) { onAdjustLife(selectedSeat.id, 10) }
                    }
                }
            }
        }

        // Commander Damage Taken (per opponent)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.commander_damage_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.commander_link_life_short),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Switch(
                            checked = match.linkCommanderDamageToLife,
                            enabled = canEdit,
                            onCheckedChange = onSetLinkCommanderDamageToLife
                        )
                    }
                }

                opponents.forEach { attacker ->
                    val damage = selectedSeat.commanderDamageFrom(attacker.id)
                    val lethal = damage >= CommanderRules.LETHAL_COMMANDER_DAMAGE
                    val progress = (damage.toFloat() / CommanderRules.LETHAL_COMMANDER_DAMAGE.toFloat()).coerceIn(0f, 1f)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerAvatarBadge(
                                name = attacker.name,
                                colorHex = attacker.colorHex,
                                size = 26.dp
                            )
                            Text(
                                text = attacker.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (lethal) {
                                SeatMiniBadge(
                                    text = stringResource(R.string.commander_lethal),
                                    color = CommanderCrimson
                                )
                            }
                            Text(
                                text = damage.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Bold,
                                color = if (lethal) CommanderCrimson else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SheetDeltaChip("-5", enabled = canEdit && damage > 0) {
                                onAdjustCommanderDamage(selectedSeat.id, attacker.id, -5)
                            }
                            SheetDeltaChip("-1", enabled = canEdit && damage > 0) {
                                onAdjustCommanderDamage(selectedSeat.id, attacker.id, -1)
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = if (lethal) CommanderCrimson else Color(attacker.colorHex),
                                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            SheetDeltaChip("+1", enabled = canEdit) {
                                onAdjustCommanderDamage(selectedSeat.id, attacker.id, 1)
                            }
                            SheetDeltaChip("+5", enabled = canEdit) {
                                onAdjustCommanderDamage(selectedSeat.id, attacker.id, 5)
                            }
                        }
                    }
                }
            }
        }

        // Poison & Commander Tax cards side by side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CounterCard(
                title = stringResource(R.string.commander_poison),
                valueText = "${selectedSeat.poison} / ${CommanderRules.LETHAL_POISON_COUNTERS}",
                subtitle = if (selectedSeat.poison >= CommanderRules.LETHAL_POISON_COUNTERS) {
                    stringResource(R.string.commander_lethal)
                } else {
                    null
                },
                accentColor = if (selectedSeat.poison >= CommanderRules.LETHAL_POISON_COUNTERS) {
                    CommanderCrimson
                } else {
                    CommanderPoison
                },
                canDecrement = canEdit && selectedSeat.poison > 0,
                canIncrement = canEdit,
                onDecrement = { onAdjustPoison(selectedSeat.id, -1) },
                onIncrement = { onAdjustPoison(selectedSeat.id, 1) },
                modifier = Modifier.weight(1f)
            )
            CounterCard(
                title = stringResource(R.string.commander_tax),
                valueText = "+${selectedSeat.commanderTaxMana}",
                subtitle = stringResource(R.string.commander_casts_label, selectedSeat.commanderCasts),
                accentColor = MaterialTheme.colorScheme.primary,
                canDecrement = canEdit && selectedSeat.commanderCasts > 0,
                canIncrement = canEdit,
                onDecrement = { onAdjustCommanderCasts(selectedSeat.id, -1) },
                onIncrement = { onAdjustCommanderCasts(selectedSeat.id, 1) },
                modifier = Modifier.weight(1f)
            )
        }

        // Tabletop Status toggles (Monarch / Initiative / Concede)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.commander_counters_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectablePillChip(
                    label = stringResource(R.string.commander_monarch),
                    selected = match.monarchPlayerId == selectedSeat.id,
                    onClick = { if (canEdit) onToggleMonarch(selectedSeat.id) },
                    leadingIcon = Icons.Rounded.EmojiEvents
                )
                SelectablePillChip(
                    label = stringResource(R.string.commander_initiative),
                    selected = match.initiativePlayerId == selectedSeat.id,
                    onClick = { if (canEdit) onToggleInitiative(selectedSeat.id) },
                    leadingIcon = Icons.Rounded.Explore
                )
                SelectablePillChip(
                    label = stringResource(
                        if (selectedSeat.conceded) R.string.commander_revive else R.string.commander_concede
                    ),
                    selected = selectedSeat.conceded,
                    onClick = { if (canEdit) onToggleConceded(selectedSeat.id) },
                    leadingIcon = Icons.Rounded.Stop
                )
            }
        }

        // Swap tabletop seat with another player
        if (canEdit && opponents.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.commander_swap_seat),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    opponents.forEach { other ->
                        OutlinedPillButton(
                            text = other.name,
                            onClick = { onSwapSeats(selectedSeat.id, other.id) },
                            icon = Icons.Rounded.SwapHoriz,
                            height = 36.dp,
                            horizontalPadding = 12.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CounterCard(
    title: String,
    valueText: String,
    subtitle: String?,
    accentColor: Color,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SheetDeltaChip("-1", enabled = canDecrement, onClick = onDecrement)
                SheetDeltaChip("+1", enabled = canIncrement, onClick = onIncrement)
            }
        }
    }
}

@Composable
private fun SheetDeltaChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CommanderHubSheetContent(
    match: CommanderMatch,
    canEdit: Boolean,
    canUndo: Boolean,
    isFullscreen: Boolean,
    lastDiceRoll: DiceRollSummary?,
    onClose: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onNextTurn: () -> Unit,
    onUndo: () -> Unit,
    onSetTableLayout: (CommanderTableLayout) -> Unit,
    onSetFirstPlayer: (String?) -> Unit,
    onUpdateDiceRoll: (DiceRollSummary) -> Unit,
    onRematch: () -> Unit,
    onRequestEndMatch: () -> Unit,
    onOpenLiveStats: (() -> Unit)?,
    onOpenLocalSync: () -> Unit
) {
    val d20Label = stringResource(R.string.commander_roll_d20)
    val d6Label = stringResource(R.string.commander_roll_d6)
    val coinLabel = stringResource(R.string.commander_flip_coin)
    val headsLabel = stringResource(R.string.commander_coin_heads)
    val tailsLabel = stringResource(R.string.commander_coin_tails)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.commander_hub_title),
                    style = MaterialTheme.typography.titleLargeEmphasized
                )
                Text(
                    text = "${match.groupName} · ${stringResource(R.string.commander_turn_label, match.turn)} · ${
                        stringResource(R.string.commander_survivors_badge, match.standingPlayers().size, match.players.size)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(CoreR.string.action_close)
                )
            }
        }

        // Primary tabletop quick controls
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PrimaryPillButton(
                text = stringResource(
                    if (isFullscreen) R.string.commander_fullscreen_exit else R.string.commander_fullscreen_enter
                ),
                onClick = onToggleFullscreen,
                icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                horizontalPadding = 16.dp
            )
            if (canEdit) {
                TonalPillButton(
                    text = stringResource(R.string.commander_next_turn),
                    onClick = onNextTurn,
                    icon = Icons.Rounded.SkipNext
                )
                OutlinedPillButton(
                    text = stringResource(CoreR.string.game_undo),
                    onClick = onUndo,
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    enabled = canUndo
                )
            }
        }

        // 4-player seating orientation switch
        if (canEdit && match.players.size == 4) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.commander_layout_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectablePillChip(
                        label = stringResource(R.string.commander_layout_side),
                        selected = match.tableLayout == CommanderTableLayout.SIDE_BY_SIDE,
                        onClick = { onSetTableLayout(CommanderTableLayout.SIDE_BY_SIDE) }
                    )
                    SelectablePillChip(
                        label = stringResource(R.string.commander_layout_face),
                        selected = match.tableLayout == CommanderTableLayout.FACE_TO_FACE,
                        onClick = { onSetTableLayout(CommanderTableLayout.FACE_TO_FACE) }
                    )
                }
            }
        }

        // Dice & Random First Player Roller
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.commander_dice_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TonalPillButton(
                        text = stringResource(R.string.commander_roll_first),
                        onClick = {
                            val result = rollForFirstPlayer(match.players)
                            if (result != null) {
                                val (winner, rolls) = result
                                if (canEdit) onSetFirstPlayer(winner.id)
                                onUpdateDiceRoll(
                                    DiceRollSummary(
                                        label = d20Label,
                                        valueText = rolls[winner.id].toString(),
                                        firstPlayerRolls = rolls,
                                        winnerName = winner.name
                                    )
                                )
                            }
                        },
                        icon = Icons.Rounded.AutoAwesome
                    )
                    OutlinedPillButton(
                        text = d20Label,
                        onClick = {
                            onUpdateDiceRoll(
                                DiceRollSummary(
                                    label = d20Label,
                                    valueText = Random.nextInt(1, 21).toString()
                                )
                            )
                        },
                        icon = Icons.Rounded.Casino,
                        height = 40.dp
                    )
                    OutlinedPillButton(
                        text = d6Label,
                        onClick = {
                            onUpdateDiceRoll(
                                DiceRollSummary(
                                    label = d6Label,
                                    valueText = Random.nextInt(1, 7).toString()
                                )
                            )
                        },
                        icon = Icons.Rounded.Casino,
                        height = 40.dp
                    )
                    OutlinedPillButton(
                        text = coinLabel,
                        onClick = {
                            val resultText = if (Random.nextBoolean()) headsLabel else tailsLabel
                            onUpdateDiceRoll(
                                DiceRollSummary(
                                    label = coinLabel,
                                    valueText = resultText
                                )
                            )
                        },
                        height = 40.dp
                    )
                }

                lastDiceRoll?.let { roll ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, CommanderGold.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (roll.winnerName != null) {
                                Text(
                                    text = stringResource(R.string.commander_first_player_result, roll.winnerName),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CommanderGold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    match.players.forEach { seat ->
                                        val score = roll.firstPlayerRolls[seat.id] ?: return@forEach
                                        val isWinner = seat.name == roll.winnerName
                                        SeatMiniBadge(
                                            text = "${seat.name}: $score",
                                            color = if (isWinner) CommanderGold else Color(seat.colorHex)
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.commander_roll_result, roll.label, roll.valueText),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = CommanderGold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Session actions
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onOpenLiveStats != null) {
                OutlinedPillButton(
                    text = stringResource(CoreR.string.game_live_stats),
                    onClick = onOpenLiveStats,
                    icon = Icons.Rounded.BarChart
                )
            }
            OutlinedPillButton(
                text = stringResource(CoreR.string.sync_button),
                onClick = onOpenLocalSync,
                icon = Icons.Rounded.WifiTethering
            )
            if (canEdit) {
                OutlinedPillButton(
                    text = stringResource(CoreR.string.game_reset_scores),
                    onClick = onRematch,
                    icon = Icons.Rounded.Replay
                )
            }
            OutlinedPillButton(
                text = stringResource(CoreR.string.game_end),
                onClick = onRequestEndMatch,
                icon = Icons.Rounded.Stop,
                contentColor = MaterialTheme.colorScheme.error
            )
        }
    }
}

private fun rollForFirstPlayer(players: List<CommanderSeat>): Pair<CommanderSeat, Map<String, Int>>? {
    if (players.isEmpty()) return null
    val rolls = players.associate { it.id to Random.nextInt(1, 21) }.toMutableMap()
    // Break any tie for the highest roll so a clear single first player always wins
    var attempts = 0
    while (attempts < 12) {
        val maxVal = rolls.values.max()
        val tied = players.filter { rolls[it.id] == maxVal }
        if (tied.size == 1) {
            return tied.first() to rolls
        }
        tied.forEach { rolls[it.id] = Random.nextInt(1, 21) }
        attempts += 1
    }
    val winner = players.maxBy { rolls[it.id] ?: 0 }
    return winner to rolls
}
