package com.scoredeck.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.scoredeck.core.R
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.ExternalDisplayInfo

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScoreDeckTopBar(
    appTitle: String,
    appSubtitle: String,
    isCasting: Boolean,
    onCastClick: () -> Unit,
    modifier: Modifier = Modifier,
    brandIcon: ImageVector = Icons.Rounded.Style,
    showLocalSync: Boolean = false,
    isLocalSyncActive: Boolean = false,
    localSyncPeerCount: Int = 0,
    onLocalSyncClick: (() -> Unit)? = null
) {
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val castBg by animateColorAsState(
        targetValue = if (isCasting) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = effectsSpec,
        label = "castPillBg"
    )
    val castFg by animateColorAsState(
        targetValue = if (isCasting) {
            MaterialTheme.colorScheme.onSecondary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "castPillFg"
    )
    val syncBg by animateColorAsState(
        targetValue = if (isLocalSyncActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = effectsSpec,
        label = "syncPillBg"
    )
    val syncFg by animateColorAsState(
        targetValue = if (isLocalSyncActive) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = effectsSpec,
        label = "syncPillFg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = brandIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = appTitle,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = appSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showLocalSync && onLocalSyncClick != null) {
                val syncLabel = when {
                    isLocalSyncActive && localSyncPeerCount > 0 ->
                        "${stringResource(R.string.sync_button_active)} ($localSyncPeerCount)"
                    isLocalSyncActive -> stringResource(R.string.sync_button_active)
                    else -> stringResource(R.string.sync_button)
                }
                Surface(
                    onClick = onLocalSyncClick,
                    shape = CircleShape,
                    color = syncBg,
                    contentColor = syncFg,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isLocalSyncActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    shadowElevation = if (isLocalSyncActive) 4.dp else 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocalSyncActive) Icons.Rounded.WifiTethering else Icons.Rounded.Hub,
                            contentDescription = syncLabel,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = syncLabel,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Surface(
                onClick = onCastClick,
                shape = CircleShape,
                color = castBg,
                contentColor = castFg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isCasting) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                ),
                shadowElevation = if (isCasting) 4.dp else 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isCasting) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                        contentDescription = stringResource(R.string.cast_button),
                        modifier = Modifier.size(18.dp)
                    )
                    if (!showLocalSync) {
                        Text(
                            text = stringResource(if (isCasting) R.string.cast_active else R.string.cast_button),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastControlSheet(
    externalDisplays: List<ExternalDisplayInfo>,
    activeDisplayId: Int?,
    onConnectDisplay: (Int) -> Unit,
    onDisconnect: () -> Unit,
    onOpenSystemCastSettings: () -> Unit,
    onOpenBigScreenPreview: () -> Unit,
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
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = stringResource(R.string.cast_sheet_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            Text(
                text = stringResource(R.string.cast_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.cast_external_displays),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (externalDisplays.isEmpty()) {
                        Text(
                            text = stringResource(R.string.cast_no_displays),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        externalDisplays.forEach { display ->
                            val isConnected = display.displayId == activeDisplayId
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
                                        imageVector = if (isConnected) Icons.Rounded.CastConnected else Icons.Rounded.Tv,
                                        contentDescription = null,
                                        tint = if (isConnected) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = display.name,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                                if (isConnected) {
                                    OutlinedPillButton(
                                        text = stringResource(R.string.cast_disconnect),
                                        contentColor = MaterialTheme.colorScheme.error,
                                        onClick = onDisconnect,
                                        height = 38.dp
                                    )
                                } else {
                                    TonalPillButton(
                                        text = stringResource(R.string.cast_connect_display),
                                        onClick = { onConnectDisplay(display.displayId) },
                                        height = 38.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PrimaryPillButton(
                text = stringResource(R.string.cast_open_system),
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                onClick = onOpenSystemCastSettings,
                modifier = Modifier.fillMaxWidth()
            )

            TonalPillButton(
                text = stringResource(R.string.cast_preview_tv),
                icon = Icons.Rounded.Tv,
                onClick = {
                    onDismiss()
                    onOpenBigScreenPreview()
                },
                height = 48.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun BigScreenScoreboardDialog(
    appTitle: String,
    scoreboard: CastScoreboardState?,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0C1017),
            contentColor = Color(0xFFF1F5F9)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (scoreboard != null) {
                                "${scoreboard.gameTitle} • ${scoreboard.groupName}"
                            } else {
                                appTitle
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFF1F5F9)
                        )
                        if (scoreboard != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = buildString {
                                    append(stringResource(R.string.game_round_label, scoreboard.roundNumber))
                                    scoreboard.targetScore?.let {
                                        append("  •  ")
                                        append(stringResource(R.string.game_target_badge, it))
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = Color(0xFF1E293B),
                        contentColor = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFF334155))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.cast_close_preview),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                if (scoreboard == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.cast_tv_waiting),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFF94A3B8)
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            scoreboard.rankedScores,
                            key = { _, entry -> entry.player.id }
                        ) { index, entry ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = if (entry.isLeader) Color(0xFF1A2334) else Color(0xFF141A24),
                                border = BorderStroke(
                                    width = if (entry.isLeader) 2.dp else 1.dp,
                                    color = if (entry.isLeader) Color(0xFFFBBF24) else Color(0xFF243044)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (entry.isLeader) Color(0xFFFBBF24) else Color(0xFF94A3B8)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    PlayerAvatarBadge(
                                        name = entry.player.name,
                                        colorHex = entry.player.colorHex,
                                        size = 44.dp
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = entry.player.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color(0xFFF1F5F9),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (entry.isLeader) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = Color(0xFFFBBF24),
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                    Text(
                                        text = entry.score.toString(),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = if (entry.isLeader) Color(0xFF34D399) else Color(0xFFF1F5F9)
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
