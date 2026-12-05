package com.scoredeck.cast

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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

    private fun v4(a: Int, b: Int, c: Int, d: Int): InetAddress =
        InetAddress.getByAddress(byteArrayOf(a.toByte(), b.toByte(), c.toByte(), d.toByte()))
}
