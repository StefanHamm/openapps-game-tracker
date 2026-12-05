package com.scoredeck.cast

import android.content.Context
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.LaunchOptions
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions

/**
 * Configures Google Cast for ScoreDeck.
 *
 * When a Custom Web Receiver Application ID is supplied via `scoredeck.castReceiverAppId`
 * (in `gradle.properties`, `local.properties`, or `-Pscoredeck.castReceiverAppId=...`),
 * ScoreDeck launches that Custom Web Receiver and streams structured JSON scoreboard snapshots
 * over [CAST_SCOREBOARD_NAMESPACE].
 *
 * When no custom App ID is configured, ScoreDeck automatically falls back to Google's Default
 * Media Receiver (`CC1AD845`) using [CastScoreboardMirror].
 */
class ScoreDeckCastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        val customConfigured = isCustomReceiverConfigured()
        val appId = resolveCastReceiverAppId()
        val launchOptions = LaunchOptions.Builder()
            .setRelaunchIfRunning(customConfigured)
            .build()
        val builder = CastOptions.Builder()
            .setReceiverApplicationId(appId)
            .setLaunchOptions(launchOptions)
            .setStopReceiverApplicationWhenEndingSession(true)
            .setResumeSavedSession(true)
            .setEnableReconnectionService(false)
        if (customConfigured) {
            builder.setCastMediaOptions(
                CastMediaOptions.Builder()
                    .setNotificationOptions(null)
                    .build()
            )
        }
        return builder.build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null

    companion object {
        fun isCustomReceiverConfigured(
            configuredAppId: String = BuildConfig.CAST_RECEIVER_APP_ID
        ): Boolean = configuredAppId.trim().isNotEmpty()

        fun resolveCastReceiverAppId(
            configuredAppId: String = BuildConfig.CAST_RECEIVER_APP_ID
        ): String {
            val trimmed = configuredAppId.trim()
            return if (trimmed.isNotEmpty()) {
                trimmed
            } else {
                CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
            }
        }
    }
}
