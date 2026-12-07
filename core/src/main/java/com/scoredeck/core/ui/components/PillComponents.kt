package com.scoredeck.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.scoredeck.core.R
import com.scoredeck.core.model.AppTab
import com.scoredeck.core.model.DEFAULT_NAV_BAR_AUTO_HIDE_SECONDS
import com.scoredeck.core.model.NavBarPosition
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    horizontalPadding: Dp = 22.dp
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(14.dp)
        ),
        modifier = modifier.height(50.dp),
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 8.dp)
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TonalPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    height: Dp = 42.dp,
    horizontalPadding: Dp = 16.dp
) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(12.dp)
        ),
        modifier = modifier.height(height),
        enabled = enabled,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OutlinedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    height: Dp = 42.dp,
    horizontalPadding: Dp = 14.dp
) {
    OutlinedButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(12.dp)
        ),
        modifier = modifier.height(height),
        enabled = enabled,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SelectablePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingDotColor: Color? = null,
    leadingIcon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = effectsSpec,
        label = "chipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = effectsSpec,
        label = "chipContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = effectsSpec,
        label = "chipBorder"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 10.dp
            selected -> 24.dp
            else -> 14.dp
        },
        animationSpec = spatialSpec,
        label = "chipCorner"
    )

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        interactionSource = interactionSource
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (selected) contentColor else leadingDotColor)
                )
            }
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = if (selected) {
                    MaterialTheme.typography.labelLargeEmphasized
                } else {
                    MaterialTheme.typography.labelLarge
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> PillSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            val shapes = when {
                options.size == 1 -> ToggleButtonShapes(
                    shape = CircleShape,
                    pressedShape = RoundedCornerShape(12.dp),
                    checkedShape = CircleShape
                )
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }

            ToggleButton(
                checked = isSelected,
                onCheckedChange = { if (!isSelected) onSelect(value) },
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .semantics { role = Role.RadioButton },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = label,
                    style = if (isSelected) {
                        MaterialTheme.typography.labelLargeEmphasized
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MetaPillBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun LiveStatsChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = stringResource(R.string.game_live_stats)
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.BarChart,
                contentDescription = null,
                modifier = Modifier
                    .size(14.dp)
                    .clearAndSetSemantics {}
            )
            Text(
                text = stringResource(R.string.nav_live_badge),
                style = MaterialTheme.typography.labelMediumEmphasized,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

@Composable
fun PlayerAvatarBadge(
    name: String,
    colorHex: Long,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    val initials = name
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(colorHex)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

private const val DEFAULT_NAV_BAR_IDLE_MILLIS = DEFAULT_NAV_BAR_AUTO_HIDE_SECONDS * 1_000L
private val NavBarBubbleSize = 68.dp
private val NavItemMaxSlide = 20.dp
private val NavGripMaxNudge = 10.dp
private val NavBubbleSwipeTriggerDistance = 26.dp
private val NavBubbleSwipeUnlatchDistance = 20.dp
private val NavBubbleSwipeMinFlickDistance = 12.dp
private val NavBubbleSwipeFlickVelocity = 350.dp
private val NavBubbleSwipeMaxOffset = 20.dp
private val NavBubbleSwipeEdgeOffset = 6.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingPillNavBar(
    selectedTab: AppTab,
    hasActiveGame: Boolean,
    activeGroupName: String?,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    gameIcon: ImageVector = Icons.Rounded.Style,
    @DrawableRes gameIconDrawableRes: Int? = null,
    showStatsTab: Boolean = false,
    collapseWhenIdle: Boolean = true,
    position: NavBarPosition = NavBarPosition.CENTER,
    autoHideDelayMillis: Long = DEFAULT_NAV_BAR_IDLE_MILLIS,
    swipeBubbleEnabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var lastPosition by remember { mutableStateOf(position) }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()

    val orderedTabs = remember(showStatsTab) { NavTabSwipe.orderedTabs(showStatsTab) }
    val currentTabs by rememberUpdatedState(orderedTabs)
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val currentLayoutDirection by rememberUpdatedState(layoutDirection)

    var isBubbleDragging by remember { mutableStateOf(false) }
    var isBubbleSettling by remember { mutableStateOf(false) }
    var rawBubbleVisualOffsetPx by remember { mutableFloatStateOf(0f) }
    val bubbleSettleOffset = remember { Animatable(0f) }
    var bubbleSettleJob by remember { mutableStateOf<Job?>(null) }
    var bubblePreviewTab by remember { mutableStateOf<AppTab?>(null) }

    val selectTab: (AppTab) -> Unit = { tab ->
        if (!expanded) {
            expanded = true
            interactionNonce++
        } else {
            interactionNonce++
            onSelectTab(tab)
        }
    }

    LaunchedEffect(collapseWhenIdle) {
        if (!collapseWhenIdle) {
            expanded = true
        }
    }

    LaunchedEffect(selectedTab) {
        if (expanded) {
            interactionNonce++
        }
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            bubbleSettleJob?.cancel()
            isBubbleDragging = false
            isBubbleSettling = false
            rawBubbleVisualOffsetPx = 0f
            bubblePreviewTab = null
            bubbleSettleOffset.snapTo(0f)
        }
    }

    LaunchedEffect(position) {
        if (position != lastPosition) {
            lastPosition = position
            if (collapseWhenIdle && selectedTab == AppTab.SETTINGS) {
                expanded = false
            }
        }
    }

    LaunchedEffect(collapseWhenIdle, expanded, interactionNonce, autoHideDelayMillis) {
        if (!collapseWhenIdle || !expanded) return@LaunchedEffect
        delay(autoHideDelayMillis.coerceAtLeast(1_000L))
        expanded = false
    }

    val expandProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "navBarExpandProgress"
    )
    val anchorBias by animateFloatAsState(
        targetValue = NavBarMotion.anchorHorizontalBias(position),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "navBarAnchorBias"
    )
    val bubbleBorderColor by animateColorAsState(
        targetValue = if (bubblePreviewTab != null && !expanded) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "navBarBorderColor"
    )
    val anchorAlignment = BiasAbsoluteAlignment(horizontalBias = anchorBias, verticalBias = 0f)
    val clampedProgress = expandProgress.coerceIn(0f, 1f)
    val gripAlpha = NavBarMotion.gripAlpha(clampedProgress)
    val showNavRow = expanded || clampedProgress > 0.22f
    val expandLabel = stringResource(R.string.nav_expand_bar)
    val itemCount = orderedTabs.size
    val bubbleTranslationX = when {
        isBubbleDragging -> rawBubbleVisualOffsetPx
        isBubbleSettling -> bubbleSettleOffset.value
        else -> 0f
    }

    fun Modifier.navItemMotion(index: Int): Modifier = graphicsLayer {
        val normPos = NavBarMotion.itemNormalizedPosition(index, itemCount)
        val dist = NavBarMotion.itemDistanceFromOrigin(position, normPos)
        val itemProgress = NavBarMotion.itemRevealProgress(clampedProgress, dist)
        val scale = NavBarMotion.itemScale(itemProgress)
        alpha = itemProgress
        translationX = NavBarMotion.itemTranslationFactor(position, normPos, itemProgress) *
            NavItemMaxSlide.toPx()
        scaleX = scale
        scaleY = scale
    }

    val triggerDistancePx = with(density) { NavBubbleSwipeTriggerDistance.toPx() }
    val unlatchDistancePx = with(density) { NavBubbleSwipeUnlatchDistance.toPx() }
    val minFlickDistancePx = with(density) { NavBubbleSwipeMinFlickDistance.toPx() }
    val flickVelocityPx = with(density) { NavBubbleSwipeFlickVelocity.toPx() }
    val maxActiveOffsetPx = with(density) { NavBubbleSwipeMaxOffset.toPx() }
    val maxEdgeOffsetPx = with(density) { NavBubbleSwipeEdgeOffset.toPx() }

    val bubbleSwipeModifier = if (!expanded && swipeBubbleEnabled) {
        Modifier.pointerInput(
            triggerDistancePx,
            unlatchDistancePx,
            minFlickDistancePx,
            flickVelocityPx,
            maxActiveOffsetPx,
            maxEdgeOffsetPx
        ) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                val touchSlop = viewConfiguration.touchSlop
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                var totalDx = 0f
                var totalDy = 0f
                var dragLocked = false
                var latchedPreview: AppTab? = null

                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (dragLocked) {
                                change.consume()
                                val velocityX = velocityTracker.calculateVelocity().x
                                val isRtl = currentLayoutDirection == LayoutDirection.Rtl
                                val target = NavTabSwipe.resolveBubbleSwipeTarget(
                                    tabs = currentTabs,
                                    currentTab = currentSelectedTab,
                                    totalDragPx = totalDx,
                                    velocityPxPerSec = velocityX,
                                    triggerDistancePx = triggerDistancePx,
                                    minFlickDistancePx = minFlickDistancePx,
                                    flickVelocityPxPerSec = flickVelocityPx,
                                    isRtl = isRtl
                                )
                                if (target != null) {
                                    if (latchedPreview == null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    currentOnSelectTab(target)
                                }
                            }
                            break
                        }

                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        if (!dragLocked) {
                            if (abs(totalDy) >= touchSlop && abs(totalDy) > abs(totalDx)) {
                                break
                            }
                            if (abs(totalDx) >= touchSlop && abs(totalDx) >= abs(totalDy)) {
                                dragLocked = true
                                bubbleSettleJob?.cancel()
                                isBubbleSettling = false
                                isBubbleDragging = true
                            }
                        }

                        if (dragLocked) {
                            change.consume()
                            val isRtl = currentLayoutDirection == LayoutDirection.Rtl
                            val candidate = NavTabSwipe.adjacentTabForBubbleDrag(
                                tabs = currentTabs,
                                currentTab = currentSelectedTab,
                                dragPx = totalDx,
                                isRtl = isRtl
                            )
                            rawBubbleVisualOffsetPx = NavTabSwipe.bubbleRubberBandOffsetPx(
                                rawDragPx = totalDx,
                                hasTargetInDirection = candidate != null,
                                maxActiveOffsetPx = maxActiveOffsetPx,
                                maxEdgeOffsetPx = maxEdgeOffsetPx
                            )
                            val absDrag = abs(totalDx)
                            val nextPreview = when {
                                candidate == null -> null
                                absDrag >= triggerDistancePx -> candidate
                                latchedPreview != null && absDrag >= unlatchDistancePx -> latchedPreview
                                else -> null
                            }
                            if (nextPreview != latchedPreview) {
                                if (nextPreview != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                latchedPreview = nextPreview
                                bubblePreviewTab = nextPreview
                            }
                        }
                    }
                } finally {
                    bubblePreviewTab = null
                    if (dragLocked) {
                        val endOffset = rawBubbleVisualOffsetPx
                        if (abs(endOffset) > 0.5f) {
                            bubbleSettleJob?.cancel()
                            bubbleSettleJob = scope.launch {
                                bubbleSettleOffset.snapTo(endOffset)
                                isBubbleSettling = true
                                isBubbleDragging = false
                                rawBubbleVisualOffsetPx = 0f
                                try {
                                    bubbleSettleOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                } finally {
                                    isBubbleSettling = false
                                }
                            }
                        } else {
                            isBubbleDragging = false
                            rawBubbleVisualOffsetPx = 0f
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = anchorAlignment
    ) {
        val expandedWidth = maxWidth.coerceAtLeast(NavBarBubbleSize)
        val currentWidth = (NavBarBubbleSize + (expandedWidth - NavBarBubbleSize) * expandProgress)
            .coerceIn(NavBarBubbleSize * 0.94f, expandedWidth)

        Box(
            modifier = Modifier
                .width(currentWidth)
                .height(NavBarBubbleSize)
                .then(bubbleSwipeModifier)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = bubbleTranslationX
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, bubbleBorderColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentAlignment = anchorAlignment
                ) {
                    if (showNavRow) {
                        Row(
                            modifier = Modifier
                                .requiredWidth(expandedWidth)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SideNavPill(
                                label = stringResource(R.string.nav_groups),
                                icon = Icons.Rounded.Groups,
                                selected = selectedTab == AppTab.GROUPS,
                                onClick = { selectTab(AppTab.GROUPS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .navItemMotion(index = 0)
                            )

                            CenterGamePill(
                                selected = selectedTab == AppTab.GAME,
                                hasActiveGame = hasActiveGame,
                                activeGroupName = activeGroupName,
                                gameIcon = gameIcon,
                                gameIconDrawableRes = gameIconDrawableRes,
                                onClick = { selectTab(AppTab.GAME) },
                                modifier = Modifier
                                    .weight(if (showStatsTab) 1.2f else 1.25f)
                                    .navItemMotion(index = 1)
                            )

                            if (showStatsTab) {
                                SideNavPill(
                                    label = stringResource(R.string.nav_stats),
                                    icon = Icons.Rounded.BarChart,
                                    selected = selectedTab == AppTab.STATS,
                                    onClick = { selectTab(AppTab.STATS) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .navItemMotion(index = 2)
                                )
                            }

                            SideNavPill(
                                label = stringResource(R.string.nav_settings),
                                icon = Icons.Rounded.Settings,
                                selected = selectedTab == AppTab.SETTINGS,
                                onClick = { selectTab(AppTab.SETTINGS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .navItemMotion(index = if (showStatsTab) 3 else 2)
                            )
                        }
                    }

                    if (!expanded || gripAlpha > 0.01f) {
                        val gripBarSpacing = if (position == NavBarPosition.CENTER) {
                            lerp(11.dp, 4.dp, gripAlpha)
                        } else {
                            lerp(2.dp, 4.dp, gripAlpha)
                        }
                        Box(
                            modifier = Modifier
                                .size(NavBarBubbleSize)
                                .then(
                                    if (!expanded) {
                                        Modifier
                                            .clickable(
                                                onClick = {
                                                    expanded = true
                                                    interactionNonce++
                                                }
                                            )
                                            .semantics {
                                                contentDescription = expandLabel
                                                role = Role.Button
                                            }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            val previewFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                            val previewScaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                            AnimatedContent(
                                targetState = if (!expanded) bubblePreviewTab else null,
                                transitionSpec = {
                                    (fadeIn(previewFadeSpec) +
                                        scaleIn(
                                            initialScale = 0.72f,
                                            animationSpec = previewScaleSpec
                                        ))
                                        .togetherWith(
                                            fadeOut(previewFadeSpec) +
                                                scaleOut(
                                                    targetScale = 0.72f,
                                                    animationSpec = previewScaleSpec
                                                )
                                        )
                                },
                                contentAlignment = Alignment.Center,
                                label = "navBubbleSwipePreview"
                            ) { previewTab ->
                                if (previewTab != null) {
                                    CollapsedBubblePreviewIcon(
                                        tab = previewTab,
                                        hasActiveGame = hasActiveGame,
                                        gameIcon = gameIcon,
                                        gameIconDrawableRes = gameIconDrawableRes
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.graphicsLayer {
                                            alpha = gripAlpha
                                            val scale = 0.72f + 0.28f * gripAlpha
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = NavBarMotion.gripTranslationFactor(position, gripAlpha) *
                                                NavGripMaxNudge.toPx()
                                        },
                                        horizontalArrangement = Arrangement.spacedBy(gripBarSpacing)
                                    ) {
                                        repeat(3) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.onSurfaceVariant)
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
    }
}

@Composable
private fun CollapsedBubblePreviewIcon(
    tab: AppTab,
    hasActiveGame: Boolean,
    gameIcon: ImageVector,
    @DrawableRes gameIconDrawableRes: Int?
) {
    when (tab) {
        AppTab.GROUPS -> Icon(
            imageVector = Icons.Rounded.Groups,
            contentDescription = stringResource(R.string.nav_groups),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp)
        )

        AppTab.GAME -> when {
            hasActiveGame && gameIconDrawableRes != null -> GameAppIcon(
                foregroundRes = gameIconDrawableRes,
                contentDescription = stringResource(R.string.nav_game),
                modifier = Modifier.size(28.dp)
            )

            hasActiveGame -> Icon(
                imageVector = gameIcon,
                contentDescription = stringResource(R.string.nav_game),
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(26.dp)
            )

            else -> Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.nav_game),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }

        AppTab.STATS -> Icon(
            imageVector = Icons.Rounded.BarChart,
            contentDescription = stringResource(R.string.nav_stats),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp)
        )

        AppTab.SETTINGS -> Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.nav_settings),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SideNavPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = effectsSpec,
        label = "sideNavBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = effectsSpec,
        label = "sideNavFg"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 14.dp
            selected -> 26.dp
            else -> 18.dp
        },
        animationSpec = spatialSpec,
        label = "sideNavCorner"
    )

    Column(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fgColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = if (selected) {
                MaterialTheme.typography.labelSmallEmphasized
            } else {
                MaterialTheme.typography.labelSmall
            },
            color = fgColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CenterGamePill(
    selected: Boolean,
    hasActiveGame: Boolean,
    activeGroupName: String?,
    gameIcon: ImageVector,
    @DrawableRes gameIconDrawableRes: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()

    val containerColor by animateColorAsState(
        targetValue = when {
            hasActiveGame && selected -> MaterialTheme.colorScheme.secondary
            hasActiveGame -> MaterialTheme.colorScheme.secondaryContainer
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = effectsSpec,
        label = "centerPillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            hasActiveGame && selected -> MaterialTheme.colorScheme.onSecondary
            hasActiveGame -> MaterialTheme.colorScheme.onSecondaryContainer
            selected -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = effectsSpec,
        label = "centerPillFg"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 14.dp
            selected -> 26.dp
            else -> 18.dp
        },
        animationSpec = spatialSpec,
        label = "centerPillCorner"
    )
    val pillShape = RoundedCornerShape(cornerRadius)

    val pulseTransition = rememberInfiniteTransition(label = "liveDot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    val liveBadge = stringResource(R.string.nav_live_badge)
    val groupLabel = activeGroupName?.takeIf { it.isNotBlank() }

    Surface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = pillShape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = if (selected) 4.dp else 0.dp,
        interactionSource = interactionSource
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (selected) 0.dp else 1.dp,
                    color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                    shape = pillShape
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (hasActiveGame) {
                if (gameIconDrawableRes != null) {
                    GameAppIcon(
                        foregroundRes = gameIconDrawableRes,
                        contentDescription = groupLabel,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        imageVector = gameIcon,
                        contentDescription = groupLabel,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(1.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(
                                if (selected) contentColor else MaterialTheme.colorScheme.secondary
                            )
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = liveBadge,
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = stringResource(R.string.nav_game),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
