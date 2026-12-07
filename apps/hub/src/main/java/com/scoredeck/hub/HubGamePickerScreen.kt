package com.scoredeck.hub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.scoredeck.core.game.GameTrackerPlugin
import com.scoredeck.core.ui.components.GameMark
import com.scoredeck.core.ui.components.LockTabSwipe
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.TonalPillButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val HUB_HEADER_KEY = "__hub_header__"
private const val HUB_SEARCH_EMPTY_KEY = "__hub_search_empty__"

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HubGamePickerScreen(
    pinnedPlugins: List<GameTrackerPlugin>,
    catalog: List<GameTrackerPlugin>,
    pinnedIds: Set<String>,
    onSelectPlugin: (GameTrackerPlugin) -> Unit,
    onAddPlugin: (GameTrackerPlugin) -> Unit,
    onRemovePlugin: (GameTrackerPlugin) -> Unit,
    onReorderPlugins: (List<String>) -> Unit = {},
    activeGameRounds: Map<String, Int?> = emptyMap()
) {
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var isSearching by rememberSaveable { mutableStateOf(false) }
    var shelfQuery by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(pinnedPlugins.isEmpty()) {
        if (pinnedPlugins.isEmpty()) {
            isEditing = false
            isSearching = false
            shelfQuery = ""
        }
    }

    LaunchedEffect(isSearching) {
        if (!isSearching) {
            keyboard?.hide()
        }
    }

    LockTabSwipe(locked = isEditing || isSearching)

    BackHandler(enabled = isSearching || isEditing) {
        when {
            isSearching -> {
                isSearching = false
                shelfQuery = ""
            }
            else -> isEditing = false
        }
    }

    if (pinnedPlugins.isEmpty()) {
        HubEmptyShelf(onAddClick = { showAddSheet = true })
    } else {
        val lazyListState = rememberLazyListState()
        val haptic = LocalHapticFeedback.current
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val scope = rememberCoroutineScope()

        var workingOrder by remember { mutableStateOf(pinnedPlugins.map { it.descriptor.id }) }
        var draggingId by remember { mutableStateOf<String?>(null) }
        var draggedItemTopPx by remember { mutableFloatStateOf(0f) }
        var draggedItemSizePx by remember { mutableIntStateOf(0) }
        var settlingId by remember { mutableStateOf<String?>(null) }
        val settlingOffset = remember { Animatable(0f) }
        var settleJob by remember { mutableStateOf<Job?>(null) }

        val currentPinnedPlugins by rememberUpdatedState(pinnedPlugins)
        val currentIsEditing by rememberUpdatedState(isEditing)
        val currentIsSearching by rememberUpdatedState(isSearching)
        val currentOnReorderPlugins by rememberUpdatedState(onReorderPlugins)
        val currentLayoutDirection by rememberUpdatedState(layoutDirection)

        val pluginsById = remember(pinnedPlugins) {
            pinnedPlugins.associateBy { it.descriptor.id }
        }
        val displayedPlugins = remember(draggingId, workingOrder, pinnedPlugins, pluginsById) {
            if (draggingId != null) {
                workingOrder.mapNotNull { pluginsById[it] }
            } else {
                pinnedPlugins
            }
        }

        fun itemTopPx(info: LazyListItemInfo): Float =
            (info.offset + lazyListState.layoutInfo.beforeContentPadding).toFloat()

        fun findGameItemAt(yPx: Float): LazyListItemInfo? {
            val contentY = yPx - lazyListState.layoutInfo.beforeContentPadding
            return lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                info.key != HUB_HEADER_KEY &&
                    contentY >= info.offset &&
                    contentY <= info.offset + info.size
            }
        }

        fun findGameItemByKey(key: String): LazyListItemInfo? =
            lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

        fun swapWorkingOrder(fromIdx: Int, toIdx: Int) {
            val firstIndex = lazyListState.firstVisibleItemIndex
            val firstOffset = lazyListState.firstVisibleItemScrollOffset
            workingOrder = HubShelf.move(workingOrder, fromIdx, toIdx)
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
            workingOrder = currentPinnedPlugins.map { it.descriptor.id }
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
            val currentInfo = findGameItemByKey(finishedKey)
            val remainingOffset = if (currentInfo != null) {
                draggedItemTopPx - itemTopPx(currentInfo)
            } else {
                0f
            }
            val finalOrder = workingOrder
            currentOnReorderPlugins(finalOrder)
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

        // Auto-scroll the list while dragging near the top or bottom viewport edge.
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
        val removeButtonZoneWidthPx = with(density) { 76.dp.toPx() }
        val visiblePlugins = if (isSearching && shelfQuery.isNotBlank()) {
            displayedPlugins.filter { plugin ->
                HubShelf.matchesQuery(
                    title = stringResource(plugin.descriptor.titleRes),
                    tagline = stringResource(plugin.descriptor.taglineRes),
                    query = shelfQuery
                )
            }
        } else {
            displayedPlugins
        }
        val headerMode = when {
            isEditing -> HubHeaderMode.Editing
            isSearching -> HubHeaderMode.Searching
            else -> HubHeaderMode.Browsing
        }

        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isSearching) {
                    if (currentIsSearching) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        val hitItem = findGameItemAt(down.position.y) ?: return@awaitEachGesture
                        val key = hitItem.key as? String ?: return@awaitEachGesture
                        val editingNow = currentIsEditing
                        val isRtl = currentLayoutDirection == LayoutDirection.Rtl
                        val leadingDist = if (isRtl) size.width - down.position.x else down.position.x
                        val trailingDist = if (isRtl) down.position.x else size.width - down.position.x

                        if (editingNow && trailingDist <= removeButtonZoneWidthPx) {
                            return@awaitEachGesture
                        }

                        val canReorder = currentPinnedPlugins.size > 1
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
                                    val currentItem = findGameItemByKey(key) ?: hitItem
                                    startDrag(key, currentItem)
                                    dragBy(totalDy)
                                    break
                                }
                                if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                    return@awaitEachGesture
                                }
                            }
                        } else {
                            val longPress = awaitLongPressOnInitial(down)
                                ?: return@awaitEachGesture
                            activePointerId = longPress.id
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!currentIsEditing) {
                                isEditing = true
                            }
                            if (canReorder) {
                                dragStarted = true
                                val currentItem = findGameItemByKey(key) ?: hitItem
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = HUB_HEADER_KEY) {
                AnimatedContent(
                    targetState = headerMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    contentAlignment = Alignment.CenterEnd,
                    label = "hubHeader"
                ) { mode ->
                    when (mode) {
                        HubHeaderMode.Searching -> {
                            HubShelfSearchField(
                                query = shelfQuery,
                                onQueryChange = { shelfQuery = it },
                                onClose = {
                                    isSearching = false
                                    shelfQuery = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HubHeaderMode.Editing -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HubShelfTitle(modifier = Modifier.weight(1f))
                                PrimaryPillButton(
                                    text = stringResource(R.string.hub_done_editing),
                                    icon = Icons.Rounded.Check,
                                    horizontalPadding = 18.dp,
                                    onClick = { isEditing = false }
                                )
                            }
                        }
                        HubHeaderMode.Browsing -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HubShelfTitle(modifier = Modifier.weight(1f))
                                HubSearchButton(
                                    onClick = { isSearching = true },
                                    modifier = Modifier.size(52.dp)
                                )
                                HubAddButton(
                                    onClick = { showAddSheet = true },
                                    modifier = Modifier.size(52.dp),
                                    iconSize = 28.dp
                                )
                            }
                        }
                    }
                }
            }

            items(visiblePlugins, key = { it.descriptor.id }) { plugin ->
                val id = plugin.descriptor.id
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

                HubGameCard(
                    plugin = plugin,
                    activeRound = activeGameRounds[id],
                    isLive = id in activeGameRounds,
                    isEditing = isEditing,
                    showDragHandle = isEditing && displayedPlugins.size > 1,
                    isDragging = isDragging,
                    onClick = { onSelectPlugin(plugin) },
                    onEnterEditMode = { isEditing = true },
                    onRemove = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRemovePlugin(plugin)
                    },
                    modifier = itemModifier
                )
            }

            if (isSearching && shelfQuery.isNotBlank() && visiblePlugins.isEmpty()) {
                item(key = HUB_SEARCH_EMPTY_KEY) {
                    Text(
                        text = stringResource(R.string.hub_search_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        HubAddGameSheet(
            catalog = catalog,
            pinnedIds = pinnedIds,
            onAdd = onAddPlugin,
            onDismiss = { showAddSheet = false }
        )
    }
}

@Composable
private fun HubEmptyShelf(onAddClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 96.dp, start = 32.dp, end = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HubAddButton(
                onClick = onAddClick,
                modifier = Modifier.size(104.dp),
                iconSize = 52.dp
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.hub_add_game),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.hub_add_game_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HubShelfTitle(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.hub_library_title),
        style = MaterialTheme.typography.headlineMediumEmphasized,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun HubSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.hub_search_games),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HubShelfSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.focusRequester(focusRequester),
        placeholder = {
            Text(
                text = stringResource(R.string.hub_search_placeholder),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null
            )
        },
        trailingIcon = {
            IconButton(
                onClick = onClose,
                shapes = IconButtonDefaults.shapes()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.hub_search_close)
                )
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        shape = CircleShape
    )
}

@Composable
private fun HubAddButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.hub_add_game),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun HubGameCard(
    plugin: GameTrackerPlugin,
    activeRound: Int?,
    isLive: Boolean,
    isEditing: Boolean,
    showDragHandle: Boolean,
    isDragging: Boolean,
    onClick: () -> Unit,
    onEnterEditMode: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val descriptor = plugin.descriptor
    val title = stringResource(descriptor.titleRes)
    val scale by animateFloatAsState(
        targetValue = if (isDragging) 1.02f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "hubCardScale"
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (isDragging) 12.dp else 0.dp,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "hubCardElevation"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isDragging) 1.5.dp else 1.dp,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "hubCardBorderWidth"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "hubCardBorderColor"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "hubCardContainer"
    )
    val reorderLabel = stringResource(R.string.hub_reorder_game, title)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = MaterialTheme.shapes.largeIncreased,
        color = containerColor,
        shadowElevation = shadowElevation,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    if (!isEditing) {
                        onLongClick(label = reorderLabel) {
                            onEnterEditMode()
                            true
                        }
                    }
                }
                .clickable(enabled = !isEditing, onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(
                visible = showDragHandle,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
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
            }
            HubGameIcon(plugin = plugin, size = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isLive) {
                        val liveText = if (activeRound != null) {
                            "${stringResource(com.scoredeck.core.R.string.nav_live_game)} • R$activeRound"
                        } else {
                            stringResource(com.scoredeck.core.R.string.nav_live_game)
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary)
                                )
                                Text(
                                    text = liveText,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    val minPlayers = descriptor.minPlayers
                    val maxPlayers = descriptor.maxPlayers
                    if (minPlayers != null && maxPlayers != null) {
                        MetaPillBadge(
                            text = stringResource(
                                com.scoredeck.core.R.string.game_player_range_badge,
                                minPlayers,
                                maxPlayers
                            )
                        )
                    }
                }
                Text(
                    text = stringResource(descriptor.taglineRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedContent(
                targetState = isEditing,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "hubCardTrailing"
            ) { editing ->
                if (editing) {
                    FilledTonalIconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(40.dp),
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.hub_remove_game),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun HubGameIcon(plugin: GameTrackerPlugin, size: Dp) {
    GameMark(
        descriptor = plugin.descriptor,
        contentDescription = stringResource(plugin.descriptor.titleRes),
        modifier = Modifier.size(size)
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HubAddGameSheet(
    catalog: List<GameTrackerPlugin>,
    pinnedIds: Set<String>,
    onAdd: (GameTrackerPlugin) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val entries = mutableListOf<HubCatalogEntry>()
    for (plugin in catalog) {
        entries += HubCatalogEntry(
            plugin = plugin,
            title = stringResource(plugin.descriptor.titleRes),
            tagline = stringResource(plugin.descriptor.taglineRes),
            added = plugin.descriptor.id in pinnedIds
        )
    }
    val available = entries.filter { !it.added }
    val matches = available.filter { HubShelf.matchesQuery(it.title, it.tagline, query) }
    val queryHitsAddedGame = query.isNotBlank() &&
        matches.isEmpty() &&
        entries.any { it.added && HubShelf.matchesQuery(it.title, it.tagline, query) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        // Height stays fixed so adding a game does not resize the dialog window.
        // That resize is a window-manager call on the UI thread and freezes input briefly.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.62f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.hub_search_title),
                style = MaterialTheme.typography.headlineSmallEmphasized
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.hub_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { query = "" },
                            shapes = IconButtonDefaults.shapes()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.hub_search_clear)
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = MaterialTheme.shapes.large
            )

            when {
                matches.isNotEmpty() -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(matches, key = { it.plugin.descriptor.id }) { entry ->
                            HubSearchResultRow(
                                plugin = entry.plugin,
                                onAdd = { onAdd(entry.plugin) }
                            )
                        }
                    }
                }
                queryHitsAddedGame -> {
                    Text(
                        text = stringResource(R.string.hub_search_already_added),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                query.isNotBlank() -> {
                    val context = LocalContext.current
                    val requestedGame = query.trim()
                    val email = stringResource(com.scoredeck.core.R.string.feedback_email)
                    val subject = stringResource(R.string.hub_missing_game_subject, requestedGame)
                    val body = stringResource(R.string.hub_missing_game_body, requestedGame)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.hub_search_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TonalPillButton(
                            text = stringResource(R.string.hub_missing_game),
                            icon = Icons.Rounded.Email,
                            onClick = {
                                openMissingGameEmail(
                                    context = context,
                                    email = email,
                                    subject = subject,
                                    body = body
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                else -> {
                    Text(
                        text = stringResource(R.string.hub_search_all_added),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HubSearchResultRow(
    plugin: GameTrackerPlugin,
    onAdd: () -> Unit
) {
    val descriptor = plugin.descriptor
    Surface(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HubGameIcon(plugin = plugin, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(descriptor.titleRes),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(descriptor.taglineRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.hub_add_game),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun openMissingGameEmail(
    context: Context,
    email: String,
    subject: String,
    body: String
) {
    val recipient = email.trim()
    val mailtoUri = Uri.parse(
        "mailto:$recipient?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
    )
    val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(
            context,
            context.getString(com.scoredeck.core.R.string.settings_feedback_unavailable),
            Toast.LENGTH_SHORT
        ).show()
    }
}

private enum class HubHeaderMode {
    Browsing,
    Searching,
    Editing
}

private data class HubCatalogEntry(
    val plugin: GameTrackerPlugin,
    val title: String,
    val tagline: String,
    val added: Boolean
)

/**
 * Waits for a long press on [PointerEventPass.Initial] so child [clickable] nodes consuming the
 * down event on [PointerEventPass.Main] cannot cancel long-press detection, while taps and scrolls
 * still pass through untouched.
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
