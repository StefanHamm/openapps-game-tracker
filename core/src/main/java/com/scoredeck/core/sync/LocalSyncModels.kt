package com.scoredeck.core.sync

/**
 * Role of this device inside a local Bluetooth/WLAN co-op tracking session.
 */
enum class SyncRole {
    NONE,
    HOST,
    GUEST
}

/**
 * Lifecycle state of the local Nearby Connections transport.
 */
enum class SyncConnectionStatus {
    IDLE,
    ADVERTISING,
    DISCOVERING,
    CONNECTING,
    CONNECTED
}

/**
 * A nearby hosted game discovered over Bluetooth / Wi-Fi Direct / WLAN.
 */
data class DiscoveredHost(
    val endpointId: String,
    val hostName: String,
    val gameId: String,
    val gameTitle: String,
    val groupName: String,
    val allowGuestEdits: Boolean
)

/**
 * A peer currently connected to our local game session.
 */
data class ConnectedPeer(
    val endpointId: String,
    val name: String
)

/**
 * Game-agnostic UI state for local multiplayer syncing.
 * Shared across `:core`, `:sync`, `:games:*`, and `:apps:*` without leaking transport SDK types.
 */
data class LocalSyncUiState(
    val role: SyncRole = SyncRole.NONE,
    val status: SyncConnectionStatus = SyncConnectionStatus.IDLE,
    val localDeviceName: String = "",
    val activeGameId: String? = null,
    val activeGameTitle: String? = null,
    val hostName: String? = null,
    val allowGuestEdits: Boolean = true,
    val connectedPeers: List<ConnectedPeer> = emptyList(),
    val discoveredHosts: List<DiscoveredHost> = emptyList(),
    val lastError: String? = null
) {
    val isActive: Boolean
        get() = role != SyncRole.NONE || status != SyncConnectionStatus.IDLE

    val isHost: Boolean
        get() = role == SyncRole.HOST

    val isGuest: Boolean
        get() = role == SyncRole.GUEST

    /**
     * Hosts can always edit scores; guests can edit when collaborative mode is enabled.
     */
    val canEditScores: Boolean
        get() = !isGuest || allowGuestEdits

    val isGuestViewOnly: Boolean
        get() = isGuest && !allowGuestEdits
}
