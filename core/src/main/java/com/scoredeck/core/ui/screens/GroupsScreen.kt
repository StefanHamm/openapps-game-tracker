package com.scoredeck.core.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.scoredeck.core.R
import com.scoredeck.core.data.GroupOrder
import com.scoredeck.core.game.GameDescriptor
import com.scoredeck.core.model.ActiveGroupPlayMatch
import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import com.scoredeck.core.ui.components.GameMark
import com.scoredeck.core.ui.components.LockTabSwipe
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PlayerAvatarBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.TonalPillButton
import com.scoredeck.core.ui.theme.GroupAccentPalette
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val GROUPS_HEADER_KEY = "__groups_header__"
private const val GROUPS_DELETED_HEADER_KEY = "__groups_deleted_header__"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun GroupsScreen(
    groups: List<PlayerGroup>,
    deletedGroups: List<PlayerGroup> = emptyList(),
    onUpsertGroup: (PlayerGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onRestoreGroup: (String) -> Unit = {},
    onForgetDeletedGroup: (String) -> Unit = {},
    onReorderGroups: (List<String>) -> Unit = {},
    onPlayWithGroup: (PlayerGroup) -> Unit,
    activePlayMatch: ActiveGroupPlayMatch? = null,
    onReplaceActiveMatch: (PlayerGroup, Boolean) -> Unit = { group, _ -> onPlayWithGroup(group) },
    onResumeActiveMatch: () -> Unit = {},
    playGame: GameDescriptor? = null,
    playableGames: List<GameDescriptor> = emptyList(),
    activeMatchesByGameId: Map<String, ActiveGroupPlayMatch> = emptyMap(),
    onPlayGroupWithGame: (PlayerGroup, GameDescriptor) -> Unit = { group, _ -> onPlayWithGroup(group) },
    onReplaceGroupWithGame: (PlayerGroup, GameDescriptor, Boolean) -> Unit =
        { group, _, savePrevious -> onReplaceActiveMatch(group, savePrevious) },
    onResumeGroupGame: (GameDescriptor) -> Unit = { onResumeActiveMatch() },
    modifier: Modifier = Modifier
) {
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<PlayerGroup?>(null) }
    var groupPendingDelete by remember { mutableStateOf<PlayerGroup?>(null) }
    var pendingPlay by remember { mutableStateOf<PendingGroupPlay?>(null) }
    var groupPendingGamePick by remember { mutableStateOf<PlayerGroup?>(null) }
    var isEditing by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(groups.isEmpty()) {
        if (groups.isEmpty()) isEditing = false
    }

    val currentPending = pendingPlay
    LaunchedEffect(currentPending?.game?.id, currentPending?.group?.id, activePlayMatch, activeMatchesByGameId) {
        val current = pendingPlay ?: return@LaunchedEffect
        val stillRunning = if (current.game != null) {
            activeMatchesByGameId[current.game.id] != null
        } else {
            activePlayMatch != null
        }
        if (!stillRunning) pendingPlay = null
    }

    LockTabSwipe(locked = isEditing)

    BackHandler(enabled = isEditing) {
        isEditing = false
    }

    fun requestPlay(group: PlayerGroup, game: GameDescriptor?) {
        val match = if (game != null) {
            activeMatchesByGameId[game.id]
        } else {
            playGame?.let { activeMatchesByGameId[it.id] } ?: activePlayMatch
        }
        if (match != null) {
            pendingPlay = PendingGroupPlay(group = group, game = game, activeMatch = match)
        } else if (game != null) {
            onPlayGroupWithGame(group, game)
        } else {
            onPlayWithGroup(group)
        }
    }

    GroupsColumn(
        groups = groups,
        deletedGroups = deletedGroups,
        isEditing = isEditing,
        onEditingChange = { isEditing = it },
        onReorderGroups = onReorderGroups,
        onCreateGroup = {
            editingGroup = null
            showEditorSheet = true
        },
        playGame = playGame,
        showSelectGame = playableGames.size > 1,
        onPlay = { requestPlay(it, null) },
        onSelectGame = { groupPendingGamePick = it },
        onEdit = { group ->
            editingGroup = group
            showEditorSheet = true
        },
        onDelete = { groupPendingDelete = it },
        onRestore = { onRestoreGroup(it.id) },
        onForget = { onForgetDeletedGroup(it.id) },
        modifier = modifier
    )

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

    pendingPlay?.let { pending ->
        RunningGameConflictDialog(
            activeMatch = pending.activeMatch,
            requestedGroup = pending.group,
            onResumeCurrent = {
                val game = pending.game
                pendingPlay = null
                if (game != null) onResumeGroupGame(game) else onResumeActiveMatch()
            },
            onSaveAndStartNew = {
                val game = pending.game
                val group = pending.group
                pendingPlay = null
                if (game != null) onReplaceGroupWithGame(group, game, true)
                else onReplaceActiveMatch(group, true)
            },
            onDiscardAndStartNew = {
                val game = pending.game
                val group = pending.group
                pendingPlay = null
                if (game != null) onReplaceGroupWithGame(group, game, false)
                else onReplaceActiveMatch(group, false)
            },
            onDismiss = { pendingPlay = null }
        )
    }

    groupPendingGamePick?.let { group ->
        SelectGameSheet(
            groupName = group.name,
            games = playableGames,
            liveGameIds = activeMatchesByGameId.keys,
            onSelect = { game ->
                groupPendingGamePick = null
                requestPlay(group, game)
            },
            onDismiss = { groupPendingGamePick = null }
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
private fun GroupsColumn(
    groups: List<PlayerGroup>,
    deletedGroups: List<PlayerGroup>,
    isEditing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onReorderGroups: (List<String>) -> Unit,
    onCreateGroup: () -> Unit,
    playGame: GameDescriptor?,
    showSelectGame: Boolean,
    onPlay: (PlayerGroup) -> Unit,
    onSelectGame: (PlayerGroup) -> Unit,
    onEdit: (PlayerGroup) -> Unit,
    onDelete: (PlayerGroup) -> Unit,
    onRestore: (PlayerGroup) -> Unit,
    onForget: (PlayerGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val lazyListState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()

    var workingOrder by remember { mutableStateOf(groups.map { it.id }) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var draggedItemTopPx by remember { mutableFloatStateOf(0f) }
    var draggedItemSizePx by remember { mutableIntStateOf(0) }
    var settlingId by remember { mutableStateOf<String?>(null) }
    val settlingOffset = remember { Animatable(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val currentGroups by rememberUpdatedState(groups)
    val currentGroupIds by rememberUpdatedState(groups.mapTo(HashSet()) { it.id })
    val currentIsEditing by rememberUpdatedState(isEditing)
    val currentOnEditingChange by rememberUpdatedState(onEditingChange)
    val currentOnReorder by rememberUpdatedState(onReorderGroups)
    val currentLayoutDirection by rememberUpdatedState(layoutDirection)

    val groupsById = remember(groups) { groups.associateBy { it.id } }
    val displayedGroups = if (draggingId != null) {
        workingOrder.mapNotNull { groupsById[it] }
    } else {
        groups
    }

    fun itemTopPx(info: LazyListItemInfo): Float =
        (info.offset + lazyListState.layoutInfo.beforeContentPadding).toFloat()

    fun findGroupItemAt(yPx: Float): LazyListItemInfo? {
        val contentY = yPx - lazyListState.layoutInfo.beforeContentPadding
        return lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
            val key = info.key as? String ?: return@firstOrNull false
            key in currentGroupIds &&
                contentY >= info.offset &&
                contentY <= info.offset + info.size
        }
    }

    fun findGroupItemByKey(key: String): LazyListItemInfo? =
        lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun swapWorkingOrder(fromIdx: Int, toIdx: Int) {
        val firstIndex = lazyListState.firstVisibleItemIndex
        val firstOffset = lazyListState.firstVisibleItemScrollOffset
        workingOrder = GroupOrder.move(workingOrder, fromIdx, toIdx)
        val listFrom = fromIdx + 1
        val listTo = toIdx + 1
        if (listFrom == firstIndex || listTo == firstIndex) {
            lazyListState.requestScrollToItem(firstIndex, firstOffset)
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun checkForSwap() {
        val activeKey = draggingId ?: return
        val currentIdx = workingOrder.indexOf(activeKey)
        if (currentIdx < 0) return
        val draggedCenterY = draggedItemTopPx + draggedItemSizePx / 2f
        val visibleByKey = lazyListState.layoutInfo.visibleItemsInfo.associateBy { it.key }

        if (currentIdx > 0) {
            val prevInfo = visibleByKey[workingOrder[currentIdx - 1]]
            if (prevInfo != null) {
                val prevCenterY = itemTopPx(prevInfo) + prevInfo.size / 2f
                if (draggedCenterY < prevCenterY) {
                    swapWorkingOrder(currentIdx, currentIdx - 1)
                    return
                }
            }
        }

        if (currentIdx < workingOrder.lastIndex) {
            val nextInfo = visibleByKey[workingOrder[currentIdx + 1]]
            if (nextInfo != null) {
                val nextCenterY = itemTopPx(nextInfo) + nextInfo.size / 2f
                if (draggedCenterY > nextCenterY) {
                    swapWorkingOrder(currentIdx, currentIdx + 1)
                    return
                }
            }
        }
    }

    fun startDrag(key: String, item: LazyListItemInfo) {
        settleJob?.cancel()
        settlingId = null
        workingOrder = currentGroups.map { it.id }
        draggingId = key
        draggedItemTopPx = itemTopPx(item)
        draggedItemSizePx = item.size
    }

    fun dragBy(deltaY: Float) {
        val viewportHeight = lazyListState.layoutInfo.viewportSize.height.toFloat()
        val minTop = -draggedItemSizePx * 0.25f
        val maxTop = (viewportHeight - draggedItemSizePx * 0.5f).coerceAtLeast(minTop)
        draggedItemTopPx = (draggedItemTopPx + deltaY).coerceIn(minTop, maxTop)
        checkForSwap()
    }

    fun finishDrag() {
        val finishedKey = draggingId ?: return
        val currentInfo = findGroupItemByKey(finishedKey)
        val remainingOffset = if (currentInfo != null) {
            draggedItemTopPx - itemTopPx(currentInfo)
        } else {
            0f
        }
        val finalOrder = workingOrder
        currentOnReorder(finalOrder)
        draggingId = null
        if (abs(remainingOffset) > 1f) {
            settlingId = finishedKey
            settleJob?.cancel()
            settleJob = scope.launch {
                settlingOffset.snapTo(remainingOffset)
                settlingOffset.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                settlingId = null
            }
        }
    }

    LaunchedEffect(draggingId) {
        if (draggingId == null) return@LaunchedEffect
        val edgeThresholdPx = with(density) { 72.dp.toPx() }
        val bottomBarClearancePx = with(density) { 104.dp.toPx() }
        val maxScrollPerFramePx = with(density) { 14.dp.toPx() }
        while (draggingId != null) {
            withFrameMillis { }
            val viewportHeight = lazyListState.layoutInfo.viewportSize.height.toFloat()
            if (viewportHeight <= 0f) continue
            val topEdge = draggedItemTopPx
            val bottomEdge = draggedItemTopPx + draggedItemSizePx
            val bottomTriggerY = viewportHeight - bottomBarClearancePx - edgeThresholdPx
            val scrollDelta = when {
                topEdge < edgeThresholdPx && lazyListState.canScrollBackward -> {
                    val factor = ((edgeThresholdPx - topEdge) / edgeThresholdPx).coerceIn(0f, 1f)
                    -maxScrollPerFramePx * factor
                }
                bottomEdge > bottomTriggerY && lazyListState.canScrollForward -> {
                    val factor = ((bottomEdge - bottomTriggerY) / edgeThresholdPx).coerceIn(0f, 1f)
                    maxScrollPerFramePx * factor
                }
                else -> 0f
            }
            if (scrollDelta != 0f) {
                lazyListState.scrollBy(scrollDelta)
                checkForSwap()
            }
        }
    }

    val handleZoneWidthPx = with(density) { 72.dp.toPx() }
    val actionZoneWidthPx = with(density) { 156.dp.toPx() }

    LazyColumn(
        state = lazyListState,
        modifier = modifier
            .fillMaxSize()
            .pointerInput(handleZoneWidthPx, actionZoneWidthPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val hitItem = findGroupItemAt(down.position.y) ?: return@awaitEachGesture
                    val key = hitItem.key as? String ?: return@awaitEachGesture
                    val editingNow = currentIsEditing
                    val isRtl = currentLayoutDirection == LayoutDirection.Rtl
                    val leadingDist = if (isRtl) size.width - down.position.x else down.position.x
                    val trailingDist = if (isRtl) down.position.x else size.width - down.position.x

                    if (editingNow && trailingDist <= actionZoneWidthPx) {
                        return@awaitEachGesture
                    }

                    val canReorder = currentGroups.size > 1
                    val listFitsWithoutScroll =
                        !lazyListState.canScrollForward && !lazyListState.canScrollBackward
                    val immediateDrag = editingNow &&
                        canReorder &&
                        (leadingDist <= handleZoneWidthPx || listFitsWithoutScroll)

                    var activePointerId = down.id
                    var dragStarted = false

                    if (immediateDrag) {
                        var totalDx = 0f
                        var totalDy = 0f
                        val touchSlop = viewConfiguration.touchSlop
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: return@awaitEachGesture
                            if (!change.pressed) {
                                return@awaitEachGesture
                            }
                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y
                            if (abs(totalDy) >= touchSlop && abs(totalDy) >= abs(totalDx)) {
                                change.consume()
                                dragStarted = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val currentItem = findGroupItemByKey(key) ?: hitItem
                                startDrag(key, currentItem)
                                dragBy(totalDy)
                                break
                            }
                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                return@awaitEachGesture
                            }
                        }
                    } else {
                        val longPress = awaitLongPressOnInitial(down) ?: return@awaitEachGesture
                        activePointerId = longPress.id
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!currentIsEditing) {
                            currentOnEditingChange(true)
                        }
                        if (canReorder) {
                            dragStarted = true
                            val currentItem = findGroupItemByKey(key) ?: hitItem
                            startDrag(key, currentItem)
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == activePointerId }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            if (dragStarted) {
                                val dy = change.positionChange().y
                                if (dy != 0f) {
                                    dragBy(dy)
                                }
                            }
                            change.consume()
                        }
                    } finally {
                        if (dragStarted) {
                            finishDrag()
                        }
                    }
                }
            },
        userScrollEnabled = draggingId == null,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = GROUPS_HEADER_KEY) {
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
                if (isEditing) {
                    PrimaryPillButton(
                        text = stringResource(R.string.groups_done_editing),
                        icon = Icons.Rounded.Check,
                        onClick = { onEditingChange(false) }
                    )
                } else {
                    PrimaryPillButton(
                        text = stringResource(R.string.groups_new_button),
                        icon = Icons.Rounded.Add,
                        onClick = onCreateGroup
                    )
                }
            }
        }

        if (displayedGroups.isEmpty()) {
            item(key = "groups-empty") {
                GroupsEmptyCard(onCreateGroup = onCreateGroup)
            }
        } else {
            items(displayedGroups, key = { it.id }) { group ->
                val id = group.id
                val isDragging = draggingId == id
                val isSettling = settlingId == id
                val itemModifier = Modifier
                    .then(if (!isDragging && !isSettling) Modifier.animateItem() else Modifier)
                    .zIndex(
                        when {
                            isDragging -> 2f
                            isSettling -> 1f
                            else -> 0f
                        }
                    )
                    .graphicsLayer {
                        translationY = when {
                            isDragging -> {
                                val info = lazyListState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == id }
                                if (info != null) {
                                    draggedItemTopPx -
                                        (info.offset + lazyListState.layoutInfo.beforeContentPadding).toFloat()
                                } else {
                                    0f
                                }
                            }
                            isSettling -> settlingOffset.value
                            else -> 0f
                        }
                    }
                GroupCard(
                    group = group,
                    playGame = playGame,
                    onPlay = { onPlay(group) },
                    onSelectGame = if (showSelectGame) {
                        { onSelectGame(group) }
                    } else {
                        null
                    },
                    onEdit = { onEdit(group) },
                    onDelete = { onDelete(group) },
                    onEnterEditMode = { onEditingChange(true) },
                    isEditing = isEditing,
                    showDragHandle = isEditing && groups.size > 1,
                    isDragging = isDragging,
                    modifier = itemModifier
                )
            }
        }

        if (deletedGroups.isNotEmpty()) {
            item(key = GROUPS_DELETED_HEADER_KEY) {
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
                    onRestore = { onRestore(group) },
                    onForget = { onForget(group) }
                )
            }
        }
    }
}

@Composable
private fun GroupsEmptyCard(onCreateGroup: () -> Unit) {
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
                onClick = onCreateGroup
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectGameSheet(
    groupName: String,
    games: List<GameDescriptor>,
    liveGameIds: Set<String>,
    onSelect: (GameDescriptor) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.groups_select_game_title),
                style = MaterialTheme.typography.headlineSmallEmphasized
            )
            Text(
                text = groupName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(games, key = { it.id }) { game ->
                    SelectGameRow(
                        game = game,
                        isLive = game.id in liveGameIds,
                        onClick = { onSelect(game) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectGameRow(
    game: GameDescriptor,
    isLive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GameMark(
                descriptor = game,
                contentDescription = null,
                modifier = Modifier.size(40.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(game.titleRes),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(game.taglineRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isLive) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.nav_live_game),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private data class PendingGroupPlay(
    val group: PlayerGroup,
    val game: GameDescriptor?,
    val activeMatch: ActiveGroupPlayMatch
)

/**
 * Waits for a long press on [PointerEventPass.Initial] so child buttons consuming the
 * down event on [PointerEventPass.Main] cannot cancel long-press detection, while taps
 * and scrolls still pass through.
 */
private suspend fun AwaitPointerEventScope.awaitLongPressOnInitial(
    down: PointerInputChange
): PointerInputChange? {
    val touchSlop = viewConfiguration.touchSlop
    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
    var current = down
    val cancelled = withTimeoutOrNull(longPressTimeout) {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
                ?: return@withTimeoutOrNull true
            if (!change.pressed) {
                return@withTimeoutOrNull true
            }
            if ((change.position - down.position).getDistance() > touchSlop) {
                return@withTimeoutOrNull true
            }
            current = change
        }
        @Suppress("UNREACHABLE_CODE")
        true
    }
    return if (cancelled == null) current else null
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
    onSelectGame: (() -> Unit)?,
    onEnterEditMode: () -> Unit,
    isEditing: Boolean,
    showDragHandle: Boolean,
    isDragging: Boolean,
    playGame: GameDescriptor? = null,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isDragging) 1.02f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "groupCardScale"
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (isDragging) 12.dp else 0.dp,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "groupCardElevation"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isDragging) 1.5.dp else 1.dp,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "groupCardBorderWidth"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "groupCardBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "groupCardContainer"
    )
    val reorderLabel = stringResource(R.string.groups_reorder, group.name)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                if (!isEditing) {
                    onLongClick(label = reorderLabel) {
                        onEnterEditMode()
                        true
                    }
                }
            },
        shape = MaterialTheme.shapes.largeIncreased,
        color = containerColor,
        shadowElevation = shadowElevation,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = showDragHandle,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = reorderLabel,
                            tint = if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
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

            AnimatedContent(
                targetState = isEditing,
                modifier = Modifier.fillMaxWidth(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "groupCardActions"
            ) { editing ->
                if (editing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TonalPillButton(
                            text = stringResource(R.string.groups_edit_button),
                            icon = Icons.Rounded.Edit,
                            onClick = onEdit,
                            height = 50.dp,
                            modifier = Modifier.weight(1f)
                        )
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
                } else {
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
                            horizontalPadding = if (onSelectGame == null) 16.dp else 14.dp,
                            modifier = Modifier.weight(1f)
                        )
                        if (onSelectGame != null) {
                            TonalPillButton(
                                text = stringResource(R.string.groups_select_game),
                                icon = Icons.Rounded.SportsEsports,
                                onClick = onSelectGame,
                                height = 50.dp,
                                horizontalPadding = 14.dp,
                                modifier = Modifier.weight(1f)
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
