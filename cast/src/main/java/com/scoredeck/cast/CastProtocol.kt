package com.scoredeck.cast

import android.content.Context
import android.view.View
import com.scoredeck.core.R as CoreR
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.ui.components.formatSignedScore
import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Custom Google Cast message namespace used by ScoreDeck's Custom Web Receiver
 * (`cast-receiver/`). Mirrors the bidirectional JSON snapshot pattern:
 * - Phone -> TV: `snapshot`
 * - TV -> Phone: `ready`, `snapshot-request`, `diagnostic`
 */
const val CAST_SCOREBOARD_NAMESPACE = "urn:x-cast:com.scoredeck.scoreboard"
const val CAST_PROTOCOL_VERSION = 1

@Serializable
enum class CastLayoutDirection {
    LTR,
    RTL
}

@Serializable
enum class CastBrightness {
    DARK,
    LIGHT
}

@Serializable
enum class CastSnapshotRequestReason {
    INITIAL,
    RECONNECT,
    INVALID_SNAPSHOT,
    NO_STATE,
    UNKNOWN
}

@Serializable
enum class CastDiagnosticSeverity {
    INFO,
    WARNING,
    ERROR
}

@Serializable
data class CastSupportedProtocol(
    val min: Int,
    val max: Int
)

@Serializable
data class CastThemeRoles(
    val background: String = "#0C1017",
    val surface: String = "#141A24",
    val surfaceLeader: String = "#1A2334",
    val border: String = "#243044",
    val text: String = "#F1F5F9",
    val muted: String = "#94A3B8",
    val accent: String = "#38BDF8",
    val positive: String = "#34D399",
    val negative: String = "#FB7185",
    val gold: String = "#FBBF24"
)

@Serializable
data class CastThemePayload(
    val brightness: CastBrightness = CastBrightness.DARK,
    val roles: CastThemeRoles = CastThemeRoles()
)

@Serializable
data class CastPresentationPayload(
    val languageTag: String = "en",
    val layoutDirection: CastLayoutDirection = CastLayoutDirection.LTR,
    val brandText: String = "ScoreDeck",
    val roundLabel: String = "",
    val targetLabel: String? = null,
    val leaderLabel: String = "Leading",
    val waitingTitle: String = "ScoreDeck",
    val waitingText: String = "Waiting for game…"
)

@Serializable
data class CastGamePayload(
    val gameTitle: String,
    val groupName: String,
    val roundNumber: Int,
    val targetScore: Int? = null,
    val orderedPlayerIds: List<String> = emptyList(),
    val leaderPlayerIds: List<String> = emptyList()
)

@Serializable
data class CastPlayerPayload(
    val id: String,
    val rank: Int,
    val name: String,
    val avatarColorHex: String,
    val score: Int,
    val scoreText: String,
    val roundDelta: Int? = null,
    val roundDeltaText: String? = null,
    val isLeader: Boolean = false,
    val progressFraction: Float? = null
)

@Serializable
data class CastSnapshotPayload(
    val mode: String,
    val game: CastGamePayload? = null,
    val players: List<CastPlayerPayload> = emptyList(),
    val presentation: CastPresentationPayload = CastPresentationPayload(),
    val theme: CastThemePayload = CastThemePayload()
) {
    companion object {
        const val MODE_SCOREBOARD = "scoreboard"
        const val MODE_WAITING = "waiting"
    }
}

@Serializable
data class CastSnapshotMessage(
    val protocolVersion: Int = CAST_PROTOCOL_VERSION,
    val messageType: String = TYPE,
    val messageId: String,
    val gameSessionId: String,
    val revision: Long,
    val capabilities: List<String> = listOf("scoreboard-v1", "theme-roles"),
    val payload: CastSnapshotPayload
) {
    companion object {
        const val TYPE = "snapshot"
    }
}

sealed interface CastReceiverMessage {
    val protocolVersion: Int
    val messageType: String
    val messageId: String
}

@Serializable
data class CastReadyMessage(
    override val protocolVersion: Int = CAST_PROTOCOL_VERSION,
    override val messageType: String = TYPE,
    override val messageId: String = "",
    val receiverInstanceId: String = "",
    val receiverBuildId: String = "",
    val supportedProtocol: CastSupportedProtocol = CastSupportedProtocol(
        min = CAST_PROTOCOL_VERSION,
        max = CAST_PROTOCOL_VERSION
    ),
    val capabilities: List<String> = emptyList()
) : CastReceiverMessage {
    companion object {
        const val TYPE = "ready"
    }
}

@Serializable
data class CastSnapshotRequestMessage(
    override val protocolVersion: Int = CAST_PROTOCOL_VERSION,
    override val messageType: String = TYPE,
    override val messageId: String = "",
    val receiverInstanceId: String = "",
    val reason: CastSnapshotRequestReason = CastSnapshotRequestReason.UNKNOWN,
    val lastAppliedGameSessionId: String? = null,
    val lastAppliedRevision: Long? = null
) : CastReceiverMessage {
    companion object {
        const val TYPE = "snapshot-request"
    }
}

@Serializable
data class CastDiagnosticMessage(
    override val protocolVersion: Int = CAST_PROTOCOL_VERSION,
    override val messageType: String = TYPE,
    override val messageId: String = "",
    val severity: CastDiagnosticSeverity = CastDiagnosticSeverity.INFO,
    val code: String = "",
    val relatedMessageId: String? = null,
    val details: String? = null
) : CastReceiverMessage {
    companion object {
        const val TYPE = "diagnostic"
    }
}

internal object CastProtocolCodec {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun encodeSnapshot(message: CastSnapshotMessage): String {
        return json.encodeToString(CastSnapshotMessage.serializer(), message)
    }

    fun validateSnapshot(message: CastSnapshotMessage): List<String> {
        val errors = mutableListOf<String>()
        if (message.protocolVersion < 1) errors += "protocolVersion"
        if (message.messageType != CastSnapshotMessage.TYPE) errors += "messageType"
        if (message.messageId.isBlank()) errors += "messageId"
        if (message.gameSessionId.isBlank()) errors += "gameSessionId"
        if (message.revision < 1L) errors += "revision"
        val payload = message.payload
        if (payload.mode != CastSnapshotPayload.MODE_SCOREBOARD &&
            payload.mode != CastSnapshotPayload.MODE_WAITING
        ) {
            errors += "payload.mode"
        }
        if (payload.mode == CastSnapshotPayload.MODE_SCOREBOARD && payload.game == null) {
            errors += "payload.game"
        }
        if (payload.players.any { it.id.isBlank() || it.name.isBlank() }) {
            errors += "payload.players"
        }
        return errors
    }

    fun decodeReceiverMessage(raw: String): CastReceiverMessage? {
        val element = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
        val type = element.stringOrNull("messageType") ?: return null
        return when (type) {
            CastReadyMessage.TYPE -> decodeReady(raw, element)
            CastSnapshotRequestMessage.TYPE -> decodeSnapshotRequest(raw, element)
            CastDiagnosticMessage.TYPE -> decodeDiagnostic(raw)
            else -> null
        }
    }

    private fun decodeReady(raw: String, obj: JsonObject): CastReadyMessage? {
        return runCatching {
            json.decodeFromString(CastReadyMessage.serializer(), raw)
        }.getOrElse {
            val version = obj.stringOrNull("protocolVersion")?.toIntOrNull() ?: CAST_PROTOCOL_VERSION
            CastReadyMessage(
                protocolVersion = version,
                messageId = obj.stringOrNull("messageId").orEmpty(),
                receiverInstanceId = obj.stringOrNull("receiverInstanceId").orEmpty(),
                receiverBuildId = obj.stringOrNull("receiverBuildId").orEmpty()
            )
        }
    }

    private fun decodeSnapshotRequest(raw: String, obj: JsonObject): CastSnapshotRequestMessage? {
        return runCatching {
            json.decodeFromString(CastSnapshotRequestMessage.serializer(), raw)
        }.getOrElse {
            val reasonName = obj.stringOrNull("reason")
            val reason = CastSnapshotRequestReason.entries.firstOrNull {
                it.name.equals(reasonName, ignoreCase = true)
            } ?: CastSnapshotRequestReason.UNKNOWN
            val version = obj.stringOrNull("protocolVersion")?.toIntOrNull() ?: CAST_PROTOCOL_VERSION
            CastSnapshotRequestMessage(
                protocolVersion = version,
                messageId = obj.stringOrNull("messageId").orEmpty(),
                receiverInstanceId = obj.stringOrNull("receiverInstanceId").orEmpty(),
                reason = reason,
                lastAppliedGameSessionId = obj.stringOrNull("lastAppliedGameSessionId"),
                lastAppliedRevision = obj.stringOrNull("lastAppliedRevision")?.toLongOrNull()
            )
        }
    }

    private fun decodeDiagnostic(raw: String): CastDiagnosticMessage? {
        return runCatching {
            json.decodeFromString(CastDiagnosticMessage.serializer(), raw)
        }.getOrNull()
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        return (this[key] as? JsonPrimitive)?.contentOrNull
    }
}

internal fun buildCastSnapshotPayload(
    scoreboard: CastScoreboardState?,
    waitingTitle: String,
    languageTag: String,
    layoutDirection: CastLayoutDirection,
    roundLabel: String,
    targetLabel: String?,
    leaderLabel: String,
    waitingText: String,
    brandText: String = "ScoreDeck",
    theme: CastThemePayload = CastThemePayload()
): CastSnapshotPayload {
    val presentation = CastPresentationPayload(
        languageTag = languageTag.ifBlank { "en" },
        layoutDirection = layoutDirection,
        brandText = brandText,
        roundLabel = roundLabel,
        targetLabel = targetLabel,
        leaderLabel = leaderLabel,
        waitingTitle = waitingTitle.ifBlank { brandText },
        waitingText = waitingText
    )
    if (scoreboard == null) {
        return CastSnapshotPayload(
            mode = CastSnapshotPayload.MODE_WAITING,
            game = null,
            players = emptyList(),
            presentation = presentation,
            theme = theme
        )
    }

    val target = scoreboard.targetScore
    val players = scoreboard.rankedScores.mapIndexed { index, entry ->
        val progress = if (target != null && target > 0) {
            (entry.score.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
        CastPlayerPayload(
            id = entry.player.id,
            rank = index + 1,
            name = entry.player.name,
            avatarColorHex = formatCssHexColor(entry.player.colorHex),
            score = entry.score,
            scoreText = entry.score.toString(),
            roundDelta = entry.roundDelta,
            roundDeltaText = entry.roundDelta?.let(::formatSignedScore),
            isLeader = entry.isLeader,
            progressFraction = progress
        )
    }

    val game = CastGamePayload(
        gameTitle = scoreboard.gameTitle,
        groupName = scoreboard.groupName,
        roundNumber = scoreboard.roundNumber,
        targetScore = target,
        orderedPlayerIds = players.map { it.id },
        leaderPlayerIds = players.filter { it.isLeader }.map { it.id }
    )

    return CastSnapshotPayload(
        mode = CastSnapshotPayload.MODE_SCOREBOARD,
        game = game,
        players = players,
        presentation = presentation,
        theme = theme
    )
}

internal fun formatCssHexColor(argb: Long): String {
    return String.format(Locale.US, "#%06X", argb and 0xFFFFFFL)
}

internal fun buildCastSnapshotPayloadForContext(
    context: Context,
    scoreboard: CastScoreboardState?,
    waitingTitle: String
): CastSnapshotPayload {
    val config = context.resources.configuration
    val locale = config.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
    val direction = if (config.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
        CastLayoutDirection.RTL
    } else {
        CastLayoutDirection.LTR
    }
    val roundLabel = scoreboard?.let {
        context.getString(CoreR.string.game_round_label, it.roundNumber)
    }.orEmpty()
    val targetLabel = scoreboard?.targetScore?.let {
        context.getString(CoreR.string.game_target_badge, it)
    }
    return buildCastSnapshotPayload(
        scoreboard = scoreboard,
        waitingTitle = waitingTitle,
        languageTag = locale.toLanguageTag(),
        layoutDirection = direction,
        roundLabel = roundLabel,
        targetLabel = targetLabel,
        leaderLabel = context.getString(R.string.cast_label_leader),
        waitingText = context.getString(CoreR.string.cast_tv_waiting)
    )
}
