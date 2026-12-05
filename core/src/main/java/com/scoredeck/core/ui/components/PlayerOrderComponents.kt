package com.scoredeck.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.scoredeck.core.R
import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.model.PlayerOrder

/**
 * Compact numbered player-order preview with a "Reorder" button that opens the shared
 * [PlayerOrderSheet]. Intended for game launcher screens where player order matters.
 *
 * Saving in the sheet calls [onSaveOrder] with the new ordered player IDs so the group's
 * saved player order is overwritten.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerOrderPreviewSection(
    group: PlayerGroup,
    onSaveOrder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.player_order_title),
    sheetSubtitle: String? = null,
    roleLabelForIndex: (@Composable (index: Int, totalPlayers: Int) -> String?)? = null
) {
    var showReorderSheet by remember(group.id) { mutableStateOf(false) }
    val canReorder = group.players.size >= 2

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (canReorder) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedPillButton(
                    text = stringResource(R.string.player_order_reorder_button),
                    icon = Icons.Rounded.SwapVert,
                    onClick = { showReorderSheet = true },
                    height = 34.dp,
                    horizontalPadding = 12.dp
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            group.players.forEachIndexed { index, player ->
                val roleLabel = roleLabelForIndex?.invoke(index, group.players.size)
                val chipModifier = if (canReorder) {
                    Modifier
                        .clip(CircleShape)
                        .clickable { showReorderSheet = true }
                } else {
                    Modifier
                }
                Surface(
                    modifier = chipModifier,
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == 0) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (index == 0) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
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
                        if (!roleLabel.isNullOrBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = roleLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReorderSheet) {
        PlayerOrderSheet(
            groupName = group.name,
            players = group.players,
            subtitle = sheetSubtitle,
            roleLabelForIndex = roleLabelForIndex,
            onSaveOrder = { orderedIds ->
                onSaveOrder(orderedIds)
                showReorderSheet = false
            },
            onDismiss = { showReorderSheet = false }
        )
    }
}

/**
 * Shared modal bottom sheet for rearranging a group's player order via drag-and-drop,
 * up/down arrow buttons, or Shuffle. Confirming calls [onSaveOrder] to overwrite the group order.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerOrderSheet(
    groupName: String,
    players: List<Player>,
    onSaveOrder: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.player_order_sheet_title),
    subtitle: String? = null,
    roleLabelForIndex: (@Composable (index: Int, totalPlayers: Int) -> String?)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    var workingPlayers by remember(players) { mutableStateOf(players) }
    val initialIds = remember(players) { players.map { it.id } }
    val hasChanges = remember(workingPlayers, initialIds) {
        workingPlayers.map { it.id } != initialIds
    }

    val listState = rememberLazyListState()
    var draggingPlayerId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle ?: stringResource(R.string.player_order_sheet_subtitle, groupName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedPillButton(
                    text = stringResource(R.string.player_order_shuffle),
                    icon = Icons.Rounded.Shuffle,
                    enabled = workingPlayers.size >= 2,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        workingPlayers = PlayerOrder.shuffled(workingPlayers)
                    },
                    height = 38.dp,
                    horizontalPadding = 14.dp
                )
                if (hasChanges) {
                    OutlinedPillButton(
                        text = stringResource(R.string.player_order_reset),
                        icon = Icons.Rounded.Refresh,
                        onClick = {
                            workingPlayers = players
                        },
                        height = 38.dp,
                        horizontalPadding = 14.dp
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(workingPlayers, key = { _, player -> player.id }) { index, player ->
                    val isDragging = draggingPlayerId == player.id
                    val roleLabel = roleLabelForIndex?.invoke(index, workingPlayers.size)
                    val elevation by animateDpAsState(
                        targetValue = if (isDragging) 6.dp else 0.dp,
                        label = "playerOrderElevation"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isDragging) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        label = "playerOrderBorder"
                    )
                    val containerColor by animateColorAsState(
                        targetValue = if (isDragging) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        label = "playerOrderContainer"
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = containerColor,
                        border = BorderStroke(if (isDragging) 1.5.dp else 1.dp, borderColor),
                        shadowElevation = elevation
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .pointerInput(player.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingPlayerId = player.id
                                                dragOffsetY = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragEnd = {
                                                draggingPlayerId = null
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingPlayerId = null
                                                dragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y
                                                val currentIdx = workingPlayers.indexOfFirst { it.id == player.id }
                                                if (currentIdx < 0) return@detectDragGestures
                                                val itemInfo = listState.layoutInfo.visibleItemsInfo
                                                    .firstOrNull { it.key == player.id }
                                                val rowStepPx = (itemInfo?.size ?: 140) + 20
                                                if (dragOffsetY > rowStepPx * 0.55f && currentIdx < workingPlayers.lastIndex) {
                                                    workingPlayers = PlayerOrder.move(workingPlayers, currentIdx, currentIdx + 1)
                                                    dragOffsetY -= rowStepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else if (dragOffsetY < -rowStepPx * 0.55f && currentIdx > 0) {
                                                    workingPlayers = PlayerOrder.move(workingPlayers, currentIdx, currentIdx - 1)
                                                    dragOffsetY += rowStepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = stringResource(R.string.player_order_drag_handle, player.name),
                                    tint = if (isDragging) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (index == 0) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (index == 0) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            PlayerAvatarBadge(
                                name = player.name,
                                colorHex = player.colorHex,
                                size = 30.dp
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (!roleLabel.isNullOrBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = roleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        workingPlayers = PlayerOrder.move(workingPlayers, index, index - 1)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                enabled = index > 0,
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.player_order_move_up, player.name),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (index < workingPlayers.lastIndex) {
                                        workingPlayers = PlayerOrder.move(workingPlayers, index, index + 1)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                enabled = index < workingPlayers.lastIndex,
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.player_order_move_down, player.name),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedPillButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    height = 50.dp,
                    modifier = Modifier.weight(1f)
                )
                PrimaryPillButton(
                    text = stringResource(R.string.player_order_save),
                    onClick = { onSaveOrder(workingPlayers.map { it.id }) },
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    }
}
