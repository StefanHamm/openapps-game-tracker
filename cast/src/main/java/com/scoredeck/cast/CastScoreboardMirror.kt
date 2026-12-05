package com.scoredeck.cast

import android.os.Handler
import android.os.Looper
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
    private val frameListener: (Int) -> Unit = { loadOnCast() }

    private var running = false
    private var castSession: CastSession? = null
    private var loadInFlight = false
    private var loadAgain = false
    private var clientRetries = 0
    private var loggedLoad = false

    fun start(session: CastSession) {
        val sessionChanged = castSession?.sessionId != session.sessionId
        castSession = session
        if (running) {
            if (sessionChanged) mainHandler.post { loadOnCast() }
            return
        }
        if (!streamHost.ensureStarted()) {
            Log.w(TAG, "No LAN address the Cast receiver can reach")
            return
        }
        running = true
        streamHost.addFrameListener(frameListener)
        if (streamHost.hasFrame) {
            mainHandler.post { loadOnCast() }
        }
    }

    fun stop() {
        if (!running && castSession == null) return
        running = false
        castSession = null
        mainHandler.removeCallbacksAndMessages(null)
        streamHost.removeFrameListener(frameListener)
        loggedLoad = false
        loadInFlight = false
        loadAgain = false
        clientRetries = 0
    }

    private fun loadOnCast() {
        if (!running) return
        val session = castSession
        if (session == null || !session.isConnected) return
        if (!streamHost.hasFrame) return
        val client = session.remoteMediaClient
        if (client == null) {
            if (clientRetries++ < MAX_CLIENT_RETRIES) {
                mainHandler.postDelayed({ loadOnCast() }, CLIENT_RETRY_MS)
            } else {
                Log.w(TAG, "Cast session has no media client")
            }
            return
        }
        clientRetries = 0
        val url = streamHost.imageUrl(
            peer = session.castDevice?.inetAddress,
            version = streamHost.currentVersion
        ) ?: return
        if (loadInFlight) {
            loadAgain = true
            return
        }
        loadInFlight = true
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
            loadInFlight = false
            if (result.status.isSuccess) {
                if (!loggedLoad) {
                    loggedLoad = true
                    Log.i(TAG, "Scoreboard is on the TV")
                }
            } else {
                Log.w(TAG, "TV did not show the scoreboard: ${result.status}")
            }
            if (loadAgain && running) {
                loadAgain = false
                loadOnCast()
            }
        }
    }

    private companion object {
        const val TAG = "ScoreDeckCast"
        const val CLIENT_RETRY_MS = 300L
        const val MAX_CLIENT_RETRIES = 10
    }
}
