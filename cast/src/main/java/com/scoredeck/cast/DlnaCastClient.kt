package com.scoredeck.cast

import android.os.Handler
import android.os.Looper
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
    private val frameListener: (Int) -> Unit = { version -> schedulePush(version) }

    @Volatile
    private var targetControlUrl: String? = null
    @Volatile
    private var targetHost: String? = null
    @Volatile
    private var pushInFlight = false
    @Volatile
    private var pendingVersion = 0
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
        running.set(true)
        connected = false
        notifyState(connected = false, connecting = true)
        streamHost.addFrameListener(frameListener)
        if (streamHost.hasFrame) {
            schedulePush(streamHost.currentVersion)
        }
    }

    fun stop() {
        val prevControl = targetControlUrl
        val wasRunning = running.getAndSet(false)
        streamHost.removeFrameListener(frameListener)
        targetControlUrl = null
        targetHost = null
        pendingVersion = 0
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

    private fun schedulePush(version: Int) {
        if (!running.get()) return
        if (pushInFlight) {
            pendingVersion = version
            return
        }
        pushInFlight = true
        executor.execute {
            try {
                pushFrame(version)
            } finally {
                pushInFlight = false
                val next = pendingVersion
                if (next > version && running.get()) {
                    pendingVersion = 0
                    schedulePush(next)
                }
            }
        }
    }

    private fun pushFrame(version: Int) {
        val controlUrl = targetControlUrl ?: return
        val host = targetHost ?: return
        val peer = runCatching { InetAddress.getByName(host) }.getOrNull()
        val imageUrl = streamHost.imageUrl(peer = peer, version = version) ?: return

        var ok = sendSoap(
            controlUrl,
            "SetAVTransportURI",
            buildSetUriEnvelope(imageUrl, richMetadata = true)
        )
        if (!ok && running.get()) {
            ok = sendSoap(
                controlUrl,
                "SetAVTransportURI",
                buildSetUriEnvelope(imageUrl, richMetadata = false)
            )
        }
        if (ok && running.get()) {
            sendSoap(controlUrl, "Play", buildPlayEnvelope())
            if (!connected) {
                connected = true
                Log.i(TAG, "Scoreboard is showing on DLNA TV ($host)")
                notifyState(connected = true, connecting = false)
            }
        } else if (!connected && running.get()) {
            Log.w(TAG, "DLNA TV ($host) rejected SetAVTransportURI")
            running.set(false)
            streamHost.removeFrameListener(frameListener)
            notifyState(connected = false, connecting = false)
        }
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

    internal companion object {
        private const val TAG = "ScoreDeckDlna"
        const val SERVICE_TYPE = "urn:schemas-upnp-org:service:AVTransport:1"

        fun buildSetUriEnvelope(imageUrl: String, richMetadata: Boolean = true): String {
            val escapedUrl = escapeXml(imageUrl)
            val didl = if (richMetadata) {
                val inner = buildString {
                    append("<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" ")
                    append("xmlns:dc=\"http://purl.org/dc/elements/1.1/\" ")
                    append("xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">")
                    append("<item id=\"scoredeck\" parentID=\"0\" restricted=\"1\">")
                    append("<dc:title>ScoreDeck</dc:title>")
                    append("<upnp:class>object.item.imageItem.photo</upnp:class>")
                    append("<res protocolInfo=\"http-get:*:image/jpeg:DLNA.ORG_PN=JPEG_LRG;DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=00D00000000000000000000000000000\">")
                    append(escapedUrl)
                    append("</res>")
                    append("</item>")
                    append("</DIDL-Lite>")
                }
                escapeXml(inner)
            } else {
                ""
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
