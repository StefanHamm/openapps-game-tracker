package com.scoredeck.core.cast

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
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastSession
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Google Cast connects without creating a display, so the TV has nothing to draw.
 * This renders the same TV scoreboard onto a private display, serves the latest
 * frame on the LAN, and loads that image on the Cast receiver.
 */
internal class CastScoreboardMirror(
    private val activity: ComponentActivity,
    private val displayManager: DisplayManager,
    private val contentState: MutableState<(@Composable () -> Unit)?>
) {
    var ignoreDisplayCallbacks: Boolean = false
        private set

    val displayId: Int?
        get() = virtualDisplay?.display?.displayId

    private val mainHandler = Handler(Looper.getMainLooper())
    private val imageBytes = AtomicReference<ByteArray?>(null)

    private var running = false
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var presentation: ScoreboardPresentation? = null
    private var server: SnapshotServer? = null
    private var worker: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var castSession: CastSession? = null
    private var snapshotUrl: String? = null
    private var lastHash = 0
    private var generation = 0
    private var loadInFlight = false
    private var loadAgain = false
    private var clientRetries = 0
    private var encodePosted = false
    private var pendingBitmap: Bitmap? = null
    private var loggedLoad = false

    fun start(session: CastSession) {
        val sessionChanged = castSession?.sessionId != session.sessionId
        castSession = session
        if (running) {
            if (sessionChanged) mainHandler.post { loadOnCast() }
            return
        }
        val host = selectIpv4Host(session.castDevice?.inetAddress, lanCandidates(activity))
        if (host == null) {
            Log.w(TAG, "No LAN address the TV can reach")
            return
        }
        val thread = HandlerThread("ScoreDeckCastEncode")
        thread.start()
        worker = thread
        workerHandler = Handler(thread.looper)
        val http = SnapshotServer { imageBytes.get() }
        server = http
        snapshotUrl = "http://$host:${http.port}$IMAGE_PATH"
        running = true
        Log.i(TAG, "Serving scoreboard at $snapshotUrl")
        try {
            openDisplay()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not render the scoreboard for Cast", error)
            stop()
            return
        }
        scheduleFallbackCapture(1_200L)
        scheduleFallbackCapture(2_500L)
    }

    fun stop() {
        running = false
        castSession = null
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
            Log.w(TAG, "Stopping the cast mirror failed", error)
        } finally {
            ignoreDisplayCallbacks = false
        }
        server?.close()
        server = null
        snapshotUrl = null
        imageBytes.set(null)
        lastHash = 0
        loggedLoad = false
        loadInFlight = false
        loadAgain = false
        clientRetries = 0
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
            mainHandler.post { loadOnCast() }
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

    private fun loadOnCast() {
        if (!running) return
        val session = castSession
        if (session == null || !session.isConnected) return
        if (imageBytes.get() == null) return
        val client = session.remoteMediaClient
        if (client == null) {
            if (clientRetries++ < MAX_CLIENT_RETRIES) {
                mainHandler.postDelayed({ loadOnCast() }, CLIENT_RETRY_MS)
            } else {
                Log.w(TAG, "Cast session has no media client")
            }
            return
        }
        clientRetries = 0
        val url = snapshotUrl ?: return
        if (loadInFlight) {
            loadAgain = true
            return
        }
        loadInFlight = true
        val version = ++generation
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_PHOTO).apply {
            putString(MediaMetadata.KEY_TITLE, "ScoreDeck")
        }
        val media = MediaInfo.Builder("$url?v=$version")
            .setStreamType(MediaInfo.STREAM_TYPE_NONE)
            .setContentType("image/jpeg")
            .setMetadata(metadata)
            .build()
        val request = MediaLoadRequestData.Builder()
            .setMediaInfo(media)
            .setAutoplay(true)
            .build()
        client.load(request).setResultCallback { result ->
            loadInFlight = false
            if (result.status.isSuccess) {
                if (!loggedLoad) {
                    loggedLoad = true
                    Log.i(TAG, "Scoreboard is on the TV")
                }
            } else {
                Log.w(TAG, "TV did not show the scoreboard: ${result.status}")
            }
            if (loadAgain && running) {
                loadAgain = false
                loadOnCast()
            }
        }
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
        const val FRAME_SETTLE_MS = 400L
        const val CLIENT_RETRY_MS = 300L
        const val MAX_CLIENT_RETRIES = 10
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

private fun lanCandidates(context: Context): List<InetAddress> {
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
 * Tiny HTTP server so the Cast receiver can fetch the latest scoreboard JPEG.
 * The receiver cannot see a file on the phone, only a URL on the LAN.
 */
private class SnapshotServer(
    private val currentImage: () -> ByteArray?
) {
    private val socket = ServerSocket()
    private val clients = Executors.newFixedThreadPool(2)
    val port: Int

    init {
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(0))
        port = socket.localPort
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
                    client.close()
                }
            }
        }, "ScoreDeckCastHttp").apply { isDaemon = true }.start()
    }

    fun close() {
        try {
            socket.close()
        } catch (_: Exception) {
        }
        clients.shutdownNow()
    }

    private fun serve(client: Socket) {
        client.use { connection ->
            connection.soTimeout = 4_000
            val head = readHead(connection.getInputStream()) ?: return
            val path = requestPath(head)
            val image = currentImage()
            val response = when {
                path == IMAGE_PATH && image != null ->
                    httpResponse(200, "OK", "image/jpeg", image)
                path == IMAGE_PATH ->
                    httpResponse(503, "Unavailable", "text/plain", "waiting".toByteArray())
                else ->
                    httpResponse(404, "Not Found", "text/plain", "missing".toByteArray())
            }
            connection.getOutputStream().write(response)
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

    private companion object {
        const val IMAGE_PATH = "/scoreboard.jpg"
    }
}
