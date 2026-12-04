package com.scoredeck.sync.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scoredeck.core.sync.DiscoveredHost
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.sync.SyncConnectionStatus
import com.scoredeck.core.sync.SyncRole
import com.scoredeck.core.ui.components.MetaPillBadge
import com.scoredeck.core.ui.components.OutlinedPillButton
import com.scoredeck.core.ui.components.PrimaryPillButton
import com.scoredeck.core.ui.components.TonalPillButton
import com.scoredeck.sync.NearbyPermissionHelper
import com.scoredeck.sync.R

/**
 * Shared Local Multiplayer bottom sheet used by both standalone game apps and the All-in-One Hub.
 *
 * Powered by Google Nearby Connections (Bluetooth + Wi-Fi Direct / WLAN).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LocalSyncSheet(
    syncState: LocalSyncUiState,
    canHostCurrentGame: Boolean,
    @Suppress("UNUSED_PARAMETER") currentGameTitle: String? = null,
    supportedGameIds: Set<String>,
    onHostGame: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onJoinHost: (DiscoveredHost) -> Unit,
    onToggleAllowGuestEdits: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it } || NearbyPermissionHelper.hasAllPermissions(context)) {
            pendingAction?.invoke()
        }
        pendingAction = null
    }

    fun runWithPermissions(action: () -> Unit) {
        if (NearbyPermissionHelper.hasAllPermissions(context)) {
            action()
        } else {
            pendingAction = action
            permissionLauncher.launch(NearbyPermissionHelper.requiredPermissions())
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Compact Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Hub,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = stringResource(R.string.sync_sheet_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // Error notice if present
            syncState.lastError?.let { errorText ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (syncState.role) {
                SyncRole.HOST -> {
                    HostingStatusCard(
                        syncState = syncState,
                        onToggleAllowGuestEdits = onToggleAllowGuestEdits,
                        onStopHosting = onDisconnect
                    )
                }

                SyncRole.GUEST -> {
                    GuestStatusCard(
                        syncState = syncState,
                        onLeave = onDisconnect
                    )
                }

                SyncRole.NONE -> {
                    val isDiscovering = syncState.status == SyncConnectionStatus.DISCOVERING

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PrimaryPillButton(
                            text = stringResource(R.string.sync_host_button),
                            icon = Icons.Rounded.WifiTethering,
                            enabled = canHostCurrentGame,
                            onClick = { runWithPermissions(onHostGame) },
                            modifier = Modifier.weight(1f)
                        )
                        TonalPillButton(
                            text = stringResource(R.string.sync_join_button),
                            icon = Icons.Rounded.Radar,
                            onClick = {
                                if (isDiscovering) {
                                    onStopScan()
                                } else {
                                    runWithPermissions(onStartScan)
                                }
                            },
                            containerColor = if (isDiscovering) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (isDiscovering) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            height = 50.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!canHostCurrentGame && !isDiscovering && syncState.discoveredHosts.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sync_host_start_match_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isDiscovering) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularWavyProgressIndicator(
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.sync_scanning_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (syncState.discoveredHosts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            syncState.discoveredHosts.forEach { host ->
                                val supported = supportedGameIds.isEmpty() || host.gameId in supportedGameIds
                                DiscoveredHostRow(
                                    host = host,
                                    supported = supported,
                                    onJoin = { runWithPermissions { onJoinHost(host) } }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostingStatusCard(
    syncState: LocalSyncUiState,
    onToggleAllowGuestEdits: (Boolean) -> Unit,
    onStopHosting: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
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
                        text = stringResource(R.string.sync_hosting_active_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = syncState.activeGameTitle.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MetaPillBadge(
                    text = stringResource(R.string.sync_peers_count, syncState.connectedPeers.size)
                )
            }

            if (syncState.connectedPeers.isEmpty()) {
                Text(
                    text = stringResource(R.string.sync_waiting_for_peers),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    syncState.connectedPeers.forEach { peer ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = peer.name,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                MetaPillBadge(
                                    text = stringResource(
                                        if (syncState.allowGuestEdits) R.string.sync_mode_collab
                                        else R.string.sync_mode_view_only
                                    )
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Collaborative vs View-Only toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.sync_allow_guest_edits_title),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = syncState.allowGuestEdits,
                    onCheckedChange = onToggleAllowGuestEdits
                )
            }

            OutlinedPillButton(
                text = stringResource(R.string.sync_stop_hosting),
                icon = Icons.Rounded.LinkOff,
                contentColor = MaterialTheme.colorScheme.error,
                onClick = onStopHosting,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GuestStatusCard(
    syncState: LocalSyncUiState,
    onLeave: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (syncState.status == SyncConnectionStatus.CONNECTING) {
                            stringResource(R.string.sync_connecting_to, syncState.hostName.orEmpty())
                        } else {
                            stringResource(R.string.sync_connected_to, syncState.hostName.orEmpty())
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = syncState.activeGameTitle.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (syncState.allowGuestEdits) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (syncState.allowGuestEdits) Icons.Rounded.Edit else Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(
                                if (syncState.allowGuestEdits) R.string.sync_mode_collab
                                else R.string.sync_mode_view_only
                            ),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            OutlinedPillButton(
                text = stringResource(R.string.sync_leave_game),
                icon = Icons.Rounded.LinkOff,
                contentColor = MaterialTheme.colorScheme.error,
                onClick = onLeave,
                height = 46.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DiscoveredHostRow(
    host: DiscoveredHost,
    supported: Boolean,
    onJoin: () -> Unit
) {
    Surface(
        onClick = onJoin,
        enabled = supported,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${host.gameTitle} • ${host.hostName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (host.groupName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = host.groupName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (supported) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.sync_join_button),
                    tint = MaterialTheme.colorScheme.primary
                )
            } else {
                MetaPillBadge(text = stringResource(R.string.sync_unsupported_game))
            }
        }
    }
}
