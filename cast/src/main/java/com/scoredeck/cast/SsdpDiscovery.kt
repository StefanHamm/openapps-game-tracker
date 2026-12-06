package com.scoredeck.cast

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal data class NetworkTvDevice(
    val id: String,
    val name: String,
    val host: String,
    val transport: CastTransport,
    val dlnaControlUrl: String? = null,
    val locationUrl: String? = null
)

internal data class SsdpResponse(
    val location: String,
    val st: String,
    val usn: String,
    val server: String,
    val sourceHost: String
)

internal data class UpnpDeviceDescription(
    val friendlyName: String?,
    val manufacturer: String?,
    val modelName: String?,
    val modelDescription: String?,
    val udn: String?,
    val avTransportControlUrl: String?,
    val connectionManagerControlUrl: String? = null
)

internal data class SamsungApiInfo(
    val name: String?,
    val id: String?,
    val os: String?,
    val tokenAuthSupport: Boolean = false
)

/**
 * Discovers DLNA / UPnP MediaRenderers (AVTransport:1), LG WebOS Smart TVs
 * (webos-second-screen:1), and Samsung Tizen Smart TVs (RemoteControlReceiver:1 / DIAL)
 * on the local Wi-Fi using SSDP M-SEARCH.
 */
internal class SsdpDiscovery(
    private val context: Context,
    private val onDevicesChanged: (List<NetworkTvDevice>) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scanning = AtomicBoolean(false)
    private val devicesByKey = ConcurrentHashMap<String, NetworkTvDevice>()
    private val seenLocations = ConcurrentHashMap.newKeySet<String>()
    private var executor: ExecutorService? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun currentDevices(): List<NetworkTvDevice> =
        devicesByKey.values.sortedBy { it.name.lowercase() }

    fun startScan() {
        if (!scanning.compareAndSet(false, true)) return
        seenLocations.clear()
        acquireMulticastLock()
        val pool = Executors.newFixedThreadPool(3)
        executor = pool
        pool.execute { runSearchLoop(pool) }
    }

    fun stopScan() {
        if (!scanning.compareAndSet(true, false)) return
        executor?.shutdownNow()
        executor = null
        releaseMulticastLock()
    }

    private fun runSearchLoop(pool: ExecutorService) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(0))
                soTimeout = 700
            }
            val group = InetAddress.getByName(SSDP_HOST)
            val targets = listOf(
                ST_LG_WEBOS,
                ST_SAMSUNG_TIZEN,
                ST_AV_TRANSPORT,
                ST_MEDIA_RENDERER,
                ST_DIAL
            )
            // Send two bursts spaced 450ms apart for UDP reliability
            for (burst in 0 until 2) {
                if (!scanning.get()) return
                for (st in targets) {
                    val payload = buildMSearch(st).toByteArray(Charsets.US_ASCII)
                    runCatching {
                        socket.send(DatagramPacket(payload, payload.size, group, SSDP_PORT))
                    }
                }
                val deadline = System.currentTimeMillis() + if (burst == 0) 450L else 3_500L
                val buf = ByteArray(4096)
                while (scanning.get() && System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (_: Exception) {
                        break
                    }
                    val raw = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                    val parsed = parseSsdpResponse(raw, packet.address?.hostAddress.orEmpty())
                        ?: continue
                    if (seenLocations.add("${parsed.location}|${parsed.st}")) {
                        pool.execute { resolveDevice(parsed) }
                    }
                }
            }
        } catch (error: Exception) {
            if (scanning.get()) {
                Log.w(TAG, "SSDP scan failed", error)
            }
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun resolveDevice(response: SsdpResponse) {
        val xml = fetchText(response.location)
        val desc = if (xml != null) parseUpnpDescription(xml, response.location) else null
        val host = extractHost(response.location) ?: response.sourceHost
        if (host.isBlank()) return

        val isWebOs = isLgWebOs(response, desc)
        val samsungInfo = if (!isWebOs && isSamsungTizenCandidate(response, desc)) {
            fetchSamsungApiInfo(host)
        } else {
            null
        }
        val isSamsungTizen = samsungInfo != null && isSamsungTizenApiInfo(samsungInfo)
        val dlnaUrl = desc?.avTransportControlUrl
        if (!isWebOs && !isSamsungTizen && dlnaUrl == null) return
        if (!isWebOs && !isSamsungTizen) {
            val sinkProtocols = desc?.connectionManagerControlUrl?.let(::fetchSinkProtocols)
            if (!supportsImagePlayback(sinkProtocols, desc)) return
        }

        val friendlyName = samsungInfo?.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: desc?.friendlyName?.trim()?.takeIf { it.isNotEmpty() }
            ?: desc?.modelName?.trim()?.takeIf { it.isNotEmpty() }
            ?: when {
                isWebOs -> "LG WebOS TV ($host)"
                isSamsungTizen -> "Samsung TV ($host)"
                else -> "TV ($host)"
            }

        // Deduplicate by UPnP UDN (or IP fallback) so the same TV advertising both a native
        // brand protocol and DLNA—or reachable on multiple interfaces—appears once, preferring
        // LG WebOS / Samsung Tizen while preserving DLNA for automatic fallback.
        val udnKey = (desc?.udn ?: samsungInfo?.id)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val key = udnKey ?: host
        val existing = devicesByKey[key]
            ?: if (udnKey != null) devicesByKey.remove(host) else null
        val merged = when {
            isWebOs -> NetworkTvDevice(
                id = "lgwebos:$host",
                name = friendlyName,
                host = host,
                transport = CastTransport.LG_WEBOS,
                dlnaControlUrl = dlnaUrl ?: existing?.dlnaControlUrl,
                locationUrl = response.location
            )

            existing != null && existing.transport == CastTransport.LG_WEBOS -> existing.copy(
                dlnaControlUrl = dlnaUrl ?: existing.dlnaControlUrl
            )

            isSamsungTizen -> NetworkTvDevice(
                id = "samsungtizen:$host",
                name = friendlyName,
                host = host,
                transport = CastTransport.SAMSUNG_TIZEN,
                dlnaControlUrl = dlnaUrl ?: existing?.dlnaControlUrl,
                locationUrl = response.location
            )

            existing != null && existing.transport == CastTransport.SAMSUNG_TIZEN -> existing.copy(
                dlnaControlUrl = dlnaUrl ?: existing.dlnaControlUrl
            )

            else -> NetworkTvDevice(
                id = "dlna:$host",
                name = friendlyName,
                host = host,
                transport = CastTransport.DLNA,
                dlnaControlUrl = dlnaUrl,
                locationUrl = response.location
            )
        }
        if (existing != merged) {
            devicesByKey[key] = merged
            val snapshot = currentDevices()
            mainHandler.post { onDevicesChanged(snapshot) }
        }
    }

    private fun fetchSamsungApiInfo(host: String): SamsungApiInfo? {
        val body = fetchText("http://$host:${SamsungTizenCastClient.PORT_WS}/api/v2/", timeoutMs = 1_500)
            ?: return null
        return parseSamsungApiInfo(body)
    }

    private fun fetchText(location: String, timeoutMs: Int = 2_500): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(location).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
            }
            if (conn.responseCode !in 200..299) return null
            BufferedInputStream(conn.inputStream).use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchSinkProtocols(connectionManagerUrl: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val payload = GET_PROTOCOL_INFO_ENVELOPE.toByteArray(Charsets.UTF_8)
            conn = (URL(connectionManagerUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2_000
                readTimeout = 2_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
                setRequestProperty(
                    "SOAPACTION",
                    "\"urn:schemas-upnp-org:service:ConnectionManager:1#GetProtocolInfo\""
                )
            }
            conn.outputStream.use { it.write(payload) }
            if (conn.responseCode !in 200..299) return null
            val body = BufferedInputStream(conn.inputStream).use { it.readBytes().toString(Charsets.UTF_8) }
            extractXmlTag(body, "Sink")
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun acquireMulticastLock() {
        runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return
            val lock = wifi.createMulticastLock("ScoreDeckSsdp").apply {
                setReferenceCounted(false)
                acquire()
            }
            multicastLock = lock
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            multicastLock?.let { if (it.isHeld) it.release() }
        }
        multicastLock = null
    }

    internal companion object {
        private const val TAG = "ScoreDeckSsdp"
        const val SSDP_HOST = "239.255.255.250"
        const val SSDP_PORT = 1900
        const val ST_AV_TRANSPORT = "urn:schemas-upnp-org:service:AVTransport:1"
        const val ST_MEDIA_RENDERER = "urn:schemas-upnp-org:device:MediaRenderer:1"
        const val ST_LG_WEBOS = "urn:lge-com:service:webos-second-screen:1"
        const val ST_SAMSUNG_TIZEN = "urn:samsung.com:device:RemoteControlReceiver:1"
        const val ST_DIAL = "urn:dial-multiscreen-org:service:dial:1"

        fun buildMSearch(st: String): String = buildString {
            append("M-SEARCH * HTTP/1.1\r\n")
            append("HOST: 239.255.255.250:1900\r\n")
            append("MAN: \"ssdp:discover\"\r\n")
            append("MX: 2\r\n")
            append("ST: ").append(st).append("\r\n")
            append("\r\n")
        }

        fun parseSsdpResponse(raw: String, sourceHost: String): SsdpResponse? {
            val headers = mutableMapOf<String, String>()
            raw.lineSequence().drop(1).forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val name = line.substring(0, idx).trim().lowercase()
                    val value = line.substring(idx + 1).trim()
                    headers[name] = value
                }
            }
            val location = headers["location"]?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: return null
            return SsdpResponse(
                location = location,
                st = headers["st"].orEmpty(),
                usn = headers["usn"].orEmpty(),
                server = headers["server"].orEmpty(),
                sourceHost = sourceHost
            )
        }

        fun parseUpnpDescription(xml: String, baseLocation: String): UpnpDeviceDescription {
            val friendlyName = extractXmlTag(xml, "friendlyName")
            val manufacturer = extractXmlTag(xml, "manufacturer")
            val modelName = extractXmlTag(xml, "modelName")
            val modelDescription = extractXmlTag(xml, "modelDescription")
            val udn = extractXmlTag(xml, "UDN")

            val controlUrl = extractServiceControlUrl(xml, "AVTransport")?.let { relative ->
                resolveRelativeUrl(baseLocation, relative)
            }
            val connectionManagerUrl = extractServiceControlUrl(xml, "ConnectionManager")?.let { relative ->
                resolveRelativeUrl(baseLocation, relative)
            }

            return UpnpDeviceDescription(
                friendlyName = friendlyName,
                manufacturer = manufacturer,
                modelName = modelName,
                modelDescription = modelDescription,
                udn = udn,
                avTransportControlUrl = controlUrl,
                connectionManagerControlUrl = connectionManagerUrl
            )
        }

        fun supportsImagePlayback(
            sinkProtocols: String?,
            desc: UpnpDeviceDescription?
        ): Boolean {
            val sink = sinkProtocols?.trim().orEmpty()
            if (sink.isNotEmpty()) {
                val lower = sink.lowercase()
                return lower.contains("image/jpeg") ||
                    lower.contains("image/*") ||
                    lower.contains(":image/") ||
                    lower.contains("http-get:*:*:*")
            }
            return !isLikelyAudioOnlyUpnpDevice(desc)
        }

        internal fun isLikelyAudioOnlyUpnpDevice(desc: UpnpDeviceDescription?): Boolean {
            if (desc == null) return false
            val combined = listOfNotNull(
                desc.friendlyName,
                desc.manufacturer,
                desc.modelName,
                desc.modelDescription
            ).joinToString(" ").lowercase()
            if (combined.isBlank()) return false
            val hasVisualHint = VISUAL_DEVICE_KEYWORDS.any { combined.contains(it) }
            if (hasVisualHint) return false
            return AUDIO_ONLY_DEVICE_KEYWORDS.any { combined.contains(it) }
        }

        fun isLgWebOs(response: SsdpResponse, desc: UpnpDeviceDescription?): Boolean {
            if (response.st.contains("webos-second-screen", ignoreCase = true)) return true
            if (response.usn.contains("webos-second-screen", ignoreCase = true)) return true
            if (response.server.contains("WebOS", ignoreCase = true)) return true
            val mfg = desc?.manufacturer.orEmpty()
            val model = "${desc?.modelName.orEmpty()} ${desc?.modelDescription.orEmpty()}"
            return mfg.contains("LG", ignoreCase = true) && model.contains("webOS", ignoreCase = true)
        }

        fun isSamsungTizenCandidate(response: SsdpResponse, desc: UpnpDeviceDescription?): Boolean {
            if (response.st.contains("samsung.com:device:RemoteControlReceiver", ignoreCase = true)) return true
            if (response.usn.contains("samsung.com", ignoreCase = true)) return true
            if (response.server.contains("Tizen", ignoreCase = true)) return true
            if (response.server.contains("Samsung", ignoreCase = true)) return true
            val mfg = desc?.manufacturer.orEmpty()
            if (mfg.contains("Samsung", ignoreCase = true)) {
                return !isLikelyAudioOnlyUpnpDevice(desc)
            }
            return false
        }

        fun parseSamsungApiInfo(json: String): SamsungApiInfo? {
            val root = runCatching { Json.parseToJsonElement(json) as? JsonObject }.getOrNull()
                ?: return null
            val device = root["device"] as? JsonObject
            val rawName = device?.get("name")?.jsonPrimitive?.contentOrNull
                ?: root["name"]?.jsonPrimitive?.contentOrNull
            val cleanedName = rawName?.trim()?.removePrefix("[TV]")?.trim()?.takeIf { it.isNotEmpty() }
            val id = device?.get("duid")?.jsonPrimitive?.contentOrNull
                ?: device?.get("id")?.jsonPrimitive?.contentOrNull
                ?: root["id"]?.jsonPrimitive?.contentOrNull
            val os = device?.get("OS")?.jsonPrimitive?.contentOrNull
            val tokenSupport = device?.get("TokenAuthSupport")?.jsonPrimitive?.contentOrNull
                ?.equals("true", ignoreCase = true) == true
            if (cleanedName == null && os == null && id == null) return null
            return SamsungApiInfo(
                name = cleanedName,
                id = id,
                os = os,
                tokenAuthSupport = tokenSupport
            )
        }

        fun isSamsungTizenApiInfo(info: SamsungApiInfo): Boolean {
            val os = info.os?.trim().orEmpty()
            if (os.contains("tizen", ignoreCase = true)) return true
            return info.tokenAuthSupport || (!info.name.isNullOrBlank() && !info.id.isNullOrBlank())
        }

        internal fun resolveRelativeUrl(baseLocation: String, relativeOrAbsolute: String): String? {
            val trimmed = relativeOrAbsolute.trim()
            if (trimmed.isEmpty()) return null
            return runCatching {
                URI(baseLocation).resolve(trimmed).toString()
            }.getOrNull()
        }

        private fun extractHost(url: String): String? = runCatching { URI(url).host }.getOrNull()

        private fun extractXmlTag(xml: String, tag: String): String? {
            val regex = Regex("<(?:[\\w-]+:)?$tag(?:\\s[^>]*)?>([\\s\\S]*?)</(?:[\\w-]+:)?$tag>", RegexOption.IGNORE_CASE)
            return regex.find(xml)?.groupValues?.getOrNull(1)?.let(::unescapeXml)?.trim()
        }

        private fun extractServiceControlUrl(xml: String, serviceName: String): String? {
            val serviceRegex = Regex("<(?:[\\w-]+:)?service(?:\\s[^>]*)?>([\\s\\S]*?)</(?:[\\w-]+:)?service>", RegexOption.IGNORE_CASE)
            for (match in serviceRegex.findAll(xml)) {
                val block = match.groupValues[1]
                val type = extractXmlTag(block, "serviceType") ?: continue
                if (type.contains(serviceName, ignoreCase = true)) {
                    extractXmlTag(block, "controlURL")?.let { return it }
                }
            }
            return null
        }

        private val VISUAL_DEVICE_KEYWORDS = listOf(
            "tv", "television", "display", "monitor", "projector", "bravia", "webos", "tizen", "qled", "oled"
        )

        private val AUDIO_ONLY_DEVICE_KEYWORDS = listOf(
            "speaker", "soundbar", "sonos", "homepod", "heos", "musiccast", "subwoofer",
            "audio renderer", "audio player", "av receiver", "lautsprecher"
        )

        private const val GET_PROTOCOL_INFO_ENVELOPE =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
                "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
                "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">" +
                "<s:Body>" +
                "<u:GetProtocolInfo xmlns:u=\"urn:schemas-upnp-org:service:ConnectionManager:1\"/>" +
                "</s:Body>" +
                "</s:Envelope>"

        private fun unescapeXml(value: String): String = value
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
    }
}
