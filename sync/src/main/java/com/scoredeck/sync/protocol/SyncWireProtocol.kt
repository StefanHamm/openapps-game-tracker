package com.scoredeck.sync.protocol

import com.scoredeck.core.sync.DiscoveredHost
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Shared wire protocol for ScoreDeck local multiplayer over Google Nearby Connections.
 *
 * Because [SERVICE_ID] is shared across the All-in-One Hub app and every standalone
 * per-game app, players can discover and join each other's games seamlessly as long
 * as they support the advertised `gameId`.
 */
object SyncProtocolConstants {
    const val SERVICE_ID = "com.scoredeck.local.sync.v1"
    const val PROTOCOL_VERSION = 1
}

@Serializable
data class HostAdvertisement(
    @SerialName("v") val protocolVersion: Int = SyncProtocolConstants.PROTOCOL_VERSION,
    @SerialName("g") val gameId: String,
    @SerialName("t") val gameTitle: String,
    @SerialName("h") val hostName: String,
    @SerialName("r") val groupName: String = "",
    @SerialName("e") val allowGuestEdits: Boolean = true
)

enum class SyncMessageType {
    SNAPSHOT,
    ACTION,
    PERMISSIONS,
    MATCH_ENDED
}

@Serializable
data class SyncWireMessage(
    val type: SyncMessageType,
    val protocolVersion: Int = SyncProtocolConstants.PROTOCOL_VERSION,
    val gameId: String,
    val revision: Long = 0L,
    val allowGuestEdits: Boolean = true,
    val senderName: String = "",
    val payloadJson: String = ""
)

object SyncWireCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeAdvertisement(ad: HostAdvertisement): String {
        val compact = ad.copy(
            gameTitle = ad.gameTitle.take(24),
            hostName = ad.hostName.take(24),
            groupName = ad.groupName.take(24)
        )
        return json.encodeToString(compact)
    }

    fun decodeAdvertisement(endpointId: String, endpointName: String): DiscoveredHost? {
        val ad = runCatching {
            json.decodeFromString<HostAdvertisement>(endpointName)
        }.getOrNull() ?: return null
        if (ad.protocolVersion != SyncProtocolConstants.PROTOCOL_VERSION) return null
        if (ad.gameId.isBlank()) return null
        return DiscoveredHost(
            endpointId = endpointId,
            hostName = ad.hostName.ifBlank { "Host" },
            gameId = ad.gameId,
            gameTitle = ad.gameTitle.ifBlank { ad.gameId },
            groupName = ad.groupName,
            allowGuestEdits = ad.allowGuestEdits
        )
    }

    fun encodeMessage(message: SyncWireMessage): ByteArray =
        json.encodeToString(message).encodeToByteArray()

    fun decodeMessage(bytes: ByteArray): SyncWireMessage? =
        runCatching {
            val decoded = json.decodeFromString<SyncWireMessage>(bytes.decodeToString())
            if (decoded.protocolVersion == SyncProtocolConstants.PROTOCOL_VERSION) decoded else null
        }.getOrNull()
}
