package com.scoredeck.cast

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManager
import com.google.android.gms.cast.framework.SessionManagerListener

/**
 * Lightweight foreground service kept alive while a Google Cast session is active so that
 * swiping the app out of Recents ([onTaskRemoved]) cleanly terminates the Cast session on the TV
 * instead of leaving an orphaned scoreboard.
 */
class CastTaskRemovalService : Service() {

    private var sessionListenerRegistered = false

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) = Unit
        override fun onSessionStarted(session: CastSession, sessionId: String) = Unit
        override fun onSessionStartFailed(session: CastSession, error: Int) {
            stopSelf()
        }

        override fun onSessionEnding(session: CastSession) = Unit
        override fun onSessionEnded(session: CastSession, error: Int) {
            stopSelf()
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = Unit
        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            stopSelf()
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        sessionManagerOrNull()?.let { manager ->
            runCatching {
                manager.addSessionManagerListener(sessionListener, CastSession::class.java)
                sessionListenerRegistered = true
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val currentSession = sessionManagerOrNull()?.currentCastSession
        if (currentSession == null || !currentSession.isConnected) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (error: Exception) {
            Log.w(TAG, "Unable to enter the foreground; task removal will not end the cast", error)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.d(TAG, "App task removed; ending the Cast session")
        try {
            sessionManagerOrNull()?.endCurrentSession(true)
        } catch (error: Exception) {
            Log.w(TAG, "Unable to end Cast session after task removal", error)
        }
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (sessionListenerRegistered) {
            sessionListenerRegistered = false
            runCatching {
                sessionManagerOrNull()?.removeSessionManagerListener(
                    sessionListener,
                    CastSession::class.java
                )
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun sessionManagerOrNull(): SessionManager? {
        return try {
            CastContext.getSharedInstance(applicationContext).sessionManager
        } catch (error: Exception) {
            Log.w(TAG, "Unable to access Cast session manager", error)
            null
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.cast_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val smallIcon = applicationInfo.icon.takeIf { it != 0 }
            ?: android.R.drawable.stat_sys_data_bluetooth
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(smallIcon)
            .setContentTitle(getString(R.string.cast_notification_title))
            .setContentText(getString(R.string.cast_notification_text))
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .apply {
                if (contentIntent != null) setContentIntent(contentIntent)
            }
            .build()
    }

    companion object {
        private const val TAG = "CastTaskRemoval"
        private const val CHANNEL_ID = "cast_scoreboard"
        private const val NOTIFICATION_ID = 4701

        fun start(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, CastTaskRemovalService::class.java)
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (error: Exception) {
                Log.w(TAG, "Unable to start Cast lifecycle service", error)
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            runCatching {
                appContext.stopService(Intent(appContext, CastTaskRemovalService::class.java))
            }
        }
    }
}
