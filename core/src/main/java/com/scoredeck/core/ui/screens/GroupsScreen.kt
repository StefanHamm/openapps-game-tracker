package com.scoredeck.core.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.model.ActiveGroupPlayMatch
import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.ui.components.GameMark
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.TonalPillButton
import com.scoredeck.core.ui.theme.GroupAccentPalette
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(
    groups: List<PlayerGroup>,
    deletedGroups: List<PlayerGroup> = emptyList(),
    onUpsertGroup: (PlayerGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onRestoreGroup: (String) -> Unit = {},
    onForgetDeletedGroup: (String) -> Unit = {},
    onPlayWithGroup: (PlayerGroup) -> Unit,
    activePlayMatch: ActiveGroupPlayMatch? = null,
    onReplaceActiveMatch: (PlayerGroup, Boolean) -> Unit = { group, _ -> onPlayWithGroup(group) },
    onResumeActiveMatch: () -> Unit = {},
    playGame: GameDescriptor? = null,
    modifier: Modifier = Modifier
) {
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<PlayerGroup?>(null) }
    var groupPendingDelete by remember { mutableStateOf<PlayerGroup?>(null) }
    var groupPendingPlay by remember { mutableStateOf<PlayerGroup?>(null) }

    LaunchedEffect(activePlayMatch == null) {
        if (activePlayMatch == null) {
            groupPendingPlay = null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.groups_title),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                PrimaryPillButton(
                    text = stringResource(R.string.groups_new_button),
                    icon = Icons.Rounded.Add,
                    onClick = {
                        editingGroup = null
                        showEditorSheet = true
                    }
                )
            }
        }

        if (groups.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.largeIncreased,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.groups_empty_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.groups_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        PrimaryPillButton(
                            text = stringResource(R.string.groups_new_button),
                            icon = Icons.Rounded.Add,
                            onClick = {
                                editingGroup = null
                                showEditorSheet = true
                            }
                        )
                    }
                }
            }
        } else {
            items(groups, key = { it.id }) { group ->
                GroupCard(
                    group = group,
                    playGame = playGame,
                    onPlay = {
                        if (activePlayMatch != null) {
                            groupPendingPlay = group
                        } else {
                            onPlayWithGroup(group)
                        }
                    },
                    onEdit = {
                        editingGroup = group
                        showEditorSheet = true
                    },
                    onDelete = { groupPendingDelete = group }
                )
            }
        }

        if (deletedGroups.isNotEmpty()) {
            item(key = "recently-deleted-header") {
                Text(
                    text = stringResource(R.string.groups_recently_deleted),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }
            items(deletedGroups, key = { "deleted-${it.id}" }) { group ->
                DeletedGroupCard(
                    group = group,
                    onRestore = { onRestoreGroup(group.id) },
                    onForget = { onForgetDeletedGroup(group.id) }
                )
            }
        }
    }

    if (showEditorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditorSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            GroupEditorSheetContent(
                initialGroup = editingGroup,
                onSave = { saved ->
                    onUpsertGroup(saved)
                    showEditorSheet = false
                },
                onCancel = { showEditorSheet = false }
            )
        }
    }

    groupPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { groupPendingDelete = null },
            title = { Text(stringResource(R.string.group_delete_confirm_title, target.name)) },
            text = { Text(stringResource(R.string.group_delete_confirm_body)) },
            confirmButton = {
                PrimaryPillButton(
                    text = stringResource(R.string.groups_delete_button),
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    onClick = {
                        onDeleteGroup(target.id)
                        groupPendingDelete = null
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { groupPendingDelete = null },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }
        )
    }

    val pendingPlay = groupPendingPlay
    if (pendingPlay != null && activePlayMatch != null) {
        RunningGameConflictDialog(
            activeMatch = activePlayMatch,
            requestedGroup = pendingPlay,
            onResumeCurrent = {
                groupPendingPlay = null
                onResumeActiveMatch()
            },
            onSaveAndStartNew = {
                groupPendingPlay = null
                onReplaceActiveMatch(pendingPlay, true)
            },
            onDiscardAndStartNew = {
                groupPendingPlay = null
                onReplaceActiveMatch(pendingPlay, false)
            },
            onDismiss = { groupPendingPlay = null }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RunningGameConflictDialog(
    activeMatch: ActiveGroupPlayMatch,
    requestedGroup: PlayerGroup,
    onResumeCurrent: () -> Unit,
    onSaveAndStartNew: () -> Unit,
    onDiscardAndStartNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val gameTitle = activeMatch.gameTitle?.takeIf { it.isNotBlank() }
    val activeGroupName = activeMatch.activeGroupName?.takeIf { it.isNotBlank() }
    val canSave = activeMatch.canSaveProgress && !activeMatch.isSyncedGuest

    val title = if (gameTitle != null) {
        stringResource(R.string.groups_running_title, gameTitle)
    } else {
        stringResource(R.string.groups_running_title_generic)
    }
    val body = when {
        activeMatch.isSyncedGuest && activeGroupName != null ->
            stringResource(R.string.groups_running_body_guest, activeGroupName, requestedGroup.name)

        activeMatch.isSyncedGuest ->
            stringResource(R.string.groups_running_body_guest_generic, requestedGroup.name)

        activeGroupName != null && activeGroupName.equals(requestedGroup.name, ignoreCase = true) ->
            stringResource(R.string.groups_running_body_same_group, activeGroupName)

        activeGroupName != null ->
            stringResource(R.string.groups_running_body_other_group, activeGroupName, requestedGroup.name)

        else ->
            stringResource(R.string.groups_running_body_generic, requestedGroup.name)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrimaryPillButton(
                    text = stringResource(R.string.groups_running_resume),
                    onClick = onResumeCurrent,
                    horizontalPadding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                if (canSave) {
                    TonalPillButton(
                        text = stringResource(R.string.groups_running_save_and_start),
                        onClick = onSaveAndStartNew,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedPillButton(
                    text = stringResource(
                        if (canSave) R.string.groups_running_discard_and_start
                        else R.string.groups_running_start_new
                    ),
                    contentColor = MaterialTheme.colorScheme.error,
                    onClick = onDiscardAndStartNew,
                    height = 46.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }
        }
    )
}

@Composable
private fun GroupPlayIcon(
    game: GameDescriptor,
    contentDescription: String?
) {
    GameMark(
        descriptor = game,
        contentDescription = contentDescription,
        modifier = Modifier.size(32.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GroupCard(
    group: PlayerGroup,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    playGame: GameDescriptor? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(group.accentColorHex))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = stringResource(R.string.groups_player_count, group.players.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                group.players.forEach { player ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 5.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            PlayerAvatarBadge(
                                name = player.name,
                                colorHex = player.colorHex,
                                size = 24.dp
                            )
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val playName = playGame?.let { game ->
                    stringResource(R.string.groups_play_named, stringResource(game.titleRes))
                }
                PrimaryPillButton(
                    text = stringResource(R.string.groups_play_button),
                    icon = if (playGame == null) Icons.Rounded.PlayArrow else null,
                    leading = playGame?.let { game ->
                        {
                            GroupPlayIcon(
                                game = game,
                                contentDescription = playName
                            )
                        }
                    },
                    onClick = onPlay,
                    horizontalPadding = 16.dp,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(50.dp),
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.groups_edit_button),
                        modifier = Modifier.size(20.dp)
                    )
                }
                OutlinedIconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(50.dp),
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.outlinedIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.groups_delete_button),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeletedGroupCard(
    group: PlayerGroup,
    onRestore: () -> Unit,
    onForget: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(group.accentColorHex))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = stringResource(R.string.groups_player_count, group.players.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (group.players.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = group.players.joinToString { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TonalPillButton(
                    text = stringResource(R.string.groups_restore_button),
                    icon = Icons.Rounded.Restore,
                    onClick = onRestore,
                    modifier = Modifier.weight(1f)
                )
                OutlinedIconButton(
                    onClick = onForget,
                    modifier = Modifier.size(42.dp),
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.outlinedIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.groups_forget_deleted),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GroupEditorSheetContent(
    initialGroup: PlayerGroup?,
    onSave: (PlayerGroup) -> Unit,
    onCancel: () -> Unit
) {
    var groupName by remember(initialGroup) { mutableStateOf(initialGroup?.name.orEmpty()) }
    var accentColor by remember(initialGroup) {
        mutableLongStateOf(initialGroup?.accentColorHex ?: GroupAccentPalette.first())
    }
    var newPlayerName by remember { mutableStateOf("") }
    val players = remember(initialGroup) {
        mutableStateListOf<Player>().apply {
            if (initialGroup != null) addAll(initialGroup.players)
        }
    }

    fun addCurrentPlayer() {
        val trimmed = newPlayerName.trim()
        if (trimmed.isNotEmpty()) {
            val nextColor = GroupAccentPalette[players.size % GroupAccentPalette.size]
            players.add(Player(name = trimmed, colorHex = nextColor))
            newPlayerName = ""
        }
    }

    val canSave = groupName.trim().isNotEmpty() && players.size >= 2

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(
                if (initialGroup == null) R.string.group_editor_create_title
                else R.string.group_editor_edit_title
            ),
            style = MaterialTheme.typography.headlineSmallEmphasized
        )

        OutlinedTextField(
            value = groupName,
            onValueChange = { groupName = it },
            label = { Text(stringResource(R.string.group_name_label)) },
            placeholder = { Text(stringResource(R.string.group_name_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.group_color_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val density = LocalDensity.current
                val swatchSize = 34.dp
                val minGap = 6.dp
                val preferredGap = 10.dp
                val count = GroupAccentPalette.size

                val availablePx = constraints.maxWidth
                val swatchPx = with(density) { swatchSize.roundToPx() }
                val minGapPx = with(density) { minGap.roundToPx() }
                val preferredGapPx = with(density) { preferredGap.roundToPx() }
                val fitsSingleRow = !constraints.hasBoundedWidth || count <= 1 ||
                    (swatchPx * count + minGapPx * (count - 1)) <= availablePx
                val horizontalGap = if (constraints.hasBoundedWidth && fitsSingleRow && count > 1) {
                    val maxGapPx = (availablePx - swatchPx * count) / (count - 1)
                    with(density) { maxGapPx.coerceIn(minGapPx, preferredGapPx).toDp() }
                } else {
                    preferredGap
                }
                val maxPerRow = if (fitsSingleRow) count else ((count + 1) / 2).coerceAtLeast(1)

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(horizontalGap),
                    verticalArrangement = Arrangement.spacedBy(preferredGap),
                    maxItemsInEachRow = maxPerRow
                ) {
                    GroupAccentPalette.forEach { hex ->
                        val selected = hex == accentColor
                        Box(
                            modifier = Modifier
                                .size(swatchSize)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { accentColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.group_players_label, players.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newPlayerName,
                    onValueChange = { newPlayerName = it },
                    placeholder = { Text(stringResource(R.string.group_add_player_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { addCurrentPlayer() }),
                    modifier = Modifier.weight(1f)
                )
                TonalPillButton(
                    text = stringResource(R.string.group_add_player_button),
                    icon = Icons.Rounded.Add,
                    enabled = newPlayerName.trim().isNotEmpty(),
                    onClick = { addCurrentPlayer() },
                    height = 54.dp
                )
            }

            if (players.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    players.forEach { player ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlayerAvatarBadge(
                                    name = player.name,
                                    colorHex = player.colorHex,
                                    size = 24.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                IconButton(
                                    onClick = { players.remove(player) },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (players.size < 2) {
                Text(
                    text = stringResource(R.string.group_min_players_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedPillButton(
                text = stringResource(R.string.action_cancel),
                onClick = onCancel,
                height = 50.dp,
                modifier = Modifier.weight(1f)
            )
            PrimaryPillButton(
                text = stringResource(R.string.group_save_button),
                enabled = canSave,
                onClick = {
                    val saved = PlayerGroup(
                        id = initialGroup?.id ?: UUID.randomUUID().toString(),
                        name = groupName.trim(),
                        accentColorHex = accentColor,
                        players = players.toList()
                    )
                    onSave(saved)
                },
                modifier = Modifier.weight(1.4f)
            )
        }
    }
}
