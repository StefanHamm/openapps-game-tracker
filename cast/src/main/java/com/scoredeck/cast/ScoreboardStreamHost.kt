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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared offscreen renderer and LAN HTTP server for network-based TV casting
 * (Google Cast, DLNA/UPnP, LG WebOS, and Web Browser).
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
    private val frameListeners = CopyOnWriteArrayList<(Int) -> Unit>()

    private var running = false
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var presentation: ScoreboardPresentation? = null
    private var server: ScoreboardHttpServer? = null
    private var worker: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var lastHash = 0
    private var encodePosted = false
    private var pendingBitmap: Bitmap? = null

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
        val http = try {
            ScoreboardHttpServer(
                currentImage = { imageBytes.get() },
                currentVersion = { generation.get() }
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
        return "$base$IMAGE_PATH?v=$version"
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
        lastHash = 0
        val thread = worker
        val handler = workerHandler
        worker = null
        workerHandler = null
        if (handler != null) {
            handler.post {
                pendingBitmap?.recycle()
                pendingBitmap = null
                encodePosted = false
                thread?.quitSafely()
            }
        } else {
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
            val shown = ScoreboardPresentation(activity, created.display, contentState)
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
        pendingBitmap?.recycle()
        pendingBitmap = bitmap
        if (encodePosted) return
        encodePosted = true
        handler.postDelayed({
            encodePosted = false
            val frame = pendingBitmap
            pendingBitmap = null
            if (frame != null) publishFrame(frame)
        }, FRAME_SETTLE_MS)
    }

    private fun publishFrame(frame: Bitmap) {
        try {
            if (!running) return
            if (isBlank(frame)) return
            val hash = sampleHash(frame)
            if (hash == lastHash && imageBytes.get() != null) return
            val encoded = ByteArrayOutputStream()
            if (!frame.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, encoded)) return
            lastHash = hash
            imageBytes.set(encoded.toByteArray())
            val version = generation.incrementAndGet()
            server?.notifyVersion(version)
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
            val window = presentation?.window ?: return@postDelayed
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
        }, delayMs)
    }

    private fun isBlank(bitmap: Bitmap): Boolean {
        val stepX = (bitmap.width / 16).coerceAtLeast(1)
        val stepY = (bitmap.height / 9).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                if ((bitmap.getPixel(x, y) and 0x00FFFFFF) != TV_BACKGROUND) return false
                x += stepX
            }
            y += stepY
        }
        return true
    }

    private fun sampleHash(bitmap: Bitmap): Int {
        var hash = bitmap.width * 31 + bitmap.height
        val stepX = (bitmap.width / 40).coerceAtLeast(1)
        val stepY = (bitmap.height / 24).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                hash = 31 * hash + bitmap.getPixel(x, y)
                x += stepX
            }
            y += stepY
        }
        return hash
    }

    private companion object {
        const val TAG = "ScoreDeckCast"
        const val DISPLAY_NAME = "ScoreDeck.scoreboard"
        const val IMAGE_PATH = "/scoreboard.jpg"
        const val WIDTH = 1920
        const val HEIGHT = 1080
        const val DENSITY_DPI = 320
        const val JPEG_QUALITY = 90
        const val TV_BACKGROUND = 0x0C1017
        const val FRAME_SETTLE_MS = 350L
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
    private val currentVersion: () -> Int
) {
    private val socket = ServerSocket()
    private val clients = Executors.newCachedThreadPool()
    private val sseClients = CopyOnWriteArrayList<SseClient>()
    private val keepAlive: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private val viewerHtmlBytes = scoreboardViewerHtml().toByteArray(Charsets.UTF_8)
    val port: Int

    init {
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(0))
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

    fun notifyVersion(version: Int) {
        if (sseClients.isEmpty()) return
        val payload = "data: $version\n\n"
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
            val includeBody = request.method != "HEAD"
            when (request.path) {
                "/", "/index.html" -> {
                    client.getOutputStream().write(
                        httpResponse(
                            status = 200,
                            reason = "OK",
                            contentType = "text/html; charset=utf-8",
                            body = viewerHtmlBytes,
                            includeBody = includeBody,
                            contentLength = viewerHtmlBytes.size
                        )
                    )
                }

                IMAGE_PATH -> {
                    val image = currentImage()
                    val response = if (image != null) {
                        httpResponse(
                            status = 200,
                            reason = "OK",
                            contentType = "image/jpeg",
                            body = image,
                            includeBody = includeBody,
                            contentLength = image.size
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
                    client.getOutputStream().write(response)
                }

                VERSION_PATH -> {
                    val body = currentVersion().toString().toByteArray(Charsets.US_ASCII)
                    client.getOutputStream().write(
                        httpResponse(
                            status = 200,
                            reason = "OK",
                            contentType = "text/plain; charset=utf-8",
                            body = body,
                            includeBody = includeBody,
                            contentLength = body.size
                        )
                    )
                }

                EVENTS_PATH -> {
                    client.soTimeout = 0
                    val sse = SseClient(client, client.getOutputStream())
                    val initial = buildString {
                        val v = currentVersion()
                        if (v > 0) append("data: ").append(v).append("\n\n")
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
                    client.getOutputStream().write(
                        httpResponse(
                            status = 404,
                            reason = "Not Found",
                            contentType = "text/plain",
                            body = body,
                            includeBody = includeBody,
                            contentLength = body.size
                        )
                    )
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
    }
}
