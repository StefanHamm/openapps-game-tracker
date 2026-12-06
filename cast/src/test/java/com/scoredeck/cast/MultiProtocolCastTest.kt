package com.scoredeck.cast

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiProtocolCastTest {

    @Test
    fun ssdpMSearch_containsExpectedHeaders() {
        val packet = SsdpDiscovery.buildMSearch(SsdpDiscovery.ST_LG_WEBOS)
        assertTrue(packet.startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(packet.contains("HOST: 239.255.255.250:1900\r\n"))
        assertTrue(packet.contains("ST: urn:lge-com:service:webos-second-screen:1\r\n"))
        assertTrue(packet.endsWith("\r\n\r\n"))
    }

    @Test
    fun parseSsdpResponse_extractsLocationAndHeaders() {
        val raw = """
            HTTP/1.1 200 OK
            CACHE-CONTROL: max-age=1800
            LOCATION: http://192.168.178.161:1901/desc.xml
            SERVER: Linux/6.12 UPnP/1.0 LGE WebOS TV LGE_DLNA_SDK/1.6.0
            ST: urn:schemas-upnp-org:service:AVTransport:1
            USN: uuid:1234::urn:schemas-upnp-org:service:AVTransport:1

        """.trimIndent()
        val parsed = SsdpDiscovery.parseSsdpResponse(raw, "192.168.178.161")
        assertNotNull(parsed)
        assertEquals("http://192.168.178.161:1901/desc.xml", parsed!!.location)
        assertEquals("urn:schemas-upnp-org:service:AVTransport:1", parsed.st)
        assertTrue(SsdpDiscovery.isLgWebOs(parsed, null))
    }

    @Test
    fun parseUpnpDescription_resolvesFriendlyNameAndAvTransportControlUrl() {
        val xml = """
            <?xml version="1.0"?>
            <root xmlns="urn:schemas-upnp-org:device-1-0">
              <device>
                <friendlyName>Living Room &amp; TV</friendlyName>
                <manufacturer>Samsung Electronics</manufacturer>
                <modelName>QLED 65</modelName>
                <UDN>uuid:abc-123</UDN>
                <serviceList>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
                    <controlURL>/upnp/control/RenderingControl1</controlURL>
                  </service>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                    <controlURL>/upnp/control/AVTransport1</controlURL>
                  </service>
                </serviceList>
              </device>
            </root>
        """.trimIndent()

        val desc = SsdpDiscovery.parseUpnpDescription(xml, "http://192.168.1.50:9197/dmr")
        assertEquals("Living Room & TV", desc.friendlyName)
        assertEquals("Samsung Electronics", desc.manufacturer)
        assertEquals("http://192.168.1.50:9197/upnp/control/AVTransport1", desc.avTransportControlUrl)
        val nonLgResponse = SsdpResponse(
            location = "http://192.168.1.50:9197/dmr",
            st = SsdpDiscovery.ST_AV_TRANSPORT,
            usn = "uuid:abc-123",
            server = "SHP, UPnP/1.0, Samsung",
            sourceHost = "192.168.1.50"
        )
        assertFalse(SsdpDiscovery.isLgWebOs(nonLgResponse, desc))
    }

    @Test
    fun dlnaEnvelopes_escapeUrlsAndIncludeDidlPhotoClass() {
        val setUri = DlnaCastClient.buildSetUriEnvelope(
            imageUrl = "http://192.168.178.104:55555/scoreboard.jpg?v=4&a=1",
            richMetadata = true
        )
        assertTrue(setUri.contains("u:SetAVTransportURI"))
        assertTrue(setUri.contains("<CurrentURI>http://192.168.178.104:55555/scoreboard.jpg?v=4&amp;a=1</CurrentURI>"))
        assertTrue(setUri.contains("object.item.imageItem.photo"))

        val fallback = DlnaCastClient.buildSetUriEnvelope(
            imageUrl = "http://192.168.178.104:55555/scoreboard.jpg?v=4",
            richMetadata = false
        )
        assertTrue(fallback.contains("<CurrentURIMetaData></CurrentURIMetaData>"))
        assertTrue(DlnaCastClient.buildPlayEnvelope().contains("<Speed>1</Speed>"))
        assertTrue(DlnaCastClient.buildStopEnvelope().contains("u:Stop"))
    }

    @Test
    fun lgWebOsMessages_formatValidSsapJson() {
        val registerWithoutKey = LgWebOsCastClient.buildRegisterMessage(null)
        assertTrue(registerWithoutKey.contains("\"type\":\"register\""))
        assertTrue(registerWithoutKey.contains("\"pairingType\":\"PROMPT\""))
        assertFalse(registerWithoutKey.contains("client-key"))

        val registerWithKey = LgWebOsCastClient.buildRegisterMessage("abc123")
        assertTrue(registerWithKey.contains("\"client-key\":\"abc123\""))

        val launch = LgWebOsCastClient.buildLaunchUrlMessage("http://192.168.178.104:51234")
        assertTrue(launch.contains("\"uri\":\"ssap://system.launcher/open\""))
        assertTrue(launch.contains("\"target\":\"http://192.168.178.104:51234\""))

        val close = LgWebOsCastClient.buildCloseAppMessage("com.webos.app.browser", "sess-9")
        assertTrue(close.contains("\"uri\":\"ssap://system.launcher/close\""))
        assertTrue(close.contains("\"id\":\"com.webos.app.browser\""))
        assertTrue(close.contains("\"sessionId\":\"sess-9\""))
    }

    @Test
    fun qrCode_formatBitsAndReedSolomonMatchIso18004Vectors() {
        // ISO/IEC 18004: EC Level L (01), Mask 0 (000) -> 0x77C4
        assertEquals(0x77C4, QrCodeMatrix.formatBits(ecLevelBits = 0b01, mask = 0))

        // Standard QR Version 1-M "HELLO WORLD" RS example check:
        // Data (16 bytes) -> 10 EC bytes in GF(256)
        val data = intArrayOf(32, 91, 11, 120, 209, 114, 220, 77, 67, 64, 236, 17, 236, 17, 236, 17)
        val expectedEc = intArrayOf(196, 35, 39, 119, 235, 215, 231, 226, 93, 23)
        assertArrayEquals(expectedEc, QrCodeMatrix.reedSolomonRemainder(data, 10))
    }

    @Test
    fun qrCode_encodesLanUrlWithFinderAndTimingPatterns() {
        val qr = QrCodeMatrix.encode("http://192.168.178.104:54321")
        assertNotNull(qr)
        // 28 bytes fits Version 2 (25x25)
        assertEquals(25, qr!!.size)

        // Top-left finder center and outer ring are dark; inner ring is light
        assertTrue(qr[0, 0])
        assertTrue(qr[3, 3])
        assertFalse(qr[1, 1])
        assertFalse(qr[7, 0])

        // Top-right and bottom-left finders
        assertTrue(qr[qr.size - 4, 3])
        assertTrue(qr[3, qr.size - 4])

        // Dark module at (8, size - 8)
        assertTrue(qr[8, qr.size - 8])

        // Oversized payload returns null gracefully
        assertNull(QrCodeMatrix.encode("x".repeat(200)))
    }

    @Test
    fun viewerHtml_andSseHeaders_containLiveUpdateHooks() {
        val html = scoreboardViewerHtml()
        assertTrue(html.contains("EventSource('/events')"))
        assertTrue(html.contains("/scoreboard.jpg?v="))
        assertTrue(html.contains("/version?t="))
        // Double-buffered swap & self-healing recovery hooks
        assertTrue(html.contains("id=\"frameA\""))
        assertTrue(html.contains("id=\"frameB\""))
        assertTrue(html.contains("back.decode"))
        assertTrue(html.contains("scheduleRetry"))
        assertTrue(html.contains("parseToken"))

        val sse = sseResponseHeaders().decodeToString()
        assertTrue(sse.contains("Content-Type: text/event-stream"))
        assertTrue(sse.contains("Access-Control-Allow-Origin: *"))
    }

    @Test
    fun googleCastRouteClassification_detectsGmsCastRoutesWithoutMergedSelectorMatch() {
        // Cast route with CastDevice in extras even when CC1AD845 wasn't matched
        assertTrue(
            isGoogleCastRouteMetadata(
                matchesCastSelector = false,
                hasCastDeviceExtra = true,
                categories = listOf("android.media.intent.category.LIVE_VIDEO"),
                routeId = "route-1",
                providerPackageName = "android"
            )
        )

        // Cast route exposing GMS Cast category prefix
        assertTrue(
            isGoogleCastRouteMetadata(
                matchesCastSelector = false,
                hasCastDeviceExtra = false,
                categories = listOf("com.google.android.gms.cast.CATEGORY_CAST"),
                routeId = "route-2",
                providerPackageName = "android"
            )
        )

        // Cast route published by GMS CastMediaRouteProviderService
        assertTrue(
            isGoogleCastRouteMetadata(
                matchesCastSelector = false,
                hasCastDeviceExtra = false,
                categories = listOf("android.media.intent.category.LIVE_VIDEO"),
                routeId = "com.google.android.gms/.cast.media.CastMediaRouteProviderService:abc123",
                providerPackageName = "com.google.android.gms"
            )
        )

        // True Miracast / system Wireless Display route stays PRESENTATION
        assertFalse(
            isGoogleCastRouteMetadata(
                matchesCastSelector = false,
                hasCastDeviceExtra = false,
                categories = listOf("android.media.intent.category.LIVE_VIDEO"),
                routeId = "android/.SystemMediaRouteProvider:wfd:1",
                providerPackageName = "android"
            )
        )
    }

    @Test
    fun visualCastRouteFilter_excludesAudioOnlySpeakersAndGroups() {
        // Audio-only Google Cast speaker (e.g. Nest Audio / Google Home) lacks VIDEO_OUT
        assertFalse(
            isVisualCastRoute(
                isEnabled = true,
                isDefault = false,
                isBluetooth = false,
                name = "Dining room speaker",
                deviceType = 2, // DEVICE_TYPE_SPEAKER
                matchesSelector = true,
                isGoogleCastRoute = true,
                hasCastDevice = true,
                hasVideoOutCapability = false,
                isMultizoneAudioGroup = false,
                hasPresentationDisplay = false
            )
        )

        // Google Cast speaker group (audio-only multizone group)
        assertFalse(
            isVisualCastRoute(
                isEnabled = true,
                isDefault = false,
                isBluetooth = false,
                name = "Home group",
                deviceType = 0,
                matchesSelector = true,
                isGoogleCastRoute = true,
                hasCastDevice = true,
                hasVideoOutCapability = true,
                isMultizoneAudioGroup = true,
                hasPresentationDisplay = false
            )
        )

        // Non-Cast speaker route
        assertFalse(
            isVisualCastRoute(
                isEnabled = true,
                isDefault = false,
                isBluetooth = false,
                name = "Dining room speaker",
                deviceType = 2, // DEVICE_TYPE_SPEAKER
                matchesSelector = true,
                isGoogleCastRoute = false,
                hasCastDevice = false,
                hasVideoOutCapability = false,
                isMultizoneAudioGroup = false,
                hasPresentationDisplay = false
            )
        )

        // Chromecast / Google TV with VIDEO_OUT capability is allowed
        assertTrue(
            isVisualCastRoute(
                isEnabled = true,
                isDefault = false,
                isBluetooth = false,
                name = "Living Room TV",
                deviceType = 1, // DEVICE_TYPE_TV
                matchesSelector = true,
                isGoogleCastRoute = true,
                hasCastDevice = true,
                hasVideoOutCapability = true,
                isMultizoneAudioGroup = false,
                hasPresentationDisplay = false
            )
        )
    }

    @Test
    fun ssdpImageSupport_excludesAudioOnlyDlnaSpeakers() {
        val audioSink = "http-get:*:audio/mpeg:*,http-get:*:audio/flac:*,http-get:*:audio/mp4:*"
        val tvSink = "http-get:*:video/mp4:*,http-get:*:image/jpeg:DLNA.ORG_PN=JPEG_LRG"

        val speakerDesc = UpnpDeviceDescription(
            friendlyName = "Dining room speaker",
            manufacturer = "Sonos, Inc.",
            modelName = "Sonos Era 100",
            modelDescription = "Wireless Speaker",
            udn = "uuid:spk-1",
            avTransportControlUrl = "http://192.168.1.20:1400/MediaRenderer/AVTransport/Control"
        )
        val tvDesc = UpnpDeviceDescription(
            friendlyName = "Living Room TV",
            manufacturer = "Samsung",
            modelName = "QLED 65",
            modelDescription = "Samsung TV DMR",
            udn = "uuid:tv-1",
            avTransportControlUrl = "http://192.168.1.30:9197/upnp/control/AVTransport1"
        )

        assertFalse(SsdpDiscovery.supportsImagePlayback(audioSink, tvDesc))
        assertTrue(SsdpDiscovery.supportsImagePlayback(tvSink, speakerDesc))
        assertFalse(SsdpDiscovery.supportsImagePlayback(null, speakerDesc))
        assertTrue(SsdpDiscovery.supportsImagePlayback(null, tvDesc))
    }

    @Test
    fun groupDisplaysByTv_mergesSameTvAcrossProtocolsByHostOrName() {
        val displays = listOf(
            ExternalDisplayInfo(
                id = "dlna:192.168.178.50",
                name = "Living Room TV (DLNA)",
                transport = CastTransport.DLNA,
                hostAddress = "192.168.178.50"
            ),
            ExternalDisplayInfo(
                id = "route:cast-1",
                name = "Living Room TV",
                transport = CastTransport.GOOGLE_CAST,
                hostAddress = "192.168.178.50"
            ),
            ExternalDisplayInfo(
                id = "route:wfd-1",
                name = "Bedroom LG",
                transport = CastTransport.PRESENTATION
            ),
            ExternalDisplayInfo(
                id = "lgwebos:192.168.178.60",
                name = "  bedroom   lg ",
                transport = CastTransport.LG_WEBOS,
                hostAddress = "192.168.178.60"
            ),
            ExternalDisplayInfo(
                id = "route:cast-2",
                name = "Office TV",
                transport = CastTransport.GOOGLE_CAST,
                hostAddress = "192.168.178.70"
            )
        )

        val groups = groupDisplaysByTv(displays)
        assertEquals(3, groups.size)

        // Merged by IP even with different friendly names; sorted GOOGLE_CAST before DLNA
        assertEquals(listOf(CastTransport.GOOGLE_CAST, CastTransport.DLNA), groups[0].options.map { it.transport })
        assertEquals("Living Room TV", groups[0].name)

        // Merged by normalized name when Presentation has no IP; sorted LG_WEBOS before PRESENTATION
        assertEquals(listOf(CastTransport.LG_WEBOS, CastTransport.PRESENTATION), groups[1].options.map { it.transport })

        // Single-transport TV stays a single option
        assertEquals(1, groups[2].options.size)
        assertEquals("Office TV", groups[2].name)
    }

    @Test
    fun samsungTizenMessagesAndEventParsing_workForPairingAndBrowserLaunch() {
        val pathNoToken = SamsungTizenCastClient.buildWebSocketPath("ScoreDeck", null)
        assertTrue(pathNoToken.startsWith("/api/v2/channels/samsung.remote.control?name="))
        assertFalse(pathNoToken.contains("token="))

        val pathWithToken = SamsungTizenCastClient.buildWebSocketPath("ScoreDeck", "98765432")
        assertTrue(pathWithToken.contains("&token=98765432"))

        val launch = SamsungTizenCastClient.buildLaunchBrowserMessage("http://192.168.1.40:8484")
        assertTrue(launch.contains("\"event\":\"ed.apps.launch\""))
        assertTrue(launch.contains("\"appId\":\"org.tizen.browser\""))
        assertTrue(launch.contains("\"action_type\":\"NATIVE_LAUNCH\""))
        assertTrue(launch.contains("\"metaTag\":\"http://192.168.1.40:8484\""))

        val connected = SamsungTizenCastClient.parseChannelEvent(
            """{"event":"ms.channel.connect","data":{"id":"abc","token":"12345678"}}"""
        )
        assertEquals(SamsungTizenCastClient.ChannelEventType.CONNECTED, connected?.type)
        assertEquals("12345678", connected?.token)

        val unauthorized = SamsungTizenCastClient.parseChannelEvent(
            """{"event":"ms.channel.unauthorized"}"""
        )
        assertEquals(SamsungTizenCastClient.ChannelEventType.UNAUTHORIZED, unauthorized?.type)

        val timeout = SamsungTizenCastClient.parseChannelEvent(
            """{"event":"ms.channel.timeOut"}"""
        )
        assertEquals(SamsungTizenCastClient.ChannelEventType.TIMEOUT, timeout?.type)

        val error = SamsungTizenCastClient.parseChannelEvent(
            """{"event":"ms.error","data":{"message":"denied"}}"""
        )
        assertEquals(SamsungTizenCastClient.ChannelEventType.ERROR, error?.type)
        assertEquals("denied", error?.detail)
    }

    @Test
    fun samsungTizenDiscovery_identifiesCandidateAndParsesApiV2Json() {
        val response = SsdpResponse(
            location = "http://192.168.1.80:7676/smp_3_",
            st = SsdpDiscovery.ST_SAMSUNG_TIZEN,
            usn = "uuid:sam-1::urn:samsung.com:device:RemoteControlReceiver:1",
            server = "Tizen/6.5 UPnP/1.0",
            sourceHost = "192.168.1.80"
        )
        assertTrue(SsdpDiscovery.isSamsungTizenCandidate(response, null))

        val apiJson = """
            {
              "device": {
                "OS": "Tizen",
                "TokenAuthSupport": "true",
                "duid": "uuid:sam-1",
                "name": "[TV] Samsung QLED 65"
              }
            }
        """.trimIndent()
        val info = SsdpDiscovery.parseSamsungApiInfo(apiJson)
        assertNotNull(info)
        assertEquals("Samsung QLED 65", info!!.name)
        assertEquals("uuid:sam-1", info.id)
        assertEquals("Tizen", info.os)
        assertTrue(info.tokenAuthSupport)
        assertTrue(SsdpDiscovery.isSamsungTizenApiInfo(info))

        val soundbarDesc = UpnpDeviceDescription(
            friendlyName = "Samsung Q990C Soundbar",
            manufacturer = "Samsung Electronics",
            modelName = "HW-Q990C",
            modelDescription = "Wireless Soundbar",
            udn = "uuid:sb-1",
            avTransportControlUrl = null
        )
        val dlnaOnlyResponse = SsdpResponse(
            location = "http://192.168.1.81:9197/dmr",
            st = SsdpDiscovery.ST_AV_TRANSPORT,
            usn = "uuid:sb-1",
            server = "Linux UPnP/1.0",
            sourceHost = "192.168.1.81"
        )
        assertFalse(SsdpDiscovery.isSamsungTizenCandidate(dlnaOnlyResponse, soundbarDesc))
    }

    @Test
    fun dlnaMetadataModes_includeSimpleDidlFallbackAndPreserveOrder() {
        val simple = DlnaCastClient.buildSetUriEnvelope(
            imageUrl = "http://192.168.1.10:8484/scoreboard.jpg?v=2",
            metadataMode = DlnaCastClient.DlnaMetadataMode.SIMPLE_DIDL
        )
        assertTrue(simple.contains("object.item.imageItem.photo"))
        assertTrue(simple.contains("http-get:*:image/jpeg:*"))
        assertFalse(simple.contains("DLNA.ORG_PN=JPEG_LRG"))

        assertEquals(
            listOf(
                DlnaCastClient.DlnaMetadataMode.FULL_DLNA,
                DlnaCastClient.DlnaMetadataMode.SIMPLE_DIDL,
                DlnaCastClient.DlnaMetadataMode.EMPTY
            ),
            DlnaCastClient.DlnaMetadataMode.fallbackOrder(DlnaCastClient.DlnaMetadataMode.FULL_DLNA)
        )
    }

    @Test
    fun groupDisplaysByTv_prioritizesSamsungTizenBeforePresentationAndDlna() {
        val displays = listOf(
            ExternalDisplayInfo(
                id = "dlna:192.168.1.90",
                name = "Family Room QLED",
                transport = CastTransport.DLNA,
                hostAddress = "192.168.1.90"
            ),
            ExternalDisplayInfo(
                id = "route:wfd-90",
                name = "Family Room QLED",
                transport = CastTransport.PRESENTATION
            ),
            ExternalDisplayInfo(
                id = "samsungtizen:192.168.1.90",
                name = "Family Room QLED",
                transport = CastTransport.SAMSUNG_TIZEN,
                hostAddress = "192.168.1.90"
            )
        )
        val groups = groupDisplaysByTv(displays)
        assertEquals(1, groups.size)
        assertEquals(
            listOf(CastTransport.SAMSUNG_TIZEN, CastTransport.PRESENTATION, CastTransport.DLNA),
            groups[0].options.map { it.transport }
        )
    }

    @Test
    fun bindPreferredServerSocket_picksAvailablePreferredPortOrFallsBack() {
        val occupied = java.net.ServerSocket(0)
        try {
            val probe = java.net.ServerSocket(0)
            val freePort = probe.localPort
            probe.close()

            val bound = bindPreferredServerSocket(intArrayOf(occupied.localPort, freePort))
            try {
                assertEquals(freePort, bound.localPort)
            } finally {
                bound.close()
            }

            val ephemeral = bindPreferredServerSocket(intArrayOf(occupied.localPort))
            try {
                assertTrue(ephemeral.localPort > 0)
                assertTrue(ephemeral.localPort != occupied.localPort)
            } finally {
                ephemeral.close()
            }
        } finally {
            occupied.close()
        }
    }
}
