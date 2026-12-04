package com.scoredeck.core.cast

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.Session
import com.google.android.gms.cast.framework.SessionManagerListener
import com.scoredeck.core.model.ExternalDisplayInfo
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.theme.ScoreDeckTheme

/**
 * Finds TVs and wireless displays from inside the app and shows the game's TV
 * scoreboard on the one the player picks. Does not open system cast settings.
 *
 * A wireless display that exposes a second screen gets a live [android.app.Presentation].
 * A Google Cast device does not, so [CastScoreboardMirror] sends the same scoreboard
 * to the TV as a still image that refreshes when the scores change.
 */
class CastDisplayController(
    private val activity: ComponentActivity,
    private val onScreensChanged: (List<ExternalDisplayInfo>) -> Unit,
    private val onCastingChanged: (Boolean) -> Unit
) {
    private val displayManager =
        activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val mediaRouter = MediaRouter.getInstance(activity)
    private val selector = MediaRouteSelector.Builder()
        .addControlCategory(MediaControlIntent.CATEGORY_LIVE_VIDEO)
        .build()
    private val castContext = runCatching { CastContext.getSharedInstance(activity) }.getOrNull()

    private val tvContent: MutableState<(@Composable () -> Unit)?> = mutableStateOf(null)

    private var listening = false
    private var activeScan = false
    private var wantsCast = false
    private var connectedRouteId: String? = null
    private var connectedDisplayId: Int? = null
    private var presentation: ScoreboardPresentation? = null
    private val mirror = CastScoreboardMirror(activity, displayManager, tvContent)
    private var dismissingPresentation = false
    private var lastCastingReported: Boolean? = null
    private var hasGoogleCastSession = false
    private var activeCastSession: CastSession? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            if (isMirrorDisplayEvent(displayId)) return
            syncCastOutput()
        }

        override fun onDisplayRemoved(displayId: Int) {
            if (isMirrorDisplayEvent(displayId)) return
            if (presentation?.display?.displayId == displayId) {
                dismissPresentation()
            }
            if (connectedDisplayId == displayId && connectedRouteId == null) {
                wantsCast = false
                connectedDisplayId = null
            }
            syncCastOutput()
        }

        override fun onDisplayChanged(displayId: Int) {
            if (isMirrorDisplayEvent(displayId)) return
            syncCastOutput()
        }
    }

    private val routeCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = syncCastOutput()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) {
            if (route.id == connectedRouteId) {
                connectedRouteId = null
                wantsCast = false
                dismissPresentation()
            }
            syncCastOutput()
        }

        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = syncCastOutput()

        override fun onRouteSelected(
            router: MediaRouter,
            route: MediaRouter.RouteInfo,
            reason: Int
        ) {
            if (route.isCastCandidateRoute()) {
                wantsCast = true
                connectedRouteId = route.id
                connectedDisplayId = null
            }
            syncCastOutput()
        }

        override fun onRouteUnselected(
            router: MediaRouter,
            route: MediaRouter.RouteInfo,
            reason: Int
        ) {
            if (route.id == connectedRouteId) {
                connectedRouteId = null
                wantsCast = false
                dismissPresentation()
            }
            syncCastOutput()
        }
    }

    private val sessionListener = object : SessionManagerListener<Session> {
        override fun onSessionStarting(session: Session) = Unit

        override fun onSessionStarted(session: Session, sessionId: String) {
            rememberCastSession(session)
            hasGoogleCastSession = true
            syncCastOutput()
        }

        override fun onSessionStartFailed(session: Session, error: Int) {
            rememberCastSession(null)
            hasGoogleCastSession = false
            syncCastOutput()
        }

        override fun onSessionEnding(session: Session) = Unit

        override fun onSessionEnded(session: Session, error: Int) {
            rememberCastSession(null)
            hasGoogleCastSession = false
            if (connectedRouteId != null && connectedDisplayId == null) {
                wantsCast = false
                connectedRouteId = null
            }
            syncCastOutput()
        }

        override fun onSessionResuming(session: Session, sessionId: String) = Unit

        override fun onSessionResumed(session: Session, wasSuspended: Boolean) {
            rememberCastSession(session)
            hasGoogleCastSession = true
            syncCastOutput()
        }

        override fun onSessionResumeFailed(session: Session, error: Int) {
            rememberCastSession(null)
            hasGoogleCastSession = false
            syncCastOutput()
        }

        override fun onSessionSuspended(session: Session, reason: Int) {
            hasGoogleCastSession = false
            syncCastOutput()
        }
    }

    fun setTvContent(content: @Composable () -> Unit) {
        tvContent.value = content
    }

    fun setSheetOpen(open: Boolean) {
        if (activeScan == open) return
        activeScan = open
        if (listening) {
            mediaRouter.addCallback(selector, routeCallback, callbackFlags())
            publish()
        }
    }

    fun start() {
        if (listening) return
        listening = true
        displayManager.registerDisplayListener(displayListener, null)
        mediaRouter.addCallback(selector, routeCallback, callbackFlags())
        castContext?.sessionManager?.let { manager ->
            manager.addSessionManagerListener(sessionListener, Session::class.java)
            activeCastSession = manager.currentCastSession
            hasGoogleCastSession = activeCastSession?.isConnected == true
        }
        restoreSelection()
        syncCastOutput()
    }

    fun stop() {
        if (!listening) return
        listening = false
        mirror.stop()
        dismissPresentation()
        displayManager.unregisterDisplayListener(displayListener)
        mediaRouter.removeCallback(routeCallback)
        castContext?.sessionManager?.removeSessionManagerListener(sessionListener, Session::class.java)
    }

    fun connect(screenId: String) {
        when {
            screenId.startsWith(ROUTE_PREFIX) -> {
                val routeId = screenId.removePrefix(ROUTE_PREFIX)
                val route = mediaRouter.routes.firstOrNull { it.id == routeId } ?: return
                wantsCast = true
                connectedRouteId = route.id
                connectedDisplayId = null
                if (!route.isSelected) {
                    mediaRouter.selectRoute(route)
                }
            }

            screenId.startsWith(DISPLAY_PREFIX) -> {
                val displayId = screenId.removePrefix(DISPLAY_PREFIX).toIntOrNull() ?: return
                val previousRoute = connectedRouteId
                wantsCast = true
                connectedRouteId = null
                connectedDisplayId = displayId
                if (previousRoute != null && mediaRouter.selectedRoute.id == previousRoute) {
                    mediaRouter.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
                }
            }

            else -> return
        }
        syncCastOutput()
    }

    fun disconnect() {
        val routeId = connectedRouteId
        wantsCast = false
        connectedRouteId = null
        connectedDisplayId = null
        if (routeId != null && mediaRouter.selectedRoute.id == routeId) {
            mediaRouter.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
        }
        syncCastOutput()
    }

    private fun rememberCastSession(session: Session?) {
        activeCastSession = session as? CastSession
    }

    private fun isMirrorDisplayEvent(displayId: Int): Boolean {
        return mirror.ignoreDisplayCallbacks || displayId == mirror.displayId
    }

    private fun syncCastOutput() {
        if (!listening || !wantsCast) {
            dismissPresentation()
            mirror.stop()
            publish()
            return
        }
        val castSession = connectedCastSession()
        if (castSession != null) {
            // Cast TVs do not host a Presentation. Push the scoreboard as an image.
            dismissPresentation()
            mirror.start(castSession)
            publish()
            return
        }
        val display = resolveDisplay()
        val mirrorId = mirror.displayId
        if (display != null &&
            display.isValid &&
            display.displayId != Display.DEFAULT_DISPLAY &&
            display.displayId != mirrorId
        ) {
            mirror.stop()
            showPresentation(display)
        } else {
            dismissPresentation()
            mirror.stop()
        }
        publish()
    }

    private fun connectedCastSession(): CastSession? {
        val current = castContext?.sessionManager?.currentCastSession
        if (current?.isConnected == true) return current
        return activeCastSession?.takeIf { it.isConnected }
    }

    private fun restoreSelection() {
        if (wantsCast) return
        val selected = mediaRouter.selectedRoute
        if (selected.isCastCandidateRoute()) {
            wantsCast = true
            connectedRouteId = selected.id
            connectedDisplayId = null
        }
    }

    private fun resolveDisplay(): Display? {
        connectedRouteId?.let { routeId ->
            mediaRouter.routes.firstOrNull { it.id == routeId }
                ?.presentationDisplay
                ?.let { return it }
        }
        val displayId = connectedDisplayId ?: return null
        return displayManager.getDisplay(displayId)
    }

    private fun showPresentation(display: Display) {
        val current = presentation
        if (current != null && current.display.displayId == display.displayId && current.isShowing) {
            return
        }
        dismissPresentation()
        val shown = runCatching {
            ScoreboardPresentation(activity, display, tvContent).also { it.show() }
        }.getOrNull() ?: return
        shown.setOnDismissListener {
            if (!dismissingPresentation && presentation === shown) {
                presentation = null
                if (connectedRouteId == null) {
                    wantsCast = false
                    connectedDisplayId = null
                }
                publish()
            }
        }
        presentation = shown
        publish()
    }

    private fun dismissPresentation() {
        val current = presentation ?: return
        dismissingPresentation = true
        current.dismiss()
        dismissingPresentation = false
        presentation = null
    }

    private fun publish() {
        onScreensChanged(currentScreens())
        val castingActive = wantsCast && (presentation?.isShowing == true || hasGoogleCastSession)
        if (lastCastingReported != castingActive) {
            lastCastingReported = castingActive
            onCastingChanged(castingActive)
        }
    }

    private fun currentScreens(): List<ExternalDisplayInfo> {
        val routes = mediaRouter.routes.filter { it.isCastCandidateRoute() }
        val routeDisplayIds = routes.mapNotNull { it.presentationDisplay?.displayId }.toSet()
        val routeNames = routes.map { it.name.trim().lowercase() }.toSet()

        val routeScreens = routes.map { route ->
            val selected = wantsCast && route.id == connectedRouteId
            val connecting = selected &&
                presentation == null &&
                !hasGoogleCastSession &&
                route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING
            val connected = selected && !connecting &&
                (presentation != null ||
                    hasGoogleCastSession ||
                    route.isSelected ||
                    route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTED)
            ExternalDisplayInfo(
                id = ROUTE_PREFIX + route.id,
                name = route.name,
                isConnected = connected,
                isConnecting = connecting
            )
        }

        val displays = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .filter { it.displayId != Display.DEFAULT_DISPLAY }
            .filter { mirror.displayId == null || it.displayId != mirror.displayId }
            .filter { it.displayId !in routeDisplayIds }
            .filter { it.name.trim().lowercase() !in routeNames }
            .map { display ->
                val selected = wantsCast &&
                    connectedRouteId == null &&
                    connectedDisplayId == display.displayId
                ExternalDisplayInfo(
                    id = DISPLAY_PREFIX + display.displayId,
                    name = display.name,
                    isConnected = selected && presentation != null,
                    isConnecting = false
                )
            }

        return routeScreens + displays
    }

    private fun callbackFlags(): Int {
        var flags = MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY
        if (activeScan) {
            flags = flags or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
        }
        return flags
    }

    @Suppress("DEPRECATION")
    private fun MediaRouter.RouteInfo.isCastCandidateRoute(): Boolean {
        if (!isEnabled || isDefault || isBluetooth) return false
        if (name.isBlank()) return false
        if (matchesSelector(selector)) return true
        if (controlFilters.any { it.hasCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK) }) return true
        return when (deviceType) {
            MediaRouter.RouteInfo.DEVICE_TYPE_TV -> true
            else -> name.contains("chromecast", ignoreCase = true) ||
                name.contains("google tv", ignoreCase = true) ||
                name.contains("android tv", ignoreCase = true)
        }
    }

    private companion object {
        const val ROUTE_PREFIX = "route:"
        const val DISPLAY_PREFIX = "display:"
    }
}

internal class ScoreboardPresentation(
    private val host: ComponentActivity,
    display: Display,
    private val contentState: MutableState<(@Composable () -> Unit)?>
) : android.app.Presentation(host, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(android.graphics.Color.parseColor("#0C1017"))
        )
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(host)
            setViewTreeViewModelStoreOwner(host)
            setViewTreeSavedStateRegistryOwner(host)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                ScoreDeckTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                    val content = contentState.value
                    if (content != null) {
                        content()
                    } else {
                        CastTvWaiting(title = "")
                    }
                }
            }
        }
        setContentView(composeView)
    }
}
