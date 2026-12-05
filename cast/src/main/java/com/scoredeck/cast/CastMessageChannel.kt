package com.scoredeck.cast

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.cast.Cast
import com.google.android.gms.cast.CastDevice
import com.google.android.gms.cast.framework.CastSession
import java.util.UUID

/**
 * Bidirectional JSON scoreboard sender over Google Cast's custom message bus
 * ([CAST_SCOREBOARD_NAMESPACE]).
 *
 * Works with ScoreDeck's Custom Web Receiver (`cast-receiver/`) without spinning up a
 * local VirtualDisplay or LAN HTTP server, eliminating photo-reload flicker on Chromecast
 * and Google TV.
 */
internal class CastMessageChannel {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeSession: CastSession? = null
    private var callbackSession: CastSession? = null
    private var retryRunnable: Runnable? = null
    private var gameSessionId: String = UUID.randomUUID().toString()
    private var gameIdentityKey: String? = null
    private var revision: Long = 0L
    private var latestMessage: CastSnapshotMessage? = null

    private val messageCallback = Cast.MessageReceivedCallback { _: CastDevice, namespace: String, raw: String ->
        if (namespace != CAST_SCOREBOARD_NAMESPACE) return@MessageReceivedCallback
        handleReceiverMessage(raw)
    }

    fun attach(session: CastSession) {
        val changed = activeSession?.sessionId != session.sessionId
        activeSession = session
        var newlyRegistered = false
        if (callbackSession !== session) {
            removeCallbackLocked()
            registerCallback(session)
            newlyRegistered = callbackSession === session
        }
        if (changed || newlyRegistered) {
            latestMessage?.let { sendSnapshot(session, it) }
        }
    }

    fun detach() {
        cancelRetry()
        removeCallbackLocked()
        activeSession = null
    }

    fun updatePayload(payload: CastSnapshotPayload) {
        val previous = latestMessage
        if (previous != null && previous.payload == payload) {
            return
        }
        val nextKey = payload.game?.let { "${it.gameTitle}|${it.groupName}" }
        if (nextKey != gameIdentityKey) {
            gameIdentityKey = nextKey
            gameSessionId = UUID.randomUUID().toString()
            revision = 0L
        }
        revision += 1L
        val message = CastSnapshotMessage(
            messageId = "$gameSessionId:$revision",
            gameSessionId = gameSessionId,
            revision = revision,
            payload = payload
        )
        val errors = CastProtocolCodec.validateSnapshot(message)
        if (errors.isNotEmpty()) {
            Log.e(TAG, "Refusing to store invalid Cast snapshot: $errors")
            return
        }
        latestMessage = message
        val session = activeSession
        if (session != null && session.isConnected) {
            sendSnapshot(session, message)
        }
    }

    private fun registerCallback(session: CastSession) {
        if (!session.isConnected) {
            Log.w(TAG, "Cast session is not ready for message callbacks")
            return
        }
        try {
            session.setMessageReceivedCallbacks(CAST_SCOREBOARD_NAMESPACE, messageCallback)
            callbackSession = session
        } catch (error: Exception) {
            Log.e(TAG, "Unable to register Cast message callback", error)
        }
    }

    private fun removeCallbackLocked() {
        val session = callbackSession ?: return
        callbackSession = null
        try {
            if (session.isConnected) {
                session.removeMessageReceivedCallbacks(CAST_SCOREBOARD_NAMESPACE)
            }
        } catch (error: Exception) {
            Log.d(TAG, "Unable to remove Cast message callback", error)
        }
    }

    private fun handleReceiverMessage(raw: String) {
        when (val decoded = CastProtocolCodec.decodeReceiverMessage(raw)) {
            is CastReadyMessage -> {
                Log.i(
                    TAG,
                    "Cast receiver ready (instance=${decoded.receiverInstanceId}, build=${decoded.receiverBuildId})"
                )
                resendLatestSnapshot()
            }

            is CastSnapshotRequestMessage -> {
                Log.d(TAG, "Cast receiver requested snapshot (reason=${decoded.reason})")
                resendLatestSnapshot()
            }

            is CastDiagnosticMessage -> {
                Log.w(
                    TAG,
                    "Receiver diagnostic ${decoded.severity}/${decoded.code}: ${decoded.details.orEmpty()}"
                )
            }

            null -> {
                Log.w(TAG, "Ignoring malformed or unsupported receiver message")
            }
        }
    }

    private fun resendLatestSnapshot() {
        val session = activeSession ?: return
        val message = latestMessage ?: return
        if (!session.isConnected) {
            Log.w(TAG, "Cast session disconnected before snapshot delivery")
            return
        }
        sendSnapshot(session, message)
    }

    private fun sendSnapshot(
        session: CastSession,
        message: CastSnapshotMessage,
        attempt: Int = 0
    ) {
        if (!session.isConnected) {
            Log.w(TAG, "Cast session disconnected before snapshot delivery")
            return
        }
        val errors = CastProtocolCodec.validateSnapshot(message)
        if (errors.isNotEmpty()) {
            Log.e(TAG, "Refusing to send invalid Cast snapshot: $errors")
            return
        }
        cancelRetry()
        val encoded = CastProtocolCodec.encodeSnapshot(message)
        try {
            session.sendMessage(CAST_SCOREBOARD_NAMESPACE, encoded).setResultCallback { status ->
                if (!status.isSuccess) {
                    Log.w(TAG, "Cast snapshot send failed with status ${status.statusCode}")
                    if (attempt < MAX_SEND_RETRIES) {
                        val delay = RETRY_BASE_MS shl attempt
                        val task = Runnable {
                            retryRunnable = null
                            if (activeSession === session &&
                                session.isConnected &&
                                latestMessage?.messageId == message.messageId
                            ) {
                                sendSnapshot(session, message, attempt + 1)
                            }
                        }
                        retryRunnable = task
                        mainHandler.postDelayed(task, delay)
                    }
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Unable to send Cast snapshot", error)
        }
    }

    private fun cancelRetry() {
        retryRunnable?.let { mainHandler.removeCallbacks(it) }
        retryRunnable = null
    }

    private companion object {
        const val TAG = "ScoreDeckCast"
        const val RETRY_BASE_MS = 700L
        const val MAX_SEND_RETRIES = 2
    }
}
