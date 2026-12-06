package com.scoredeck.cast

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Pure-Kotlin LG WebOS SSAP client (RFC 6455 WebSocket over `wss://<tv>:3001` with
 * `ws://<tv>:3000` fallback). Pairs once with the TV, caches the `client-key`, and opens
 * ScoreDeck's live fullscreen HTML scoreboard in the TV's built-in browser so updates stream
 * smoothly via Server-Sent Events without DLNA photo reload flashes.
 */
internal class LgWebOsCastClient(
    private val context: Context,
    private val streamHost: ScoreboardStreamHost,
    private val onStateChanged: (connected: Boolean, connecting: Boolean, awaitingPairing: Boolean) -> Unit,
    private val onFailed: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ScoreDeckWebOs").apply { isDaemon = true }
    }
    private val running = AtomicBoolean(false)

    @Volatile
    private var ws: MinimalWebSocket? = null
    @Volatile
    private var launchedAppId: String? = null
    @Volatile
    private var launchedSessionId: String? = null
    @Volatile
    private var connected = false

    val isConnected: Boolean
        get() = connected

    fun start(host: String) {
        stop()
        if (!streamHost.ensureStarted()) {
            Log.w(TAG, "No LAN address available for LG WebOS")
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
        connected = false
        launchedAppId = null
        launchedSessionId = null
        notifyState(connected = false, connecting = true, awaitingPairing = false)

        executor.execute {
            connectAndLaunch(host, viewerUrl)
        }
    }

    fun stop() {
        val wasRunning = running.getAndSet(false)
        val socket = ws
        val appId = launchedAppId
        val sessionId = launchedSessionId
        ws = null
        launchedAppId = null
        launchedSessionId = null
        connected = false
        if (socket != null) {
            executor.execute {
                if (appId != null) {
                    runCatching { socket.sendText(buildCloseAppMessage(appId, sessionId)) }
                }
                socket.close()
            }
        }
        if (wasRunning) {
            notifyState(connected = false, connecting = false, awaitingPairing = false)
        }
    }

    private fun connectAndLaunch(host: String, viewerUrl: String) {
        val socket = openWebSocket(host)
        if (socket == null || !running.get()) {
            socket?.close()
            fail()
            return
        }
        ws = socket
        try {
            val savedKey = loadClientKey(host)
            socket.sendText(buildRegisterMessage(savedKey))

            var registered = false
            while (running.get()) {
                val frame = socket.readTextFrame() ?: break
                val msg = runCatching { JSONObject(frame) }.getOrNull() ?: continue
                val type = msg.optString("type")
                val id = msg.optString("id")
                val payload = msg.optJSONObject("payload")

                when {
                    type == "response" && id == REG_ID &&
                        payload?.optString("pairingType") == "PROMPT" -> {
                        notifyState(connected = false, connecting = true, awaitingPairing = true)
                    }

                    type == "registered" && id == REG_ID -> {
                        val key = payload?.optString("client-key")?.takeIf { it.isNotBlank() }
                        if (key != null) saveClientKey(host, key)
                        registered = true
                        notifyState(connected = false, connecting = true, awaitingPairing = false)
                        socket.sendText(buildLaunchUrlMessage(viewerUrl))
                    }

                    type == "response" && id == LAUNCH_ID -> {
                        val returnValue = payload?.optBoolean("returnValue", true) ?: true
                        if (returnValue) {
                            launchedAppId = payload?.optString("id")?.takeIf { it.isNotBlank() }
                            launchedSessionId = payload?.optString("sessionId")?.takeIf { it.isNotBlank() }
                            connected = true
                            Log.i(TAG, "Opened ScoreDeck scoreboard on LG WebOS ($host)")
                            notifyState(connected = true, connecting = false, awaitingPairing = false)
                        } else {
                            fail()
                            return
                        }
                    }

                    type == "error" -> {
                        Log.w(TAG, "LG WebOS SSAP error ($id): ${msg.optString("error")}")
                        if (!registered || !connected) {
                            fail()
                            return
                        }
                    }
                }
            }
        } catch (error: Exception) {
            if (running.get()) {
                Log.w(TAG, "LG WebOS SSAP session failed", error)
            }
        } finally {
            socket.close()
            if (ws === socket) ws = null
            if (running.get() && !connected) {
                fail()
            }
        }
    }

    private fun openWebSocket(host: String): MinimalWebSocket? {
        // Newer webOS (22+) requires WSS on 3001; older webOS uses WS on 3000.
        runCatching { MinimalWebSocket.connect(host, PORT_WSS, useTls = true) }
            .getOrNull()
            ?.let { return it }
        return runCatching { MinimalWebSocket.connect(host, PORT_WS, useTls = false) }
            .getOrNull()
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

    private fun loadClientKey(host: String): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("key_$host", null)

    private fun saveClientKey(host: String, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("key_$host", key)
            .apply()
    }

    internal companion object {
        private const val TAG = "ScoreDeckWebOs"
        private const val PREFS_NAME = "scoredeck_lg_webos_keys"
        private const val PORT_WS = 3000
        private const val PORT_WSS = 3001
        private const val REG_ID = "reg_1"
        private const val LAUNCH_ID = "launch_1"
        private const val CLOSE_ID = "close_1"

        fun buildRegisterMessage(clientKey: String?): String = buildString {
            append("{\"id\":\"").append(REG_ID).append("\",\"type\":\"register\",\"payload\":{")
            append("\"forcePairing\":false,\"pairingType\":\"PROMPT\",")
            if (!clientKey.isNullOrBlank()) {
                append("\"client-key\":\"").append(escapeJson(clientKey)).append("\",")
            }
            append("\"manifest\":{\"manifestVersion\":1,\"appVersion\":\"1.0\",")
            append("\"permissions\":[\"LAUNCH\",\"LAUNCH_WEBAPP\",\"CONTROL_DISPLAY\"]}")
            append("}}")
        }

        fun buildLaunchUrlMessage(url: String): String =
            "{\"id\":\"$LAUNCH_ID\",\"type\":\"request\",\"uri\":\"ssap://system.launcher/open\"," +
                "\"payload\":{\"target\":\"${escapeJson(url)}\"}}"

        fun buildCloseAppMessage(appId: String, sessionId: String?): String = buildString {
            append("{\"id\":\"").append(CLOSE_ID).append("\",\"type\":\"request\",")
            append("\"uri\":\"ssap://system.launcher/close\",\"payload\":{\"id\":\"")
            append(escapeJson(appId)).append('"')
            if (!sessionId.isNullOrBlank()) {
                append(",\"sessionId\":\"").append(escapeJson(sessionId)).append('"')
            }
            append("}}")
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

/**
 * Minimal RFC 6455 WebSocket client for local LAN Smart TV sockets (LG WebOS SSAP and
 * Samsung Tizen Remote Control channels).
 */
internal class MinimalWebSocket private constructor(
    private val socket: Socket,
    private val input: BufferedInputStream,
    private val output: OutputStream
) {
    private val random = SecureRandom()

    @Synchronized
    fun sendText(text: String) {
        writeFrame(opcode = 0x1, payload = text.toByteArray(Charsets.UTF_8))
    }

    fun readTextFrame(): String? {
        while (true) {
            val b0 = input.read()
            if (b0 < 0) return null
            val b1 = input.read()
            if (b1 < 0) return null
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var length = (b1 and 0x7F).toLong()
            if (length == 126L) {
                val hi = input.read()
                val lo = input.read()
                if (hi < 0 || lo < 0) return null
                length = ((hi shl 8) or lo).toLong()
            } else if (length == 127L) {
                var acc = 0L
                repeat(8) {
                    val v = input.read()
                    if (v < 0) return null
                    acc = (acc shl 8) or v.toLong()
                }
                length = acc
            }
            if (length < 0 || length > 1_048_576) return null
            val maskKey = if (masked) readExact(input, 4) else null
            val payload = readExact(input, length.toInt())
            if (maskKey != null) {
                for (i in payload.indices) {
                    payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                }
            }
            when (opcode) {
                0x1 -> return payload.toString(Charsets.UTF_8)
                0x8 -> return null // Close
                0x9 -> writeFrame(opcode = 0xA, payload = payload) // Ping -> Pong
                0xA -> continue // Pong
                else -> continue
            }
        }
    }

    fun close() {
        runCatching { writeFrame(opcode = 0x8, payload = ByteArray(0)) }
        runCatching { socket.close() }
    }

    @Synchronized
    private fun writeFrame(opcode: Int, payload: ByteArray) {
        val header = ByteArrayOutputStream()
        header.write(0x80 or (opcode and 0x0F))
        val len = payload.size
        when {
            len <= 125 -> header.write(0x80 or len)
            len <= 65_535 -> {
                header.write(0x80 or 126)
                header.write((len ushr 8) and 0xFF)
                header.write(len and 0xFF)
            }
            else -> {
                header.write(0x80 or 127)
                for (shift in 56 downTo 0 step 8) {
                    header.write(((len.toLong() ushr shift) and 0xFF).toInt())
                }
            }
        }
        val mask = ByteArray(4)
        random.nextBytes(mask)
        header.write(mask)
        val maskedPayload = ByteArray(len)
        for (i in 0 until len) {
            maskedPayload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
        }
        output.write(header.toByteArray())
        output.write(maskedPayload)
        output.flush()
    }

    companion object {
        fun connect(
            host: String,
            port: Int,
            useTls: Boolean,
            path: String = "/",
            initialReadTimeoutMs: Int = 30_000,
            idleReadTimeoutMs: Int = 0
        ): MinimalWebSocket {
            val rawSocket: Socket = if (useTls) {
                // Local Smart TVs present a self-signed certificate on LAN WebSocket ports.
                val trustLocalTv = arrayOf<TrustManager>(object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
                    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                })
                val ctx = SSLContext.getInstance("TLS")
                ctx.init(null, trustLocalTv, SecureRandom())
                val ssl = ctx.socketFactory.createSocket() as SSLSocket
                ssl.connect(InetSocketAddress(host, port), 3_000)
                ssl.soTimeout = initialReadTimeoutMs
                ssl.startHandshake()
                ssl
            } else {
                Socket().apply {
                    connect(InetSocketAddress(host, port), 3_000)
                    soTimeout = initialReadTimeoutMs
                }
            }

            val normalizedPath = if (path.startsWith("/")) path else "/$path"
            val keyBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val wsKey = Base64.getEncoder().encodeToString(keyBytes)
            val handshake = buildString {
                append("GET ").append(normalizedPath).append(" HTTP/1.1\r\n")
                append("Host: ").append(host).append(':').append(port).append("\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Key: ").append(wsKey).append("\r\n")
                append("Sec-WebSocket-Version: 13\r\n")
                append("\r\n")
            }
            val out = rawSocket.getOutputStream()
            out.write(handshake.toByteArray(Charsets.US_ASCII))
            out.flush()

            val input = BufferedInputStream(rawSocket.getInputStream())
            val responseHead = readHttpHeaders(input)
            if (!responseHead.contains(" 101 ")) {
                runCatching { rawSocket.close() }
                error("WebSocket upgrade rejected: ${responseHead.lineSequence().firstOrNull()}")
            }
            // Allow idle reads while TV stays open on scoreboard
            rawSocket.soTimeout = idleReadTimeoutMs
            return MinimalWebSocket(rawSocket, input, out)
        }

        private fun readHttpHeaders(input: InputStream): String {
            val buf = ByteArrayOutputStream()
            var state = 0
            while (buf.size() < 8_192) {
                val b = input.read()
                if (b < 0) break
                buf.write(b)
                state = when {
                    state == 0 && b == '\r'.code -> 1
                    state == 1 && b == '\n'.code -> 2
                    state == 2 && b == '\r'.code -> 3
                    state == 3 && b == '\n'.code -> break
                    b == '\r'.code -> 1
                    else -> 0
                }
            }
            return buf.toString(Charsets.ISO_8859_1.name())
        }

        private fun readExact(input: InputStream, count: Int): ByteArray {
            val out = ByteArray(count)
            var offset = 0
            while (offset < count) {
                val n = input.read(out, offset, count - offset)
                if (n < 0) throw EOFException("Unexpected EOF in WebSocket frame")
                offset += n
            }
            return out
        }
    }
}
