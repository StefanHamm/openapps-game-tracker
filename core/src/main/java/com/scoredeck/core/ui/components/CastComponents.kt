package com.scoredeck.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.R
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
    @DrawableRes brandLauncherBackgroundRes: Int? = null,
    @DrawableRes brandLauncherForegroundRes: Int? = null,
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
            if (brandLauncherBackgroundRes != null && brandLauncherForegroundRes != null) {
                GameAppIcon(
                    backgroundRes = brandLauncherBackgroundRes,
                    foregroundRes = brandLauncherForegroundRes,
                    modifier = Modifier.size(40.dp),
                    contentDescription = appTitle
                )
            } else {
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CastControlSheet(
    externalDisplays: List<ExternalDisplayInfo>,
    onConnectDisplay: (String) -> Unit,
    onDisconnect: () -> Unit,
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
                    style = MaterialTheme.typography.headlineSmallEmphasized
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (externalDisplays.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = stringResource(R.string.cast_no_displays),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.cast_external_displays),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        externalDisplays.forEach { display ->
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
                                        imageVector = if (display.isConnected) {
                                            Icons.Rounded.CastConnected
                                        } else {
                                            Icons.Rounded.Tv
                                        },
                                        contentDescription = null,
                                        tint = if (display.isConnected) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = display.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (display.isConnecting) {
                                            Text(
                                                text = stringResource(R.string.cast_connecting),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (display.isConnected || display.isConnecting) {
                                    OutlinedPillButton(
                                        text = stringResource(R.string.cast_disconnect),
                                        contentColor = MaterialTheme.colorScheme.error,
                                        onClick = onDisconnect,
                                        height = 38.dp
                                    )
                                } else {
                                    TonalPillButton(
                                        text = stringResource(R.string.cast_connect_display),
                                        onClick = { onConnectDisplay(display.id) },
                                        height = 38.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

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

