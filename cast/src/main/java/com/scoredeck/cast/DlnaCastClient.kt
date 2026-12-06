package com.scoredeck.cast

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pushes live scoreboard JPEG snapshots from [ScoreboardStreamHost] to any DLNA / UPnP
 * MediaRenderer (`urn:schemas-upnp-org:service:AVTransport:1`), such as LG WebOS, Samsung,
 * Sony, Philips, or Kodi — no Google Cast certification required.
 */
internal class DlnaCastClient(
    private val streamHost: ScoreboardStreamHost,
    private val onStateChanged: (connected: Boolean, connecting: Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ScoreDeckDlna").apply { isDaemon = true }
    }
    private val running = AtomicBoolean(false)
    private val pushLock = Any()
    private val frameListener: (Int) -> Unit = { version -> schedulePush(version, force = false) }

    @Volatile
    private var targetControlUrl: String? = null
    @Volatile
    private var targetHost: String? = null
    private var pushInFlight = false
    private var pendingVersion = 0
    private var lastPushedVersion = 0
    private var pushRetries = 0
    private var firstPendingAtMs = 0L
    private var deferredPushRunnable: Runnable? = null
    @Volatile
    private var preferredMetadataMode: DlnaMetadataMode = DlnaMetadataMode.FULL_DLNA
    @Volatile
    private var connected = false

    val isConnected: Boolean
        get() = connected

    fun start(controlUrl: String, host: String) {
        stop()
        if (!streamHost.ensureStarted()) {
            Log.w(TAG, "No LAN address available for DLNA")
            notifyState(connected = false, connecting = false)
            return
        }
        targetControlUrl = controlUrl
        targetHost = host
        preferredMetadataMode = DlnaMetadataMode.FULL_DLNA
        running.set(true)
        connected = false
        notifyState(connected = false, connecting = true)
        streamHost.addFrameListener(frameListener)
        if (streamHost.hasFrame) {
            schedulePush(streamHost.currentVersion, force = true)
        }
    }

    fun stop() {
        val prevControl = targetControlUrl
        val wasRunning = running.getAndSet(false)
        mainHandler.removeCallbacksAndMessages(null)
        streamHost.removeFrameListener(frameListener)
        targetControlUrl = null
        targetHost = null
        synchronized(pushLock) {
            pendingVersion = 0
            lastPushedVersion = 0
            pushRetries = 0
            firstPendingAtMs = 0L
            deferredPushRunnable = null
            pushInFlight = false
        }
        val wasConnected = connected
        connected = false
        if (wasRunning && wasConnected && prevControl != null) {
            executor.execute {
                sendSoap(prevControl, "Stop", buildStopEnvelope())
            }
        }
        if (wasRunning) {
            notifyState(connected = false, connecting = false)
        }
    }

    private fun schedulePush(version: Int, force: Boolean = false) {
        if (!running.get() || version <= 0) return
        val delayMs: Long
        synchronized(pushLock) {
            if (!force && version == lastPushedVersion && !pushInFlight) return
            if (pushInFlight) {
                if (version > pendingVersion || force) {
                    pendingVersion = maxOf(pendingVersion, version)
                }
                return
            }
            val now = SystemClock.uptimeMillis()
            if (firstPendingAtMs == 0L) {
                firstPendingAtMs = now
            }
            delayMs = computePhotoReloadDelayMs(
                hasLoadedInitialFrame = lastPushedVersion > 0,
                force = force,
                elapsedSinceFirstPendingMs = now - firstPendingAtMs,
                settleMs = UPDATE_SETTLE_MS,
                maxWaitMs = MAX_UPDATE_WAIT_MS
            )
            deferredPushRunnable?.let { mainHandler.removeCallbacks(it) }
            deferredPushRunnable = null
            if (delayMs > 0L) {
                pendingVersion = maxOf(pendingVersion, version)
                val task = Runnable {
                    val targetVersion: Int
                    synchronized(pushLock) {
                        deferredPushRunnable = null
                        firstPendingAtMs = 0L
                        targetVersion = maxOf(pendingVersion, streamHost.currentVersion)
                        pendingVersion = 0
                    }
                    if (running.get() && targetVersion > 0) {
                        schedulePush(targetVersion, force = true)
                    }
                }
                deferredPushRunnable = task
                mainHandler.postDelayed(task, delayMs)
                return
            }
            firstPendingAtMs = 0L
            pushInFlight = true
            if (version > lastPushedVersion) {
                pushRetries = 0
            }
        }
        executor.execute {
            val ok = try {
                pushFrame(version)
            } catch (_: Exception) {
                false
            }
            var nextToPush = 0
            var retryDelayMs = -1L
            synchronized(pushLock) {
                pushInFlight = false
                if (ok) {
                    lastPushedVersion = version
                    pushRetries = 0
                }
                val queued = maxOf(pendingVersion, streamHost.currentVersion)
                pendingVersion = 0
                if (running.get()) {
                    if (ok && queued > lastPushedVersion) {
                        nextToPush = queued
                    } else if (!ok && connected) {
                        if (queued > version) {
                            pushRetries = 0
                            nextToPush = queued
                        } else if (pushRetries < MAX_PUSH_RETRIES) {
                            retryDelayMs = RETRY_BASE_MS shl pushRetries
                            pushRetries += 1
                        }
                    }
                }
            }
            if (nextToPush > 0) {
                schedulePush(nextToPush, force = !ok)
            } else if (retryDelayMs >= 0L) {
                mainHandler.postDelayed({
                    val latest = streamHost.currentVersion
                    if (latest > 0) schedulePush(latest, force = true)
                }, retryDelayMs)
            }
        }
    }

    private fun pushFrame(version: Int): Boolean {
        val controlUrl = targetControlUrl ?: return false
        val host = targetHost ?: return false
        val peer = runCatching { InetAddress.getByName(host) }.getOrNull()
        val imageUrl = streamHost.imageUrl(peer = peer, version = version) ?: return false

        val modesToTry = DlnaMetadataMode.fallbackOrder(preferredMetadataMode)
        var ok = false
        for (mode in modesToTry) {
            if (!running.get()) return false
            if (sendSoap(controlUrl, "SetAVTransportURI", buildSetUriEnvelope(imageUrl, mode))) {
                preferredMetadataMode = mode
                ok = true
                break
            }
        }
        if (ok && running.get()) {
            sendSoap(controlUrl, "Play", buildPlayEnvelope())
            if (!connected) {
                connected = true
                Log.i(TAG, "Scoreboard is showing on DLNA TV ($host)")
                notifyState(connected = true, connecting = false)
            }
            return true
        }
        if (!connected && running.get()) {
            Log.w(TAG, "DLNA TV ($host) rejected SetAVTransportURI")
            running.set(false)
            streamHost.removeFrameListener(frameListener)
            notifyState(connected = false, connecting = false)
        }
        return false
    }

    private fun sendSoap(controlUrl: String, action: String, body: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val bytes = body.toByteArray(Charsets.UTF_8)
            conn = (URL(controlUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 3_000
                readTimeout = 3_000
                setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
                setRequestProperty("SOAPACTION", "\"$SERVICE_TYPE#$action\"")
                setFixedLengthStreamingMode(bytes.size)
            }
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            code in 200..299
        } catch (error: Exception) {
            Log.w(TAG, "DLNA SOAP $action failed", error)
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun notifyState(connected: Boolean, connecting: Boolean) {
        mainHandler.post { onStateChanged(connected, connecting) }
    }

    internal enum class DlnaMetadataMode {
        FULL_DLNA,
        SIMPLE_DIDL,
        EMPTY;

        companion object {
            fun fallbackOrder(preferred: DlnaMetadataMode): List<DlnaMetadataMode> = when (preferred) {
                FULL_DLNA -> listOf(FULL_DLNA, SIMPLE_DIDL, EMPTY)
                SIMPLE_DIDL -> listOf(SIMPLE_DIDL, EMPTY, FULL_DLNA)
                EMPTY -> listOf(EMPTY, SIMPLE_DIDL)
            }
        }
    }

    internal companion object {
        private const val TAG = "ScoreDeckDlna"
        private const val RETRY_BASE_MS = 600L
        private const val MAX_PUSH_RETRIES = 3
        private const val UPDATE_SETTLE_MS = 650L
        private const val MAX_UPDATE_WAIT_MS = 1_800L
        const val SERVICE_TYPE = "urn:schemas-upnp-org:service:AVTransport:1"

        fun buildSetUriEnvelope(
            imageUrl: String,
            richMetadata: Boolean = true
        ): String = buildSetUriEnvelope(
            imageUrl = imageUrl,
            metadataMode = if (richMetadata) DlnaMetadataMode.FULL_DLNA else DlnaMetadataMode.EMPTY
        )

        fun buildSetUriEnvelope(
            imageUrl: String,
            metadataMode: DlnaMetadataMode
        ): String {
            val escapedUrl = escapeXml(imageUrl)
            val didl = when (metadataMode) {
                DlnaMetadataMode.FULL_DLNA -> buildDidlXml(
                    escapedUrl = escapedUrl,
                    protocolInfo = "http-get:*:image/jpeg:DLNA.ORG_PN=JPEG_LRG;DLNA.ORG_OP=00;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=00D00000000000000000000000000000"
                )

                DlnaMetadataMode.SIMPLE_DIDL -> buildDidlXml(
                    escapedUrl = escapedUrl,
                    protocolInfo = "http-get:*:image/jpeg:*"
                )

                DlnaMetadataMode.EMPTY -> ""
            }
            return """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body>
                    <u:SetAVTransportURI xmlns:u="$SERVICE_TYPE">
                      <InstanceID>0</InstanceID>
                      <CurrentURI>$escapedUrl</CurrentURI>
                      <CurrentURIMetaData>$didl</CurrentURIMetaData>
                    </u:SetAVTransportURI>
                  </s:Body>
                </s:Envelope>
            """.trimIndent()
        }

        private fun buildDidlXml(escapedUrl: String, protocolInfo: String): String {
            val inner = buildString {
                append("<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" ")
                append("xmlns:dc=\"http://purl.org/dc/elements/1.1/\" ")
                append("xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">")
                append("<item id=\"scoredeck\" parentID=\"0\" restricted=\"1\">")
                append("<dc:title>ScoreDeck</dc:title>")
                append("<upnp:class>object.item.imageItem.photo</upnp:class>")
                append("<res protocolInfo=\"").append(protocolInfo).append("\">")
                append(escapedUrl)
                append("</res>")
                append("</item>")
                append("</DIDL-Lite>")
            }
            return escapeXml(inner)
        }

        fun buildPlayEnvelope(): String = """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
              <s:Body>
                <u:Play xmlns:u="$SERVICE_TYPE">
                  <InstanceID>0</InstanceID>
                  <Speed>1</Speed>
                </u:Play>
              </s:Body>
            </s:Envelope>
        """.trimIndent()

        fun buildStopEnvelope(): String = """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
              <s:Body>
                <u:Stop xmlns:u="$SERVICE_TYPE">
                  <InstanceID>0</InstanceID>
                </u:Stop>
              </s:Body>
            </s:Envelope>
        """.trimIndent()

        private fun escapeXml(input: String): String = buildString(input.length) {
            for (ch in input) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> append(ch)
                }
            }
        }
    }
}
