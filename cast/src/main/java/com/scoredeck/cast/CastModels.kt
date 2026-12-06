package com.scoredeck.cast

enum class CastTransport {
    PRESENTATION,
    GOOGLE_CAST,
    LG_WEBOS,
    SAMSUNG_TIZEN,
    DLNA
}

data class ExternalDisplayInfo(
    val id: String,
    val name: String,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val transport: CastTransport = CastTransport.PRESENTATION,
    val isAwaitingPairing: Boolean = false,
    val hostAddress: String? = null
)

data class CastScreenGroup(
    val key: String,
    val name: String,
    val options: List<ExternalDisplayInfo>
) {
    val activeOption: ExternalDisplayInfo?
        get() = options.firstOrNull { it.isConnected }
            ?: options.firstOrNull { it.isConnecting }

    val isConnected: Boolean
        get() = options.any { it.isConnected }

    val isConnecting: Boolean
        get() = !isConnected && options.any { it.isConnecting }

    val isAwaitingPairing: Boolean
        get() = options.any { it.isAwaitingPairing }
}

/**
 * Groups multiple cast transports belonging to the same physical TV (matched by LAN IP
 * address or normalized TV name) into a single [CastScreenGroup] so the Cast sheet shows
 * one entry per TV with one button per available protocol.
 */
fun groupDisplaysByTv(displays: List<ExternalDisplayInfo>): List<CastScreenGroup> {
    if (displays.isEmpty()) return emptyList()

    val groups = mutableListOf<MutableList<ExternalDisplayInfo>>()
    for (display in displays) {
        val host = display.hostAddress?.trim()?.takeIf { it.isNotEmpty() }
        val normName = normalizeTvDisplayName(display.name)
        val match = groups.firstOrNull { bucket ->
            bucket.any { existing ->
                val existingHost = existing.hostAddress?.trim()?.takeIf { it.isNotEmpty() }
                (host != null && existingHost != null && host == existingHost) ||
                    (normName.isNotEmpty() && normName == normalizeTvDisplayName(existing.name))
            }
        }
        if (match != null) {
            match += display
        } else {
            groups += mutableListOf(display)
        }
    }

    return groups.map { bucket ->
        val dedupedByTransport = bucket
            .groupBy { it.transport }
            .values
            .map { sameTransport ->
                sameTransport.firstOrNull { it.isConnected }
                    ?: sameTransport.firstOrNull { it.isConnecting }
                    ?: sameTransport.first()
            }
            .sortedBy { transportPriority(it.transport) }

        val primary = dedupedByTransport.first()
        val bestName = dedupedByTransport
            .map { it.name.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: primary.name
        val key = dedupedByTransport.firstNotNullOfOrNull { it.hostAddress?.trim()?.takeIf(String::isNotEmpty) }
            ?: normalizeTvDisplayName(bestName).ifEmpty { primary.id }

        CastScreenGroup(
            key = key,
            name = bestName,
            options = dedupedByTransport
        )
    }
}

internal fun normalizeTvDisplayName(name: String): String {
    return name
        .trim()
        .lowercase()
        .replace(Regex("\\s+"), " ")
}

private fun transportPriority(transport: CastTransport): Int = when (transport) {
    CastTransport.GOOGLE_CAST -> 0
    CastTransport.LG_WEBOS -> 1
    CastTransport.SAMSUNG_TIZEN -> 2
    CastTransport.PRESENTATION -> 3
    CastTransport.DLNA -> 4
}

data class CastUiState(
    val externalDisplays: List<ExternalDisplayInfo> = emptyList(),
    val isCastingToDisplay: Boolean = false,
    val isSheetOpen: Boolean = false,
    val isBigScreenPreviewOpen: Boolean = false,
    val webCastUrl: String? = null,
    val isWebCastActive: Boolean = false
) {
    val isCasting: Boolean
        get() = isCastingToDisplay || isWebCastActive || isBigScreenPreviewOpen
}
