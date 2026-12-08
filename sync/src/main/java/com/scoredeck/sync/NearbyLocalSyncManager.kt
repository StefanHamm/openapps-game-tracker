package com.scoredeck.sync

import android.content.Context
import android.os.Build
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.scoredeck.core.sync.ConnectedPeer
import com.scoredeck.core.sync.DiscoveredHost
import com.scoredeck.core.sync.LocalSyncUiState
import com.scoredeck.core.sync.SyncConnectionStatus
import com.scoredeck.core.sync.SyncRole
import com.scoredeck.sync.protocol.HostAdvertisement
import com.scoredeck.sync.protocol.SyncMessageType
import com.scoredeck.sync.protocol.SyncProtocolConstants
import com.scoredeck.sync.protocol.SyncWireCodec
import com.scoredeck.sync.protocol.SyncWireMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Host-authoritative local multiplayer manager powered by Google Nearby Connections API.
 *
 * Uses [Strategy.P2P_STAR] so the host automatically coordinates Bluetooth + BLE + Wi-Fi Direct/WLAN
 * with multiple joined friends. Guests can either edit collaboratively (sending actions to the host
 * for authoritative broadcast) or watch in View-Only mode controlled by the host's live toggle.
 */
class NearbyLocalSyncManager(
    context: Context,
    private val onSnapshotReceived: (gameId: String, snapshotJson: String) -> Unit,
    private val onRemoteActionReceived: (gameId: String, actionJson: String, senderName: String) -> Unit,
    private val onHostEndedMatch: (gameId: String) -> Unit
) {
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(context.applicationContext)

    private val defaultDeviceName: String =
        Build.MODEL?.takeIf { it.isNotBlank() } ?: "Player"

    private val _state = MutableStateFlow(
        LocalSyncUiState(localDeviceName = defaultDeviceName)
    )
    val state: StateFlow<LocalSyncUiState> = _state.asStateFlow()

    private val pendingPeerNames = mutableMapOf<String, String>()
    private var hostEndpointId: String? = null
    private var discoveryGameIdFilter: String? = null
    private var latestHostSnapshotJson: String? = null
    private var revisionCounter: Long = 0L
    private var lastGuestRevision: Long = 0L

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type != Payload.Type.BYTES) return
            val bytes = payload.asBytes() ?: return
            val message = SyncWireCodec.decodeMessage(bytes) ?: return
            handleWireMessage(message)
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            pendingPeerNames[endpointId] = connectionInfo.endpointName
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val peerName = pendingPeerNames.remove(endpointId) ?: "Device"
            if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                val current = _state.value
                when (current.role) {
                    SyncRole.HOST -> {
                        val updatedPeers = current.connectedPeers
                            .filterNot { it.endpointId == endpointId } +
                            ConnectedPeer(endpointId = endpointId, name = peerName)
                        _state.update {
                            it.copy(
                                status = SyncConnectionStatus.CONNECTED,
                                connectedPeers = updatedPeers,
                                lastError = null
                            )
                        }
                        sendInitialStateToGuest(endpointId)
                    }

                    SyncRole.GUEST -> {
                        hostEndpointId = endpointId
                        connectionsClient.stopDiscovery()
                        _state.update {
                            it.copy(
                                status = SyncConnectionStatus.CONNECTED,
                                connectedPeers = listOf(
                                    ConnectedPeer(
                                        endpointId = endpointId,
                                        name = it.hostName ?: peerName
                                    )
                                ),
                                lastError = null
                            )
                        }
                    }

                    SyncRole.NONE -> {
                        connectionsClient.disconnectFromEndpoint(endpointId)
                    }
                }
            } else {
                _state.update {
                    val fallbackStatus = when (it.role) {
                        SyncRole.HOST -> if (it.connectedPeers.isEmpty()) {
                            SyncConnectionStatus.ADVERTISING
                        } else {
                            SyncConnectionStatus.CONNECTED
                        }

                        SyncRole.GUEST -> SyncConnectionStatus.IDLE
                        SyncRole.NONE -> SyncConnectionStatus.IDLE
                    }
                    it.copy(
                        role = if (it.role == SyncRole.GUEST) SyncRole.NONE else it.role,
                        status = fallbackStatus,
                        lastError = result.status.statusMessage ?: "Connection failed"
                    )
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            pendingPeerNames.remove(endpointId)
            val current = _state.value
            if (current.role == SyncRole.HOST) {
                val remaining = current.connectedPeers.filterNot { it.endpointId == endpointId }
                _state.update {
                    it.copy(
                        connectedPeers = remaining,
                        status = if (remaining.isEmpty()) {
                            SyncConnectionStatus.ADVERTISING
                        } else {
                            SyncConnectionStatus.CONNECTED
                        }
                    )
                }
            } else if (current.role == SyncRole.GUEST && endpointId == hostEndpointId) {
                hostEndpointId = null
                lastGuestRevision = 0L
                _state.update {
                    it.copy(
                        role = SyncRole.NONE,
                        status = SyncConnectionStatus.IDLE,
                        hostName = null,
                        connectedPeers = emptyList(),
                        lastError = "Disconnected from host"
                    )
                }
            }
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val host = SyncWireCodec.decodeAdvertisement(endpointId, info.endpointName) ?: return
            val filter = discoveryGameIdFilter
            if (filter != null && host.gameId != filter) return

            _state.update { current ->
                val updated = current.discoveredHosts
                    .filterNot { it.endpointId == endpointId } + host
                current.copy(discoveredHosts = updated)
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _state.update { current ->
                current.copy(
                    discoveredHosts = current.discoveredHosts.filterNot { it.endpointId == endpointId }
                )
            }
        }
    }

    fun updateLocalDeviceName(name: String) {
        val cleaned = name.trim().ifEmpty { defaultDeviceName }
        _state.update { it.copy(localDeviceName = cleaned) }
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }

    fun startHosting(
        gameId: String,
        gameTitle: String,
        groupName: String,
        initialSnapshotJson: String?
    ) {
        disconnectAll()
        latestHostSnapshotJson = initialSnapshotJson
        revisionCounter = 1L

        val deviceName = _state.value.localDeviceName.ifBlank { defaultDeviceName }
        val allowEdits = _state.value.allowGuestEdits
        val advertisement = SyncWireCodec.encodeAdvertisement(
            HostAdvertisement(
                gameId = gameId,
                gameTitle = gameTitle,
                hostName = deviceName,
                groupName = groupName,
                allowGuestEdits = allowEdits
            )
        )

        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()

        _state.update {
            it.copy(
                role = SyncRole.HOST,
                status = SyncConnectionStatus.ADVERTISING,
                activeGameId = gameId,
                activeGameTitle = gameTitle,
                hostName = deviceName,
                connectedPeers = emptyList(),
                discoveredHosts = emptyList(),
                lastError = null
            )
        }

        connectionsClient.startAdvertising(
            advertisement,
            SyncProtocolConstants.SERVICE_ID,
            connectionLifecycleCallback,
            options
        ).addOnFailureListener { error ->
            _state.update {
                it.copy(
                    role = SyncRole.NONE,
                    status = SyncConnectionStatus.IDLE,
                    lastError = error.localizedMessage ?: "Failed to start local hosting"
                )
            }
        }
    }

    fun startDiscovering(filterGameId: String? = null) {
        disconnectAll()
        discoveryGameIdFilter = filterGameId

        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()

        _state.update {
            it.copy(
                role = SyncRole.NONE,
                status = SyncConnectionStatus.DISCOVERING,
                discoveredHosts = emptyList(),
                lastError = null
            )
        }

        connectionsClient.startDiscovery(
            SyncProtocolConstants.SERVICE_ID,
            endpointDiscoveryCallback,
            options
        ).addOnFailureListener { error ->
            _state.update {
                it.copy(
                    status = SyncConnectionStatus.IDLE,
                    lastError = error.localizedMessage ?: "Failed to scan for nearby games"
                )
            }
        }
    }

    fun stopDiscovering() {
        connectionsClient.stopDiscovery()
        _state.update { current ->
            if (current.status == SyncConnectionStatus.DISCOVERING) {
                current.copy(status = SyncConnectionStatus.IDLE)
            } else {
                current
            }
        }
    }

    fun updateHostedGame(gameId: String, gameTitle: String) {
        if (_state.value.role != SyncRole.HOST || gameId.isBlank()) return
        _state.update {
            it.copy(
                activeGameId = gameId,
                activeGameTitle = gameTitle.ifBlank { gameId }
            )
        }
    }

    fun updateGuestGameLabel(gameId: String, gameTitle: String) {
        _state.update { current ->
            if (current.role != SyncRole.GUEST || current.activeGameId != gameId) {
                current
            } else {
                current.copy(activeGameTitle = gameTitle.ifBlank { gameId })
            }
        }
    }

    fun joinHost(host: DiscoveredHost) {
        lastGuestRevision = 0L
        val deviceName = _state.value.localDeviceName.ifBlank { defaultDeviceName }
        _state.update {
            it.copy(
                role = SyncRole.GUEST,
                status = SyncConnectionStatus.CONNECTING,
                activeGameId = host.gameId,
                activeGameTitle = host.gameTitle,
                hostName = host.hostName,
                allowGuestEdits = host.allowGuestEdits,
                lastError = null
            )
        }

        connectionsClient.requestConnection(
            deviceName,
            host.endpointId,
            connectionLifecycleCallback
        ).addOnFailureListener { error ->
            _state.update {
                it.copy(
                    role = SyncRole.NONE,
                    status = SyncConnectionStatus.IDLE,
                    hostName = null,
                    lastError = error.localizedMessage ?: "Failed to join host"
                )
            }
        }
    }

    fun setAllowGuestEdits(allow: Boolean) {
        val current = _state.value
        _state.update { it.copy(allowGuestEdits = allow) }
        if (current.role != SyncRole.HOST) return

        val gameId = current.activeGameId ?: return
        val message = SyncWireMessage(
            type = SyncMessageType.PERMISSIONS,
            gameId = gameId,
            revision = ++revisionCounter,
            allowGuestEdits = allow,
            senderName = current.localDeviceName
        )
        broadcastToAllPeers(message)
    }

    fun broadcastSnapshot(gameId: String, snapshotJson: String) {
        val current = _state.value
        if (current.role != SyncRole.HOST) return
        latestHostSnapshotJson = snapshotJson
        if (current.connectedPeers.isEmpty()) return

        val message = SyncWireMessage(
            type = SyncMessageType.SNAPSHOT,
            gameId = gameId,
            revision = ++revisionCounter,
            allowGuestEdits = current.allowGuestEdits,
            senderName = current.localDeviceName,
            payloadJson = snapshotJson
        )
        broadcastToAllPeers(message)
    }

    fun broadcastMatchEnded(gameId: String) {
        val current = _state.value
        if (current.role != SyncRole.HOST) return
        latestHostSnapshotJson = null
        if (current.connectedPeers.isEmpty()) return

        val message = SyncWireMessage(
            type = SyncMessageType.MATCH_ENDED,
            gameId = gameId,
            revision = ++revisionCounter,
            allowGuestEdits = current.allowGuestEdits,
            senderName = current.localDeviceName
        )
        broadcastToAllPeers(message)
    }

    fun sendGuestAction(gameId: String, actionJson: String) {
        val current = _state.value
        val targetHost = hostEndpointId ?: return
        if (current.role != SyncRole.GUEST || !current.allowGuestEdits) return

        val message = SyncWireMessage(
            type = SyncMessageType.ACTION,
            gameId = gameId,
            senderName = current.localDeviceName,
            payloadJson = actionJson
        )
        sendToPeers(listOf(targetHost), message)
    }

    fun disconnectAll() {
        connectionsClient.stopAdvertising()
        connectionsClient.stopDiscovery()
        connectionsClient.stopAllEndpoints()
        pendingPeerNames.clear()
        hostEndpointId = null
        latestHostSnapshotJson = null
        lastGuestRevision = 0L

        _state.update { current ->
            LocalSyncUiState(
                localDeviceName = current.localDeviceName,
                allowGuestEdits = current.allowGuestEdits
            )
        }
    }

    private fun sendInitialStateToGuest(endpointId: String) {
        val current = _state.value
        val gameId = current.activeGameId ?: return
        val snapshot = latestHostSnapshotJson

        val message = if (snapshot != null) {
            SyncWireMessage(
                type = SyncMessageType.SNAPSHOT,
                gameId = gameId,
                revision = revisionCounter,
                allowGuestEdits = current.allowGuestEdits,
                senderName = current.localDeviceName,
                payloadJson = snapshot
            )
        } else {
            SyncWireMessage(
                type = SyncMessageType.PERMISSIONS,
                gameId = gameId,
                revision = revisionCounter,
                allowGuestEdits = current.allowGuestEdits,
                senderName = current.localDeviceName
            )
        }
        sendToPeers(listOf(endpointId), message)
    }

    private fun broadcastToAllPeers(message: SyncWireMessage) {
        val peerIds = _state.value.connectedPeers.map { it.endpointId }
        if (peerIds.isEmpty()) return
        sendToPeers(peerIds, message)
    }

    private fun sendToPeers(peerIds: List<String>, message: SyncWireMessage) {
        if (peerIds.isEmpty()) return
        runCatching {
            val payload = Payload.fromBytes(SyncWireCodec.encodeMessage(message))
            connectionsClient.sendPayload(peerIds, payload)
        }
    }

    private fun acceptGuestRevision(incoming: Long): Boolean {
        if (!HostedGameFollow.acceptGuestRevision(lastGuestRevision, incoming)) return false
        lastGuestRevision = incoming
        return true
    }

    private fun handleWireMessage(message: SyncWireMessage) {
        val current = _state.value
        when (message.type) {
            SyncMessageType.SNAPSHOT -> {
                if (current.role != SyncRole.GUEST) return
                if (!acceptGuestRevision(message.revision)) return
                _state.update {
                    it.copy(
                        activeGameId = message.gameId,
                        allowGuestEdits = message.allowGuestEdits
                    )
                }
                if (message.payloadJson.isNotBlank()) {
                    onSnapshotReceived(message.gameId, message.payloadJson)
                }
            }

            SyncMessageType.PERMISSIONS -> {
                if (current.role != SyncRole.GUEST) return
                _state.update { it.copy(allowGuestEdits = message.allowGuestEdits) }
            }

            SyncMessageType.MATCH_ENDED -> {
                if (current.role != SyncRole.GUEST) return
                if (!acceptGuestRevision(message.revision)) return
                _state.update { it.copy(activeGameId = message.gameId) }
                onHostEndedMatch(message.gameId)
            }

            SyncMessageType.ACTION -> {
                if (current.role != SyncRole.HOST || !current.allowGuestEdits) return
                if (message.payloadJson.isNotBlank()) {
                    onRemoteActionReceived(message.gameId, message.payloadJson, message.senderName)
                }
            }
        }
    }
}
