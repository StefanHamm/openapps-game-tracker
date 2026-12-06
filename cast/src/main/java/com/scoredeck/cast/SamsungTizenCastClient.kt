package com.scoredeck.cast

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure-Kotlin Samsung Tizen Smart TV client (WebSocket over `wss://<tv>:8002` with
 * `ws://<tv>:8001` fallback for 2016–2017 Tizen models).
 *
 * Pairs once with the TV, caches the auth token, and launches Samsung Internet
 * (`org.tizen.browser`) directly to ScoreDeck's live fullscreen HTML scoreboard so updates
 * stream smoothly via Server-Sent Events without DLNA photo reload flashes.
 */
internal class SamsungTizenCastClient(
    private val context: Context,
    private val streamHost: ScoreboardStreamHost,
    private val onStateChanged: (connected: Boolean, connecting: Boolean, awaitingPairing: Boolean) -> Unit,
    private val onFailed: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ScoreDeckTizen").apply { isDaemon = true }
    }
    private val running = AtomicBoolean(false)

    @Volatile
    private var ws: MinimalWebSocket? = null
    @Volatile
    private var activeHost: String? = null
    @Volatile
    private var connected = false

    val isConnected: Boolean
        get() = connected

    fun start(host: String) {
        stop()
        if (!streamHost.ensureStarted()) {
            Log.w(TAG, "No LAN address available for Samsung Tizen")
            notifyState(connected = false, connecting = false, awaitingPairing = false)
            mainHandler.post { onFailed() }
            return
        }
        val peer = runCatching { InetAddress.getByName(host) }.getOrNull()
        val viewerUrl = streamHost.baseUrl(peer)
        if (viewerUrl == null) {
            notifyState(connected = false, connecting = false, awaitingPairing = false)
            mainHandler.post { onFailed() }
            return
        }
        running.set(true)
        activeHost = host
        connected = false
        notifyState(connected = false, connecting = true, awaitingPairing = false)

        executor.execute {
            connectAndLaunch(host, viewerUrl)
        }
    }

    fun stop() {
        val wasRunning = running.getAndSet(false)
        val socket = ws
        val host = activeHost
        val wasConnected = connected
        ws = null
        activeHost = null
        connected = false
        if (socket != null || (wasConnected && host != null)) {
            executor.execute {
                if (wasConnected && host != null) {
                    runCatching { closeBrowserApp(host) }
                }
                socket?.close()
            }
        }
        if (wasRunning) {
            notifyState(connected = false, connecting = false, awaitingPairing = false)
        }
    }

    private fun connectAndLaunch(host: String, viewerUrl: String) {
        val savedToken = loadToken(host)
        val outcome = attemptSession(host, viewerUrl, token = savedToken)
        // If a previously saved token was revoked on the TV, clear it and prompt once for a new token.
        if (outcome == SessionOutcome.UNAUTHORIZED && !savedToken.isNullOrBlank() && running.get()) {
            clearToken(host)
            attemptSession(host, viewerUrl, token = null)
        }
    }

    private fun attemptSession(
        host: String,
        viewerUrl: String,
        token: String?
    ): SessionOutcome {
        if (token.isNullOrBlank()) {
            // Samsung displays the Allow/Deny pairing banner as soon as an untokenized
            // WSS connection opens and holds the handshake until the user accepts.
            notifyState(connected = false, connecting = true, awaitingPairing = true)
        }
        val path = buildWebSocketPath(APP_NAME, token)
        val socket = openWebSocket(host, path)
        if (socket == null || !running.get()) {
            socket?.close()
            fail()
            return SessionOutcome.FAILED
        }
        ws = socket
        var launched = false
        try {
            while (running.get()) {
                val frame = socket.readTextFrame() ?: break
                val event = parseChannelEvent(frame) ?: continue
                when (event.type) {
                    ChannelEventType.CONNECTED -> {
                        if (!event.token.isNullOrBlank()) {
                            saveToken(host, event.token)
                        }
                        notifyState(connected = false, connecting = true, awaitingPairing = false)
                        socket.sendText(buildLaunchBrowserMessage(viewerUrl))
                        launched = true
                        connected = true
                        Log.i(TAG, "Opened ScoreDeck scoreboard on Samsung Tizen ($host)")
                        notifyState(connected = true, connecting = false, awaitingPairing = false)
                    }

                    ChannelEventType.UNAUTHORIZED -> {
                        Log.w(TAG, "Samsung Tizen authorization rejected ($host)")
                        if (token.isNullOrBlank()) {
                            fail()
                        }
                        return SessionOutcome.UNAUTHORIZED
                    }

                    ChannelEventType.TIMEOUT -> {
                        Log.w(TAG, "Samsung Tizen pairing timed out ($host)")
                        fail()
                        return SessionOutcome.FAILED
                    }

                    ChannelEventType.ERROR -> {
                        Log.w(TAG, "Samsung Tizen error ($host): ${event.detail}")
                        fail()
                        return SessionOutcome.FAILED
                    }

                    ChannelEventType.OTHER -> Unit
                }
            }
        } catch (error: Exception) {
            if (running.get()) {
                Log.w(TAG, "Samsung Tizen WebSocket session failed", error)
            }
        } finally {
            socket.close()
            if (ws === socket) ws = null
        }

        if (running.get() && !launched) {
            fail()
            return SessionOutcome.FAILED
        }
        return SessionOutcome.COMPLETED
    }

    private fun openWebSocket(host: String, path: String): MinimalWebSocket? {
        // 2018+ Tizen models require TLS on port 8002; 2016–2017 models use WS on port 8001.
        runCatching {
            MinimalWebSocket.connect(
                host = host,
                port = PORT_WSS,
                useTls = true,
                path = path,
                initialReadTimeoutMs = PAIRING_HANDSHAKE_TIMEOUT_MS
            )
        }.getOrNull()?.let { return it }

        return runCatching {
            MinimalWebSocket.connect(
                host = host,
                port = PORT_WS,
                useTls = false,
                path = path,
                initialReadTimeoutMs = PAIRING_HANDSHAKE_TIMEOUT_MS
            )
        }.getOrNull()
    }

    private fun closeBrowserApp(host: String) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("http://$host:$PORT_WS/api/v2/applications/$BROWSER_APP_ID").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 2_000
                readTimeout = 2_000
            }
            conn.responseCode
        } finally {
            conn?.disconnect()
        }
    }

    private fun fail() {
        if (!running.getAndSet(false)) return
        connected = false
        notifyState(connected = false, connecting = false, awaitingPairing = false)
        mainHandler.post { onFailed() }
    }

    private fun notifyState(connected: Boolean, connecting: Boolean, awaitingPairing: Boolean) {
        mainHandler.post { onStateChanged(connected, connecting, awaitingPairing) }
    }

    private fun loadToken(host: String): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("token_$host", null)

    private fun saveToken(host: String, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("token_$host", token)
            .apply()
    }

    private fun clearToken(host: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("token_$host")
            .apply()
    }

    private enum class SessionOutcome {
        COMPLETED,
        UNAUTHORIZED,
        FAILED
    }

    internal enum class ChannelEventType {
        CONNECTED,
        UNAUTHORIZED,
        TIMEOUT,
        ERROR,
        OTHER
    }

    internal data class ChannelEvent(
        val type: ChannelEventType,
        val token: String? = null,
        val detail: String? = null
    )

    internal companion object {
        private const val TAG = "ScoreDeckTizen"
        private const val PREFS_NAME = "scoredeck_samsung_tizen_tokens"
        private const val APP_NAME = "ScoreDeck"
        const val PORT_WS = 8001
        const val PORT_WSS = 8002
        const val BROWSER_APP_ID = "org.tizen.browser"
        private const val PAIRING_HANDSHAKE_TIMEOUT_MS = 35_000

        fun buildWebSocketPath(appName: String = APP_NAME, token: String? = null): String {
            val encodedName = Base64.getEncoder().encodeToString(appName.toByteArray(Charsets.UTF_8))
            val urlEncodedName = URLEncoder.encode(encodedName, "UTF-8")
            return buildString {
                append("/api/v2/channels/samsung.remote.control?name=").append(urlEncodedName)
                if (!token.isNullOrBlank()) {
                    append("&token=").append(URLEncoder.encode(token, "UTF-8"))
                }
            }
        }

        fun buildLaunchBrowserMessage(url: String): String =
            "{\"method\":\"ms.channel.emit\",\"params\":{" +
                "\"event\":\"ed.apps.launch\",\"to\":\"host\",\"data\":{" +
                "\"appId\":\"$BROWSER_APP_ID\"," +
                "\"action_type\":\"NATIVE_LAUNCH\"," +
                "\"metaTag\":\"${escapeJson(url)}\"" +
                "}}}"

        fun parseChannelEvent(frame: String): ChannelEvent? {
            val root = runCatching {
                Json.parseToJsonElement(frame) as? JsonObject
            }.getOrNull() ?: return null
            val event = root["event"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val dataObj = root["data"] as? JsonObject
            return when (event) {
                "ms.channel.connect" -> {
                    val token = dataObj?.get("token")?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                    ChannelEvent(ChannelEventType.CONNECTED, token = token)
                }

                "ms.channel.unauthorized" -> ChannelEvent(ChannelEventType.UNAUTHORIZED)
                "ms.channel.timeOut" -> ChannelEvent(ChannelEventType.TIMEOUT)
                "ms.error" -> {
                    val detail = dataObj?.get("message")?.jsonPrimitive?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: root["data"]?.toString()?.takeIf { it.isNotBlank() }
                    ChannelEvent(ChannelEventType.ERROR, detail = detail)
                }

                else -> ChannelEvent(ChannelEventType.OTHER, detail = event)
            }
        }

        private fun escapeJson(value: String): String = buildString(value.length) {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
    }
}
