package com.scoredeck.cast

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.net.ConnectivityManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared offscreen renderer and LAN HTTP server for network-based TV casting
 * (Google Cast, DLNA/UPnP, LG WebOS, Samsung Tizen, and Web Browser).
 *
 * Renders the Compose TV scoreboard onto a private 1080p VirtualDisplay, encodes
 * changed frames to JPEG, serves both `/scoreboard.jpg` and a live fullscreen
 * HTML viewer at `/` with Server-Sent Events (`/events`) and `/version` polling.
 */
internal class ScoreboardStreamHost(
    private val activity: ComponentActivity,
    private val displayManager: DisplayManager,
    private val contentState: MutableState<(@Composable () -> Unit)?>
) {
    var ignoreDisplayCallbacks: Boolean = false
        private set

    val displayId: Int?
        get() = virtualDisplay?.display?.displayId

    val isRunning: Boolean
        get() = running

    val currentVersion: Int
        get() = generation.get()

    val hasFrame: Boolean
        get() = imageBytes.get() != null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val imageBytes = AtomicReference<ByteArray?>(null)
    private val generation = AtomicInteger(0)
    private val lastImageReaderAtMs = AtomicLong(0L)
    private val lastContentSignalAtMs = AtomicLong(0L)
    private val frameListeners = CopyOnWriteArrayList<(Int) -> Unit>()

    @Volatile
    private var sessionToken: String = newSessionToken()
    private var running = false
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var presentation: ScoreboardPresentation? = null
    private var server: ScoreboardHttpServer? = null
    private var worker: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var lastHash = 0L
    private var hasPublishedHash = false
    private var firstPendingAtMs = 0L
    private var pendingBitmap: Bitmap? = null
    private var pixelBuffer: IntArray? = null

    private val encodeRunnable = Runnable {
        val frame = pendingBitmap
        pendingBitmap = null
        firstPendingAtMs = 0L
        if (frame != null) publishFrame(frame)
    }

    private val contentFallbackRunnable = Runnable {
        if (!running) return@Runnable
        if (lastImageReaderAtMs.get() >= lastContentSignalAtMs.get() && imageBytes.get() != null) {
            return@Runnable
        }
        captureViaPixelCopy()
    }

    fun addFrameListener(listener: (Int) -> Unit) {
        frameListeners.addIfAbsent(listener)
    }

    fun removeFrameListener(listener: (Int) -> Unit) {
        frameListeners.remove(listener)
    }

    fun ensureStarted(): Boolean {
        if (running) return true
        val host = selectIpv4Host(null, lanCandidates(activity))
        if (host == null) {
            Log.w(TAG, "No LAN address available for scoreboard streaming")
            return false
        }
        val thread = HandlerThread("ScoreDeckCastEncode")
        thread.start()
        worker = thread
        workerHandler = Handler(thread.looper)
        sessionToken = newSessionToken()
        lastImageReaderAtMs.set(0L)
        lastContentSignalAtMs.set(0L)
        val http = try {
            ScoreboardHttpServer(
                currentImage = { imageBytes.get() },
                currentVersionToken = { versionToken() }
            )
        } catch (error: Exception) {
            Log.w(TAG, "Could not start scoreboard HTTP server", error)
            thread.quitSafely()
            worker = null
            workerHandler = null
            return false
        }
        server = http
        running = true
        Log.i(TAG, "Serving scoreboard at http://$host:${http.port}/")
        try {
            openDisplay()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not render the scoreboard offscreen", error)
            stop()
            return false
        }
        scheduleFallbackCapture(1_200L)
        scheduleFallbackCapture(2_500L)
        return true
    }

    fun baseUrl(peer: InetAddress? = null): String? {
        val port = server?.port ?: return null
        val host = selectIpv4Host(peer, lanCandidates(activity)) ?: return null
        return "http://$host:$port"
    }

    fun imageUrl(peer: InetAddress? = null, version: Int = generation.get()): String? {
        val base = baseUrl(peer) ?: return null
        return "$base$IMAGE_PATH?v=$sessionToken-$version"
    }

    /**
     * Nudges the offscreen Presentation to redraw and arms a safety-net PixelCopy capture in
     * case the VirtualDisplay's ImageReader skips delivering an onImageAvailable callback.
     */
    fun notifyContentChanged(invalidateWindow: Boolean = true) {
        if (!running) return
        val now = SystemClock.uptimeMillis()
        lastContentSignalAtMs.set(now)
        if (invalidateWindow) {
            mainHandler.post {
                if (!running) return@post
                presentation?.window?.decorView?.invalidate()
            }
        }
        mainHandler.removeCallbacks(contentFallbackRunnable)
        mainHandler.postDelayed(contentFallbackRunnable, CONTENT_FALLBACK_MS)
    }

    private fun versionToken(): String {
        val v = generation.get()
        return if (v > 0) "$sessionToken-$v" else ""
    }

    fun stop() {
        if (!running && server == null && virtualDisplay == null) return
        running = false
        mainHandler.removeCallbacksAndMessages(null)
        ignoreDisplayCallbacks = true
        try {
            presentation?.dismiss()
            presentation = null
            virtualDisplay?.release()
            virtualDisplay = null
            imageReader?.close()
            imageReader = null
        } catch (error: RuntimeException) {
            Log.w(TAG, "Stopping the scoreboard stream failed", error)
        } finally {
            ignoreDisplayCallbacks = false
        }
        server?.close()
        server = null
        imageBytes.set(null)
        generation.set(0)
        lastImageReaderAtMs.set(0L)
        lastContentSignalAtMs.set(0L)
        val thread = worker
        val handler = workerHandler
        worker = null
        workerHandler = null
        if (handler != null) {
            handler.post {
                handler.removeCallbacks(encodeRunnable)
                pendingBitmap?.recycle()
                pendingBitmap = null
                firstPendingAtMs = 0L
                lastHash = 0L
                hasPublishedHash = false
                pixelBuffer = null
                thread?.quitSafely()
            }
        } else {
            lastHash = 0L
            hasPublishedHash = false
            pixelBuffer = null
            thread?.quitSafely()
        }
    }

    private fun openDisplay() {
        val reader = newReader()
        imageReader = reader
        val handler = workerHandler ?: return
        reader.setOnImageAvailableListener({ source ->
            val image = try {
                source.acquireLatestImage()
            } catch (_: RuntimeException) {
                null
            } ?: return@setOnImageAvailableListener
            try {
                if (!running) return@setOnImageAvailableListener
                lastImageReaderAtMs.set(SystemClock.uptimeMillis())
                val bitmap = image.toScoreboardBitmap() ?: return@setOnImageAvailableListener
                enqueue(bitmap)
            } finally {
                image.close()
            }
        }, handler)

        ignoreDisplayCallbacks = true
        try {
            val created = displayManager.createVirtualDisplay(
                DISPLAY_NAME,
                WIDTH,
                HEIGHT,
                DENSITY_DPI,
                reader.surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            ) ?: error("Virtual display was not created")
            virtualDisplay = created
            val shown = ScoreboardPresentation(
                host = activity,
                display = created.display,
                contentState = contentState,
                onDrawCallback = { notifyContentChanged(invalidateWindow = false) }
            )
            shown.show()
            presentation = shown
            shown.window?.decorView?.post {
                shown.window?.decorView?.invalidate()
            }
        } finally {
            ignoreDisplayCallbacks = false
        }
    }

    private fun enqueue(bitmap: Bitmap) {
        val handler = workerHandler
        if (!running || handler == null) {
            bitmap.recycle()
            return
        }
        val now = SystemClock.uptimeMillis()
        if (pendingBitmap == null) {
            firstPendingAtMs = now
        }
        pendingBitmap?.recycle()
        pendingBitmap = bitmap
        handler.removeCallbacks(encodeRunnable)
        val elapsed = (now - firstPendingAtMs).coerceAtLeast(0L)
        val delay = (MAX_DEBOUNCE_MS - elapsed).coerceIn(0L, FRAME_SETTLE_MS)
        handler.postDelayed(encodeRunnable, delay)
    }

    private fun publishFrame(frame: Bitmap) {
        try {
            if (!running) return
            val width = frame.width
            val height = frame.height
            val pixels = if (width == WIDTH && height == HEIGHT) {
                pixelBuffer ?: IntArray(WIDTH * HEIGHT).also { pixelBuffer = it }
            } else {
                IntArray(width * height)
            }
            frame.getPixels(pixels, 0, width, 0, 0, width, height)
            val fingerprint = analyzeArgbFrame(width, height, pixels)
            if (fingerprint.isBlank) return
            if (hasPublishedHash && fingerprint.hash == lastHash && imageBytes.get() != null) return
            val encoded = ByteArrayOutputStream()
            if (!frame.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, encoded)) return
            lastHash = fingerprint.hash
            hasPublishedHash = true
            imageBytes.set(encoded.toByteArray())
            val version = generation.incrementAndGet()
            server?.notifyVersion("$sessionToken-$version")
            mainHandler.post {
                if (!running) return@post
                for (listener in frameListeners) {
                    listener(version)
                }
            }
        } finally {
            frame.recycle()
        }
    }

    private fun scheduleFallbackCapture(delayMs: Long) {
        mainHandler.postDelayed({
            if (!running || imageBytes.get() != null) return@postDelayed
            captureViaPixelCopy()
        }, delayMs)
    }

    private fun captureViaPixelCopy() {
        if (!running) return
        val window = presentation?.window ?: return
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(window, bitmap, { result ->
                if (!running || result != PixelCopy.SUCCESS) {
                    if (running && result != PixelCopy.SUCCESS) {
                        Log.w(TAG, "Could not copy the scoreboard frame: $result")
                    }
                    bitmap.recycle()
                    return@request
                }
                workerHandler?.post { enqueue(bitmap) } ?: bitmap.recycle()
            }, mainHandler)
        } catch (error: RuntimeException) {
            bitmap.recycle()
            Log.w(TAG, "Could not copy the scoreboard frame", error)
        }
    }

    private companion object {
        const val TAG = "ScoreDeckCast"
        const val DISPLAY_NAME = "ScoreDeck.scoreboard"
        const val IMAGE_PATH = "/scoreboard.jpg"
        const val WIDTH = 1920
        const val HEIGHT = 1080
        const val DENSITY_DPI = 320
        const val JPEG_QUALITY = 90
        const val FRAME_SETTLE_MS = 280L
        const val MAX_DEBOUNCE_MS = 750L
        const val CONTENT_FALLBACK_MS = 550L

        fun newSessionToken(): String = UUID.randomUUID().toString().substring(0, 8)
    }
}

private fun newReader(): ImageReader {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ImageReader.newInstance(
            1920,
            1080,
            PixelFormat.RGBA_8888,
            3,
            HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_CPU_READ_OFTEN
        )
    } else {
        @Suppress("DEPRECATION")
        ImageReader.newInstance(1920, 1080, PixelFormat.RGBA_8888, 3)
    }
}

private fun Image.toScoreboardBitmap(): Bitmap? {
    val plane = planes.firstOrNull() ?: return null
    val buffer = plane.buffer.duplicate()
    buffer.rewind()
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val pixels = rgba8888ToArgb(width, height, plane.pixelStride, plane.rowStride, bytes) ?: return null
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

internal fun lanCandidates(context: Context): List<InetAddress> {
    val active = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return@runCatching emptyList()
        manager.getLinkProperties(manager.activeNetwork)
            ?.linkAddresses
            ?.map { it.address }
            .orEmpty()
    }.getOrDefault(emptyList())
    val interfaces = runCatching {
        NetworkInterface.getNetworkInterfaces()?.asSequence()?.flatMap { nif ->
            if (!nif.isUp || nif.isLoopback) emptySequence() else nif.inetAddresses.asSequence()
        }?.toList().orEmpty()
    }.getOrDefault(emptyList())
    return active + interfaces
}

/**
 * Tiny LAN HTTP server serving:
 * - `/` and `/index.html`: zero-flicker live HTML scoreboard viewer
 * - `/scoreboard.jpg`: latest rendered scoreboard JPEG (for Cast, DLNA, and browser viewer)
 * - `/version`: plain-text frame generation number
 * - `/events`: Server-Sent Events pushing new frame versions immediately
 */
private class ScoreboardHttpServer(
    private val currentImage: () -> ByteArray?,
    private val currentVersionToken: () -> String
) {
    private val socket = bindPreferredServerSocket()
    private val clients = Executors.newCachedThreadPool()
    private val sseClients = CopyOnWriteArrayList<SseClient>()
    private val keepAlive: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private val viewerHtmlBytes = scoreboardViewerHtml().toByteArray(Charsets.UTF_8)
    val port: Int

    init {
        port = socket.localPort
        keepAlive.scheduleWithFixedDelay({
            broadcastSse(": keepalive\n\n")
        }, 15, 15, TimeUnit.SECONDS)
        Thread({
            while (!socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: Exception) {
                    break
                }
                try {
                    clients.execute { serve(client) }
                } catch (_: Exception) {
                    runCatching { client.close() }
                }
            }
        }, "ScoreDeckCastHttp").apply { isDaemon = true }.start()
    }

    fun notifyVersion(token: String) {
        if (sseClients.isEmpty() || token.isEmpty()) return
        val payload = "data: $token\n\n"
        clients.execute { broadcastSse(payload) }
    }

    fun close() {
        runCatching { socket.close() }
        keepAlive.shutdownNow()
        for (sse in sseClients) {
            sse.close()
        }
        sseClients.clear()
        clients.shutdownNow()
    }

    private fun broadcastSse(chunk: String) {
        val bytes = chunk.toByteArray(Charsets.UTF_8)
        for (sse in sseClients) {
            if (!sse.write(bytes)) {
                sseClients.remove(sse)
                sse.close()
            }
        }
    }

    private fun serve(client: Socket) {
        var keepOpen = false
        try {
            client.soTimeout = 4_000
            val head = readHead(client.getInputStream()) ?: return
            val request = parseHttpRequest(head)
            if (request == null) {
                client.getOutputStream().write(
                    httpResponse(405, "Method Not Allowed", "text/plain", ByteArray(0))
                )
                return
            }
            if (request.method == "OPTIONS") {
                client.getOutputStream().write(
                    httpResponse(204, "No Content", null, ByteArray(0))
                )
                return
            }
            val out = client.getOutputStream()
            val includeBody = request.method != "HEAD"
            when (request.path) {
                "/", "/index.html" -> {
                    out.write(
                        httpResponse(
                            status = 200,
                            reason = "OK",
                            contentType = "text/html; charset=utf-8",
                            body = viewerHtmlBytes,
                            includeBody = includeBody,
                            contentLength = viewerHtmlBytes.size
                        )
                    )
                    out.flush()
                }

                IMAGE_PATH -> {
                    val image = currentImage()
                    val cacheControl = if (hasVersionQuery(head)) {
                        "private, max-age=60"
                    } else {
                        "no-store"
                    }
                    val response = if (image != null) {
                        httpResponse(
                            status = 200,
                            reason = "OK",
                            contentType = "image/jpeg",
                            body = image,
                            includeBody = includeBody,
                            contentLength = image.size,
                            cacheControl = cacheControl,
                            extraHeaders = DLNA_IMAGE_HEADERS
                        )
                    } else {
                        val body = "waiting".toByteArray()
                        httpResponse(
                            status = 503,
                            reason = "Unavailable",
                            contentType = "text/plain",
                            body = body,
                            includeBody = includeBody,
                            contentLength = body.size
                        )
                    }
                    out.write(response)
                    out.flush()
                }

                VERSION_PATH -> {
                    val token = currentVersionToken().ifEmpty { "0" }
                    val body = token.toByteArray(Charsets.US_ASCII)
                    out.write(
                        httpResponse(
                            status = 200,
                            reason = "OK",
                            contentType = "text/plain; charset=utf-8",
                            body = body,
                            includeBody = includeBody,
                            contentLength = body.size
                        )
                    )
                    out.flush()
                }

                EVENTS_PATH -> {
                    client.soTimeout = 0
                    val sse = SseClient(client, out)
                    val initial = buildString {
                        val token = currentVersionToken()
                        if (token.isNotEmpty()) append("data: ").append(token).append("\n\n")
                        else append(": connected\n\n")
                    }.toByteArray(Charsets.UTF_8)
                    if (sse.write(sseResponseHeaders()) && sse.write(initial)) {
                        sseClients.add(sse)
                        keepOpen = true
                    } else {
                        sse.close()
                    }
                }

                else -> {
                    val body = "missing".toByteArray()
                    out.write(
                        httpResponse(
                            status = 404,
                            reason = "Not Found",
                            contentType = "text/plain",
                            body = body,
                            includeBody = includeBody,
                            contentLength = body.size
                        )
                    )
                    out.flush()
                }
            }
        } catch (_: Exception) {
        } finally {
            if (!keepOpen) {
                runCatching { client.close() }
            }
        }
    }

    private fun readHead(input: java.io.InputStream): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(512)
        while (out.size() < 8_192) {
            val count = try {
                input.read(buf)
            } catch (_: Exception) {
                -1
            }
            if (count < 0) break
            out.write(buf, 0, count)
            if (out.toString(Charsets.ISO_8859_1.name()).contains("\r\n\r\n")) break
        }
        if (out.size() == 0) return null
        return out.toString(Charsets.ISO_8859_1.name())
    }

    private class SseClient(
        private val socket: Socket,
        private val out: OutputStream
    ) {
        @Synchronized
        fun write(bytes: ByteArray): Boolean {
            return try {
                out.write(bytes)
                out.flush()
                true
            } catch (_: Exception) {
                false
            }
        }

        fun close() {
            runCatching { socket.close() }
        }
    }

    private companion object {
        const val IMAGE_PATH = "/scoreboard.jpg"
        const val VERSION_PATH = "/version"
        const val EVENTS_PATH = "/events"
        val DLNA_IMAGE_HEADERS = listOf(
            "transferMode.dlna.org" to "Interactive",
            "contentFeatures.dlna.org" to "DLNA.ORG_PN=JPEG_LRG;DLNA.ORG_OP=00;DLNA.ORG_CI=0"
        )
    }
}

internal val PREFERRED_STREAM_HTTP_PORTS = intArrayOf(8484, 8485, 8486)

/**
 * Binds the local scoreboard HTTP server to a short, bookmarkable port (e.g. `8484`) so TV
 * browsers can easily open or bookmark `http://<phone-ip>:8484`, falling back to an
 * OS-assigned ephemeral port if every preferred port is already occupied.
 */
internal fun bindPreferredServerSocket(
    preferredPorts: IntArray = PREFERRED_STREAM_HTTP_PORTS
): ServerSocket {
    for (candidate in preferredPorts) {
        val serverSocket = ServerSocket()
        try {
            serverSocket.reuseAddress = true
            serverSocket.bind(InetSocketAddress(candidate))
            return serverSocket
        } catch (_: Exception) {
            runCatching { serverSocket.close() }
        }
    }
    return ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress(0))
    }
}
