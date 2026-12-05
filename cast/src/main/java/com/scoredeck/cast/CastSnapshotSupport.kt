package com.scoredeck.cast

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

internal data class HttpRequest(
    val method: String,
    val path: String
)

internal data class FrameFingerprint(
    val hash: Long,
    val isBlank: Boolean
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

/** True when the HTTP request target contains a non-empty `v=` version query parameter. */
internal fun hasVersionQuery(requestHead: String): Boolean {
    val line = requestHead.lineSequence().firstOrNull()?.trim() ?: return false
    val parts = line.split(' ')
    if (parts.size < 2) return false
    val query = parts[1].substringAfter('?', missingDelimiterValue = "")
    if (query.isEmpty()) return false
    return query.split('&').any { param ->
        param.startsWith("v=") && param.length > 2
    }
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
    contentLength: Int = body.size,
    cacheControl: String = "no-store",
    extraHeaders: List<Pair<String, String>> = emptyList()
): ByteArray {
    val head = buildString {
        append("HTTP/1.1 ")
        append(status)
        append(' ')
        append(reason)
        append("\r\n")
        append("Connection: close\r\n")
        append("Cache-Control: ")
        append(cacheControl)
        append("\r\n")
        append("Access-Control-Allow-Origin: *\r\n")
        append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
        append("Access-Control-Allow-Private-Network: true\r\n")
        for ((name, value) in extraHeaders) {
            append(name)
            append(": ")
            append(value)
            append("\r\n")
        }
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
 * Double-buffers two stacked <img> elements so the previous frame remains painted while the
 * next JPEG downloads and decodes, subscribes to Server-Sent Events (/events) for instant
 * updates, and continuously reconciles via /version polling so dropped frames or stalled
 * sockets self-heal automatically.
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
  .frame {
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    object-fit: contain;
    display: block;
    opacity: 0;
    visibility: hidden;
    z-index: 1;
  }
  .frame.front {
    opacity: 1;
    visibility: visible;
    z-index: 2;
  }
  .frame.under {
    opacity: 1;
    visibility: visible;
    z-index: 1;
  }
  #waiting {
    position: absolute;
    z-index: 3;
    text-align: center;
    font-size: clamp(18px, 2.4vw, 32px);
    letter-spacing: 0.02em;
    color: #94A3B8;
  }
  #hint {
    position: fixed;
    right: 16px;
    bottom: 16px;
    z-index: 4;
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
  <img id="frameA" class="frame" alt="ScoreDeck Scoreboard">
  <img id="frameB" class="frame" alt="ScoreDeck Scoreboard">
</div>
<button id="hint" type="button">Fullscreen</button>
<script>
(function() {
  var frames = [document.getElementById('frameA'), document.getElementById('frameB')];
  var frontIdx = -1;
  var waiting = document.getElementById('waiting');
  var hint = document.getElementById('hint');
  var shownToken = '';
  var shownSession = '';
  var shownSeq = 0;
  var loadingToken = '';
  var pendingToken = '';
  var loadSeq = 0;
  var loadTimer = null;
  var retryTimer = null;
  var sseConnected = false;
  var eventSource = null;

  function parseToken(raw) {
    var text = String(raw || '').trim();
    if (!text || text === '0') return null;
    var dash = text.lastIndexOf('-');
    if (dash > 0) {
      var seq = parseInt(text.slice(dash + 1), 10);
      if (seq > 0) return { token: text, session: text.slice(0, dash), seq: seq };
    }
    var num = parseInt(text, 10);
    if (num > 0) return { token: String(num), session: '', seq: num };
    return null;
  }

  function isNewerThanShown(parsed) {
    if (!parsed) return false;
    if (!shownToken) return true;
    if (parsed.session !== shownSession) return true;
    return parsed.seq > shownSeq;
  }

  function clearLoadTimer() {
    if (loadTimer) {
      clearTimeout(loadTimer);
      loadTimer = null;
    }
  }

  function scheduleRetry(token) {
    if (retryTimer) return;
    retryTimer = setTimeout(function() {
      retryTimer = null;
      if (pendingToken) {
        var queued = pendingToken;
        pendingToken = '';
        loadToken(queued);
      } else if (token && token !== shownToken) {
        loadToken(token);
      } else {
        pollVersion();
      }
    }, 700);
  }

  function loadToken(raw) {
    var parsed = parseToken(raw);
    if (!parsed || !isNewerThanShown(parsed)) return;
    if (loadingToken) {
      if (parsed.token !== loadingToken) pendingToken = parsed.token;
      return;
    }
    loadingToken = parsed.token;
    var thisLoad = ++loadSeq;
    var backIdx = frontIdx === 0 ? 1 : 0;
    var back = frames[backIdx];
    var prevIdx = frontIdx;

    clearLoadTimer();
    loadTimer = setTimeout(function() {
      if (thisLoad !== loadSeq) return;
      back.onload = null;
      back.onerror = null;
      loadingToken = '';
      scheduleRetry(parsed.token);
    }, 6000);

    function commitSwap() {
      if (thisLoad !== loadSeq) return;
      clearLoadTimer();
      if (prevIdx >= 0) {
        frames[prevIdx].className = 'frame under';
      }
      back.className = 'frame front';
      frontIdx = backIdx;
      waiting.style.display = 'none';
      shownToken = parsed.token;
      shownSession = parsed.session;
      shownSeq = parsed.seq;
      loadingToken = '';
      if (prevIdx >= 0) {
        var oldEl = frames[prevIdx];
        var hideOld = function() {
          if (frontIdx !== prevIdx) oldEl.className = 'frame';
        };
        if (typeof requestAnimationFrame === 'function') {
          requestAnimationFrame(function() { requestAnimationFrame(hideOld); });
        } else {
          setTimeout(hideOld, 50);
        }
      }
      if (pendingToken && pendingToken !== shownToken) {
        var queued = pendingToken;
        pendingToken = '';
        loadToken(queued);
      }
    }

    back.onload = function() {
      if (thisLoad !== loadSeq) return;
      back.onload = null;
      back.onerror = null;
      if (typeof back.decode === 'function') {
        back.decode().then(commitSwap, commitSwap);
      } else {
        commitSwap();
      }
    };
    back.onerror = function() {
      if (thisLoad !== loadSeq) return;
      clearLoadTimer();
      back.onload = null;
      back.onerror = null;
      loadingToken = '';
      scheduleRetry(parsed.token);
    };
    back.src = '/scoreboard.jpg?v=' + encodeURIComponent(parsed.token);
  }

  function pollVersion() {
    var xhr = new XMLHttpRequest();
    xhr.open('GET', '/version?t=' + Date.now(), true);
    xhr.timeout = 2500;
    xhr.onload = function() {
      if (xhr.status === 200) {
        loadToken(xhr.responseText);
      }
    };
    xhr.send();
  }

  function connectSse() {
    if (typeof EventSource === 'undefined') return;
    if (eventSource && eventSource.readyState !== 2) return;
    try {
      var es = new EventSource('/events');
      eventSource = es;
      es.onopen = function() {
        sseConnected = true;
        pollVersion();
      };
      es.onmessage = function(ev) {
        loadToken(ev.data);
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
  var pollTick = 0;
  setInterval(function() {
    pollTick += 1;
    if (!sseConnected || !shownToken) {
      pollVersion();
      if (eventSource && eventSource.readyState === 2) connectSse();
    } else if (pollTick % 2 === 0) {
      // Periodic reconciliation catches missed SSE frames or failed loads even on stale sockets.
      pollVersion();
    }
  }, 1000);
})();
</script>
</body>
</html>
""".trimIndent()

/**
 * Scans every pixel of an ARGB_8888 frame in a single pass:
 * - Computes a 64-bit FNV-1a hash across all pixels so even a tiny digit/badge update is detected.
 * - Flags frames that are fully transparent or a single uniform solid color (such as cleared
 *   0x000000 black or empty #0C1017 background buffers), preventing blank/black flickers on TV.
 */
internal fun analyzeArgbFrame(width: Int, height: Int, pixels: IntArray): FrameFingerprint {
    val countLong = width.toLong() * height.toLong()
    if (width <= 0 || height <= 0 || countLong > pixels.size.toLong()) {
        return FrameFingerprint(hash = 0L, isBlank = true)
    }
    val count = countLong.toInt()
    var hash = -3750763034362895579L // 0xcbf29ce484222325L (FNV-1a 64-bit offset basis)
    hash = (hash xor width.toLong()) * 1099511628211L
    hash = (hash xor height.toLong()) * 1099511628211L

    var firstOpaqueRgb = -1
    var hasMultipleColors = false
    for (i in 0 until count) {
        val pixel = pixels[i]
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha > 0) {
            val rgb = pixel and 0x00FFFFFF
            if (firstOpaqueRgb < 0) {
                firstOpaqueRgb = rgb
            } else if (!hasMultipleColors && rgb != firstOpaqueRgb) {
                hasMultipleColors = true
            }
        }
        hash = (hash xor pixel.toLong()) * 1099511628211L
    }
    return FrameFingerprint(
        hash = hash,
        isBlank = firstOpaqueRgb < 0 || !hasMultipleColors
    )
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
