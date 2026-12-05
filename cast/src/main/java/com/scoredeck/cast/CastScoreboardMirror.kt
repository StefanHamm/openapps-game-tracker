package com.scoredeck.cast

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastSession

/**
 * Google Cast connects without creating a display, so the TV has nothing to draw.
 * Pushes frames from the shared [ScoreboardStreamHost] to the active Cast session.
 */
internal class CastScoreboardMirror(
    private val streamHost: ScoreboardStreamHost
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val frameListener: (Int) -> Unit = { scheduleUpdateLoad() }

    private var running = false
    private var castSession: CastSession? = null
    private var loadInFlight = false
    private var inFlightVersion = 0
    private var lastLoadedVersion = 0
    private var loadAgain = false
    private var firstPendingUpdateAtMs = 0L
    private var clientRetries = 0
    private var loadRetries = 0
    private var loadRequestSeq = 0
    private var loggedLoad = false
    private var deferredLoadRunnable: Runnable? = null
    private var retryRunnable: Runnable? = null
    private var timeoutRunnable: Runnable? = null

    fun start(session: CastSession) {
        val sessionChanged = castSession?.sessionId != session.sessionId
        castSession = session
        if (sessionChanged) {
            cancelDeferredLoad()
            firstPendingUpdateAtMs = 0L
            lastLoadedVersion = 0
            loadRetries = 0
        }
        if (running) {
            if (sessionChanged) mainHandler.post { loadOnCast(force = true) }
            return
        }
        if (!streamHost.ensureStarted()) {
            Log.w(TAG, "No LAN address the Cast receiver can reach")
            return
        }
        running = true
        streamHost.addFrameListener(frameListener)
        if (streamHost.hasFrame) {
            mainHandler.post { loadOnCast(force = true) }
        }
    }

    fun stop() {
        if (!running && castSession == null) return
        running = false
        castSession = null
        mainHandler.removeCallbacksAndMessages(null)
        deferredLoadRunnable = null
        retryRunnable = null
        timeoutRunnable = null
        streamHost.removeFrameListener(frameListener)
        loggedLoad = false
        loadInFlight = false
        inFlightVersion = 0
        lastLoadedVersion = 0
        loadAgain = false
        firstPendingUpdateAtMs = 0L
        clientRetries = 0
        loadRetries = 0
        loadRequestSeq += 1
    }

    private fun scheduleUpdateLoad() {
        if (!running) return
        val version = streamHost.currentVersion
        if (version <= 0 || !streamHost.hasFrame) return
        if (version == lastLoadedVersion && !loadInFlight) return

        val now = SystemClock.uptimeMillis()
        if (firstPendingUpdateAtMs == 0L) {
            firstPendingUpdateAtMs = now
        }
        if (loadInFlight) {
            if (version != inFlightVersion) {
                loadAgain = true
            }
            return
        }

        val delay = computePhotoReloadDelayMs(
            hasLoadedInitialFrame = lastLoadedVersion > 0,
            force = false,
            elapsedSinceFirstPendingMs = now - firstPendingUpdateAtMs,
            settleMs = UPDATE_SETTLE_MS,
            maxWaitMs = MAX_UPDATE_WAIT_MS
        )
        cancelDeferredLoad()
        if (delay <= 0L) {
            firstPendingUpdateAtMs = 0L
            loadOnCast(force = false)
            return
        }
        val task = Runnable {
            deferredLoadRunnable = null
            firstPendingUpdateAtMs = 0L
            loadOnCast(force = false)
        }
        deferredLoadRunnable = task
        mainHandler.postDelayed(task, delay)
    }

    private fun loadOnCast(force: Boolean) {
        if (!running) return
        val session = castSession
        if (session == null || !session.isConnected) return
        if (!streamHost.hasFrame) return
        val version = streamHost.currentVersion
        if (version <= 0) return
        if (!force && version == lastLoadedVersion && !loadInFlight) return

        val client = session.remoteMediaClient
        if (client == null) {
            if (clientRetries++ < MAX_CLIENT_RETRIES) {
                mainHandler.postDelayed({ loadOnCast(force = true) }, CLIENT_RETRY_MS)
            } else {
                Log.w(TAG, "Cast session has no media client")
            }
            return
        }
        clientRetries = 0
        val url = streamHost.imageUrl(
            peer = session.castDevice?.inetAddress,
            version = version
        ) ?: return
        if (loadInFlight) {
            if (force || version != inFlightVersion) {
                loadAgain = true
            }
            return
        }

        cancelScheduled()
        firstPendingUpdateAtMs = 0L
        loadInFlight = true
        inFlightVersion = version
        val seq = ++loadRequestSeq

        val watchdog = Runnable {
            if (!running || !loadInFlight || seq != loadRequestSeq) return@Runnable
            Log.w(TAG, "Cast media load timed out for version $version; retrying")
            loadInFlight = false
            inFlightVersion = 0
            scheduleRetryOrLatest(failedVersion = version)
        }
        timeoutRunnable = watchdog
        mainHandler.postDelayed(watchdog, LOAD_TIMEOUT_MS)

        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_PHOTO).apply {
            putString(MediaMetadata.KEY_TITLE, "ScoreDeck")
        }
        val media = MediaInfo.Builder(url)
            .setStreamType(MediaInfo.STREAM_TYPE_NONE)
            .setContentType("image/jpeg")
            .setMetadata(metadata)
            .build()
        val request = MediaLoadRequestData.Builder()
            .setMediaInfo(media)
            .setAutoplay(true)
            .build()
        client.load(request).setResultCallback { result ->
            if (seq != loadRequestSeq) return@setResultCallback
            cancelTimeout()
            loadInFlight = false
            inFlightVersion = 0
            if (result.status.isSuccess) {
                lastLoadedVersion = version
                loadRetries = 0
                if (!loggedLoad) {
                    loggedLoad = true
                    Log.i(TAG, "Scoreboard is on the TV")
                }
                if (running && (loadAgain || streamHost.currentVersion > lastLoadedVersion)) {
                    loadAgain = false
                    scheduleUpdateLoad()
                }
            } else {
                Log.w(TAG, "TV did not show the scoreboard (v=$version): ${result.status}")
                if (running) {
                    scheduleRetryOrLatest(failedVersion = version)
                }
            }
        }
    }

    private fun scheduleRetryOrLatest(failedVersion: Int) {
        if (!running) return
        val latest = streamHost.currentVersion
        if (loadAgain || latest > failedVersion) {
            loadAgain = false
            loadRetries = 0
            loadOnCast(force = true)
            return
        }
        if (loadRetries < MAX_LOAD_RETRIES) {
            val delay = RETRY_BASE_MS shl loadRetries
            loadRetries += 1
            val task = Runnable {
                retryRunnable = null
                loadOnCast(force = true)
            }
            retryRunnable = task
            mainHandler.postDelayed(task, delay)
        }
    }

    private fun cancelDeferredLoad() {
        deferredLoadRunnable?.let { mainHandler.removeCallbacks(it) }
        deferredLoadRunnable = null
    }

    private fun cancelTimeout() {
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
    }

    private fun cancelScheduled() {
        cancelDeferredLoad()
        cancelTimeout()
        retryRunnable?.let { mainHandler.removeCallbacks(it) }
        retryRunnable = null
    }

    private companion object {
        const val TAG = "ScoreDeckCast"
        const val CLIENT_RETRY_MS = 300L
        const val MAX_CLIENT_RETRIES = 10
        const val LOAD_TIMEOUT_MS = 6_000L
        const val RETRY_BASE_MS = 600L
        const val MAX_LOAD_RETRIES = 3
        const val UPDATE_SETTLE_MS = 650L
        const val MAX_UPDATE_WAIT_MS = 1_800L
    }
}

/**
 * Computes how long photo-reload Cast transports (such as Google's Default Media Receiver)
 * should wait before issuing `RemoteMediaClient.load()` for a new scoreboard frame.
 *
 * The first frame loads immediately (`0ms`) so connecting feels instant; subsequent updates
 * coalesce rapid phone input (typing digits, tapping +/-, mid-animation frames) into a single
 * reload so the TV doesn't flash black repeatedly.
 */
internal fun computePhotoReloadDelayMs(
    hasLoadedInitialFrame: Boolean,
    force: Boolean,
    elapsedSinceFirstPendingMs: Long,
    settleMs: Long,
    maxWaitMs: Long
): Long {
    if (force || !hasLoadedInitialFrame) return 0L
    val clampedElapsed = elapsedSinceFirstPendingMs.coerceAtLeast(0L)
    return (maxWaitMs - clampedElapsed).coerceIn(0L, settleMs)
}
