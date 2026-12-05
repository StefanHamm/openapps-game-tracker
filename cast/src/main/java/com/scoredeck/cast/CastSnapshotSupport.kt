package com.scoredeck.cast

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

internal data class HttpRequest(
    val method: String,
    val path: String
)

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

/** Parses an HTTP request line for GET, HEAD, or OPTIONS, stripping any query string. */
internal fun parseHttpRequest(requestHead: String): HttpRequest? {
    val line = requestHead.lineSequence().firstOrNull()?.trim() ?: return null
    val parts = line.split(' ')
    if (parts.size < 2) return null
    val method = parts[0]
    if (method != "GET" && method != "HEAD" && method != "OPTIONS") return null
    val path = parts[1].substringBefore('?')
    return HttpRequest(method = method, path = path)
}

/** Path from an HTTP request head, without the query string. Null when it is not GET or HEAD. */
internal fun requestPath(requestHead: String): String? {
    val request = parseHttpRequest(requestHead) ?: return null
    if (request.method != "GET" && request.method != "HEAD") return null
    return request.path
}

internal fun httpResponse(
    status: Int,
    reason: String,
    contentType: String?,
    body: ByteArray,
    includeBody: Boolean = true,
    contentLength: Int = body.size
): ByteArray {
    val head = buildString {
        append("HTTP/1.1 ")
        append(status)
        append(' ')
        append(reason)
        append("\r\n")
        append("Connection: close\r\n")
        append("Cache-Control: no-store\r\n")
        append("Access-Control-Allow-Origin: *\r\n")
        append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
        append("Access-Control-Allow-Private-Network: true\r\n")
        if (contentType != null) {
            append("Content-Type: ")
            append(contentType)
            append("\r\n")
        }
        append("Content-Length: ")
        append(contentLength)
        append("\r\n\r\n")
    }.toByteArray(Charsets.US_ASCII)
    return if (!includeBody || body.isEmpty()) head else head + body
}

internal fun sseResponseHeaders(): ByteArray = buildString {
    append("HTTP/1.1 200 OK\r\n")
    append("Content-Type: text/event-stream; charset=utf-8\r\n")
    append("Cache-Control: no-store\r\n")
    append("Connection: keep-alive\r\n")
    append("Access-Control-Allow-Origin: *\r\n")
    append("Access-Control-Allow-Private-Network: true\r\n")
    append("\r\n")
}.toByteArray(Charsets.US_ASCII)

/**
 * Fullscreen zero-flicker HTML scoreboard receiver served on the LAN.
 * Preloads each new frame into an offscreen Image before swapping, subscribes to
 * Server-Sent Events (/events) for instant updates, and falls back to /version polling
 * on older Smart TV browsers.
 */
internal fun scoreboardViewerHtml(): String = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>ScoreDeck</title>
<style>
  html, body {
    margin: 0;
    padding: 0;
    width: 100%;
    height: 100%;
    background: #0C1017;
    color: #E2E8F0;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    overflow: hidden;
  }
  #stage {
    position: relative;
    width: 100vw;
    height: 100vh;
    display: flex;
    align-items: center;
    justify-content: center;
    background: #0C1017;
  }
  #frame {
    width: 100%;
    height: 100%;
    object-fit: contain;
    display: block;
    opacity: 0;
    transition: opacity 140ms ease-out;
  }
  #frame.ready { opacity: 1; }
  #waiting {
    position: absolute;
    text-align: center;
    font-size: clamp(18px, 2.4vw, 32px);
    letter-spacing: 0.02em;
    color: #94A3B8;
  }
  #hint {
    position: fixed;
    right: 16px;
    bottom: 16px;
    padding: 8px 14px;
    border-radius: 999px;
    background: rgba(30, 41, 59, 0.72);
    border: 1px solid rgba(148, 163, 184, 0.25);
    color: #CBD5E1;
    font-size: 13px;
    cursor: pointer;
    opacity: 0;
    transition: opacity 250ms ease;
  }
  body.show-hint #hint { opacity: 1; }
</style>
</head>
<body>
<div id="stage">
  <div id="waiting">ScoreDeck — Waiting for scoreboard…</div>
  <img id="frame" alt="ScoreDeck Scoreboard">
</div>
<button id="hint" type="button">Fullscreen</button>
<script>
(function() {
  var img = document.getElementById('frame');
  var waiting = document.getElementById('waiting');
  var hint = document.getElementById('hint');
  var shownVersion = 0;
  var loadingVersion = 0;
  var pendingVersion = 0;
  var sseConnected = false;

  function loadVersion(v) {
    if (!v || v <= shownVersion) return;
    if (loadingVersion) {
      if (v > pendingVersion) pendingVersion = v;
      return;
    }
    loadingVersion = v;
    var next = new Image();
    next.onload = function() {
      img.src = next.src;
      img.className = 'ready';
      waiting.style.display = 'none';
      shownVersion = v;
      loadingVersion = 0;
      if (pendingVersion > shownVersion) {
        var queued = pendingVersion;
        pendingVersion = 0;
        loadVersion(queued);
      }
    };
    next.onerror = function() {
      loadingVersion = 0;
    };
    next.src = '/scoreboard.jpg?v=' + v;
  }

  function pollVersion() {
    var xhr = new XMLHttpRequest();
    xhr.open('GET', '/version?t=' + Date.now(), true);
    xhr.timeout = 2500;
    xhr.onload = function() {
      if (xhr.status === 200) {
        var v = parseInt(xhr.responseText, 10);
        if (v > 0) loadVersion(v);
      }
    };
    xhr.send();
  }

  function connectSse() {
    if (typeof EventSource === 'undefined') return;
    try {
      var es = new EventSource('/events');
      es.onopen = function() { sseConnected = true; };
      es.onmessage = function(ev) {
        var v = parseInt(ev.data, 10);
        if (v > 0) loadVersion(v);
      };
      es.onerror = function() {
        sseConnected = false;
      };
    } catch (e) {
      sseConnected = false;
    }
  }

  function toggleFullscreen() {
    var doc = document;
    var el = doc.documentElement;
    if (doc.fullscreenElement || doc.webkitFullscreenElement) {
      (doc.exitFullscreen || doc.webkitExitFullscreen || function(){}).call(doc);
    } else {
      (el.requestFullscreen || el.webkitRequestFullscreen || function(){}).call(el);
    }
  }

  var hintTimer = null;
  function pokeHint() {
    document.body.classList.add('show-hint');
    clearTimeout(hintTimer);
    hintTimer = setTimeout(function() {
      document.body.classList.remove('show-hint');
    }, 2500);
  }
  hint.addEventListener('click', toggleFullscreen);
  document.addEventListener('mousemove', pokeHint);
  document.addEventListener('touchstart', pokeHint, { passive: true });
  document.addEventListener('keydown', function(e) {
    if (e.key === 'f' || e.key === 'F') toggleFullscreen();
  });

  pollVersion();
  connectSse();
  setInterval(function() {
    if (!sseConnected || shownVersion === 0) pollVersion();
  }, 1000);
})();
</script>
</body>
</html>
""".trimIndent()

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
