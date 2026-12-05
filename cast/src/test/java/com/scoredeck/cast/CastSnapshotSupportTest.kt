package com.scoredeck.cast

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class CastSnapshotSupportTest {

    @Test
    fun selectIpv4Host_prefersTheSubnetTheTvIsOn() {
        val wifi = v4(192, 168, 1, 20)
        val vpn = v4(10, 8, 0, 4)
        val tv = v4(192, 168, 1, 55)

        assertEquals("192.168.1.20", selectIpv4Host(tv, listOf(vpn, wifi)))
    }

    @Test
    fun selectIpv4Host_withoutPeer_prefersPrivateLanOverPublic() {
        val cellular = v4(8, 8, 8, 8)
        val wifi = v4(10, 0, 0, 8)

        assertEquals("10.0.0.8", selectIpv4Host(null, listOf(cellular, wifi)))
    }

    @Test
    fun selectIpv4Host_skipsLoopbackAndLinkLocal() {
        val loopback = v4(127, 0, 0, 1)
        val linkLocal = v4(169, 254, 1, 1)

        assertNull(selectIpv4Host(null, listOf(loopback, linkLocal)))
    }

    @Test
    fun requestPath_stripsQueryAndRejectsOtherMethods() {
        assertEquals("/scoreboard.jpg", requestPath("GET /scoreboard.jpg?v=3 HTTP/1.1\r\nHost: x\r\n\r\n"))
        assertEquals("/scoreboard.jpg", requestPath("HEAD /scoreboard.jpg HTTP/1.1"))
        assertNull(requestPath("POST /scoreboard.jpg HTTP/1.1"))
    }

    @Test
    fun parseHttpRequest_supportsOptionsHeadAndGet() {
        assertEquals(
            HttpRequest("OPTIONS", "/scoreboard.jpg"),
            parseHttpRequest("OPTIONS /scoreboard.jpg?v=2 HTTP/1.1\r\nHost: x\r\n\r\n")
        )
        assertEquals(
            HttpRequest("HEAD", "/scoreboard.jpg"),
            parseHttpRequest("HEAD /scoreboard.jpg?v=2 HTTP/1.1")
        )
        assertNull(parseHttpRequest("POST /scoreboard.jpg HTTP/1.1"))
    }

    @Test
    fun httpResponse_prefixesLengthAndBody() {
        val raw = httpResponse(200, "OK", "image/jpeg", byteArrayOf(1, 2, 3))
        val text = raw.decodeToString()
        assertTrue(text.startsWith("HTTP/1.1 200 OK\r\n"))
        assertTrue(text.contains("Content-Type: image/jpeg\r\n"))
        assertTrue(text.contains("Access-Control-Allow-Origin: *\r\n"))
        assertTrue(text.contains("Access-Control-Allow-Private-Network: true\r\n"))
        assertTrue(text.contains("Content-Length: 3\r\n"))
        assertArrayEquals(byteArrayOf(1, 2, 3), raw.copyOfRange(raw.size - 3, raw.size))
    }

    @Test
    fun httpResponse_headOmitsBodyWhilePreservingContentLength() {
        val raw = httpResponse(
            status = 200,
            reason = "OK",
            contentType = "image/jpeg",
            body = byteArrayOf(1, 2, 3),
            includeBody = false,
            contentLength = 3
        )
        val text = raw.decodeToString()
        assertTrue(text.contains("Content-Length: 3\r\n"))
        assertTrue(text.endsWith("\r\n\r\n"))
    }

    @Test
    fun rgba8888ToArgb_packsPixelsAndSkipsRowPadding() {
        val bytes = byteArrayOf(
            255.toByte(), 0, 0, 255.toByte(),
            0, 0, 0, 0,
            0, 255.toByte(), 0, 128.toByte()
        )
        val pixels = rgba8888ToArgb(
            width = 1,
            height = 2,
            pixelStride = 4,
            rowStride = 8,
            bytes = bytes
        )
        assertArrayEquals(intArrayOf(0xFFFF0000.toInt(), 0x8000FF00.toInt()), pixels)
    }

    @Test
    fun rgba8888ToArgb_rejectsAShortBuffer() {
        assertNull(
            rgba8888ToArgb(
                width = 2,
                height = 2,
                pixelStride = 4,
                rowStride = 8,
                bytes = ByteArray(4)
            )
        )
    }

    @Test
    fun analyzeArgbFrame_rejectsTransparentBlackAndSolidBackgroundFrames() {
        val transparent = IntArray(16) { 0x00000000 }
        val solidBlack = IntArray(16) { 0xFF000000.toInt() }
        val solidBg = IntArray(16) { 0xFF0C1017.toInt() }

        assertTrue(analyzeArgbFrame(4, 4, transparent).isBlank)
        assertTrue(analyzeArgbFrame(4, 4, solidBlack).isBlank)
        assertTrue(analyzeArgbFrame(4, 4, solidBg).isBlank)
        assertTrue(analyzeArgbFrame(4, 4, IntArray(4)).isBlank)
    }

    @Test
    fun analyzeArgbFrame_detectsSinglePixelChangesAnywhereOnScreen() {
        val frameA = IntArray(100 * 60) { 0xFF0C1017.toInt() }
        frameA[13 * 100 + 27] = 0xFFF1F5F9.toInt()

        val frameB = frameA.copyOf()
        // Change a single pixel off any coarse grid stride
        frameB[17 * 100 + 31] = 0xFF34D399.toInt()

        val fpA = analyzeArgbFrame(100, 60, frameA)
        val fpA2 = analyzeArgbFrame(100, 60, frameA.copyOf())
        val fpB = analyzeArgbFrame(100, 60, frameB)

        assertFalse(fpA.isBlank)
        assertFalse(fpB.isBlank)
        assertEquals(fpA.hash, fpA2.hash)
        assertNotEquals(fpA.hash, fpB.hash)
    }

    @Test
    fun hasVersionQuery_detectsNonEmptyVersionParam() {
        assertTrue(hasVersionQuery("GET /scoreboard.jpg?v=abc12345-4 HTTP/1.1\r\nHost: x\r\n\r\n"))
        assertTrue(hasVersionQuery("GET /scoreboard.jpg?foo=1&v=2 HTTP/1.1"))
        assertFalse(hasVersionQuery("GET /scoreboard.jpg HTTP/1.1"))
        assertFalse(hasVersionQuery("GET /scoreboard.jpg?v= HTTP/1.1"))
        assertFalse(hasVersionQuery("GET /scoreboard.jpg?t=123 HTTP/1.1"))
    }

    @Test
    fun httpResponse_supportsCustomCacheControlAndExtraHeaders() {
        val raw = httpResponse(
            status = 200,
            reason = "OK",
            contentType = "image/jpeg",
            body = byteArrayOf(9, 8),
            cacheControl = "private, max-age=60",
            extraHeaders = listOf("transferMode.dlna.org" to "Interactive")
        ).decodeToString()

        assertTrue(raw.contains("Cache-Control: private, max-age=60\r\n"))
        assertTrue(raw.contains("transferMode.dlna.org: Interactive\r\n"))
    }

    @Test
    fun computePhotoReloadDelayMs_loadsInitialAndForcedImmediatelyAndCoalescesUpdates() {
        // Initial frame and forced loads should never wait
        assertEquals(
            0L,
            computePhotoReloadDelayMs(
                hasLoadedInitialFrame = false,
                force = false,
                elapsedSinceFirstPendingMs = 0L,
                settleMs = 650L,
                maxWaitMs = 1_800L
            )
        )
        assertEquals(
            0L,
            computePhotoReloadDelayMs(
                hasLoadedInitialFrame = true,
                force = true,
                elapsedSinceFirstPendingMs = 0L,
                settleMs = 650L,
                maxWaitMs = 1_800L
            )
        )

        // Subsequent updates wait for the trailing settle window
        assertEquals(
            650L,
            computePhotoReloadDelayMs(
                hasLoadedInitialFrame = true,
                force = false,
                elapsedSinceFirstPendingMs = 0L,
                settleMs = 650L,
                maxWaitMs = 1_800L
            )
        )
        assertEquals(
            650L,
            computePhotoReloadDelayMs(
                hasLoadedInitialFrame = true,
                force = false,
                elapsedSinceFirstPendingMs = 500L,
                settleMs = 650L,
                maxWaitMs = 1_800L
            )
        )

        // Remaining wait is capped by maxWaitMs and floors at 0ms
        assertEquals(
            300L,
            computePhotoReloadDelayMs(
                hasLoadedInitialFrame = true,
                force = false,
                elapsedSinceFirstPendingMs = 1_500L,
                settleMs = 650L,
                maxWaitMs = 1_800L
            )
        )
        assertEquals(
            0L,
            computePhotoReloadDelayMs(
                hasLoadedInitialFrame = true,
                force = false,
                elapsedSinceFirstPendingMs = 2_500L,
                settleMs = 650L,
                maxWaitMs = 1_800L
            )
        )
    }

    private fun v4(a: Int, b: Int, c: Int, d: Int): InetAddress =
        InetAddress.getByAddress(byteArrayOf(a.toByte(), b.toByte(), c.toByte(), d.toByte()))
}
