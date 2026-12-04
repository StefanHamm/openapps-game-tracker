package com.scoredeck.core.cast

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Picks the phone address a Cast device on the same Wi-Fi can reach.
 * Prefers the candidate in the same /24 as the TV, then any private LAN address.
 */
internal fun selectIpv4Host(peer: InetAddress?, candidates: List<InetAddress>): String? {
    val ipv4 = candidates.filterIsInstance<Inet4Address>().filter { address ->
        !address.isLoopbackAddress && !address.isLinkLocalAddress
    }
    val peerBytes = peer?.ipv4Bytes()
    if (peerBytes != null) {
        ipv4.firstOrNull { sameSubnet24(it.address, peerBytes) }?.hostAddress?.let { return it }
    }
    ipv4.firstOrNull { isPrivateLan(it.address) }?.hostAddress?.let { return it }
    return ipv4.firstOrNull()?.hostAddress
}

internal fun InetAddress.ipv4Bytes(): ByteArray? = when (this) {
    is Inet4Address -> address
    is Inet6Address -> {
        val bytes = address
        val mapped = bytes.size == 16 &&
            bytes.copyOfRange(0, 10).all { it == 0.toByte() } &&
            bytes[10] == 0xff.toByte() &&
            bytes[11] == 0xff.toByte()
        if (mapped) bytes.copyOfRange(12, 16) else null
    }
    else -> null
}

internal fun sameSubnet24(left: ByteArray, right: ByteArray): Boolean {
    if (left.size != 4 || right.size != 4) return false
    return left[0] == right[0] && left[1] == right[1] && left[2] == right[2]
}

internal fun isPrivateLan(bytes: ByteArray): Boolean {
    if (bytes.size != 4) return false
    val first = bytes[0].toInt() and 0xFF
    val second = bytes[1].toInt() and 0xFF
    return first == 10 ||
        (first == 192 && second == 168) ||
        (first == 172 && second in 16..31)
}

/** Path from an HTTP request head, without the query string. Null when it is not GET or HEAD. */
internal fun requestPath(requestHead: String): String? {
    val line = requestHead.lineSequence().firstOrNull()?.trim() ?: return null
    val parts = line.split(' ')
    if (parts.size < 2) return null
    val method = parts[0]
    if (method != "GET" && method != "HEAD") return null
    return parts[1].substringBefore('?')
}

internal fun httpResponse(status: Int, reason: String, contentType: String?, body: ByteArray): ByteArray {
    val head = buildString {
        append("HTTP/1.1 ")
        append(status)
        append(' ')
        append(reason)
        append("\r\n")
        append("Connection: close\r\n")
        append("Cache-Control: no-store\r\n")
        append("Access-Control-Allow-Origin: *\r\n")
        if (contentType != null) {
            append("Content-Type: ")
            append(contentType)
            append("\r\n")
        }
        append("Content-Length: ")
        append(body.size)
        append("\r\n\r\n")
    }.toByteArray(Charsets.US_ASCII)
    return if (body.isEmpty()) head else head + body
}

/**
 * ImageReader RGBA_8888 bytes are R, G, B, A. [android.graphics.Bitmap.setPixels]
 * wants packed ARGB ints. Returns null when the buffer cannot hold the frame.
 */
internal fun rgba8888ToArgb(
    width: Int,
    height: Int,
    pixelStride: Int,
    rowStride: Int,
    bytes: ByteArray
): IntArray? {
    if (width <= 0 || height <= 0 || pixelStride < 4 || rowStride < width * pixelStride) return null
    val needed = rowStride.toLong() * (height - 1) + width.toLong() * pixelStride
    if (needed > bytes.size) return null
    val pixels = IntArray(width * height)
    var index = 0
    for (y in 0 until height) {
        var row = y * rowStride
        for (x in 0 until width) {
            val r = bytes[row].toInt() and 0xFF
            val g = bytes[row + 1].toInt() and 0xFF
            val b = bytes[row + 2].toInt() and 0xFF
            val a = bytes[row + 3].toInt() and 0xFF
            pixels[index++] = (a shl 24) or (r shl 16) or (g shl 8) or b
            row += pixelStride
        }
    }
    return pixels
}
