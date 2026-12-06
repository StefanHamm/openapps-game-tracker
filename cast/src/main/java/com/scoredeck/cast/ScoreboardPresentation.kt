package com.scoredeck.cast

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.google.android.gms.cast.CastDevice
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.Session
import com.google.android.gms.cast.framework.SessionManagerListener
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.ThemeMode
import com.scoredeck.core.ui.components.CastTvWaiting
import com.scoredeck.core.ui.theme.ScoreDeckTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Unified multi-protocol TV cast controller behind ScoreDeck's single Cast button:
 * - Wireless / wired secondary displays via [android.app.Presentation]
 * - Google Cast receivers via [CastScoreboardMirror]
 * - LG WebOS Smart TVs via SSAP WebSocket (launches the live web scoreboard)
 * - Samsung Tizen Smart TVs via Remote Control WebSocket (launches Samsung Internet)
 * - DLNA / UPnP MediaRenderers via AVTransport SOAP
 * - Web Browser / Companion URL (LAN HTTP + SSE + QR code for any TV, PC, or tablet)
 */
class CastDisplayController(
    private val activity: ComponentActivity
) : DefaultLifecycleObserver {

    private val displayManager =
        activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val mediaRouter = MediaRouter.getInstance(activity)
    private val castContext = runCatching { CastContext.getSharedInstance(activity) }.getOrNull()
    private val selector = MediaRouteSelector.Builder()
        .addControlCategory(MediaControlIntent.CATEGORY_LIVE_VIDEO)
        .apply {
            castContext?.mergedSelector?.let { addSelector(it) }
        }
        .build()

    private val tvContent: MutableState<(@Composable () -> Unit)?> = mutableStateOf(null)

    private val _uiState = MutableStateFlow(CastUiState())
    val uiState: StateFlow<CastUiState> = _uiState.asStateFlow()

    private val streamHost = ScoreboardStreamHost(activity, displayManager, tvContent)
    private val mirror = CastScoreboardMirror(streamHost)
    private val messageChannel = CastMessageChannel()
    private val useCustomCastReceiver: Boolean =
        ScoreDeckCastOptionsProvider.isCustomReceiverConfigured()

    private val ssdpDiscovery = SsdpDiscovery(activity) { devices ->
        ssdpDevices = devices
        publish()
    }

    private val dlnaClient = DlnaCastClient(streamHost) { connected, connecting ->
        dlnaConnected = connected
        dlnaConnecting = connecting
        if (!connected && !connecting && activeDlnaDevice != null) {
            activeDlnaDevice = null
            wantsCast = false
            stopStreamHostIfUnused()
        }
        publish()
    }

    private val webOsClient = LgWebOsCastClient(
        context = activity,
        streamHost = streamHost,
        onStateChanged = { connected, connecting, awaitingPairing ->
            webOsConnected = connected
            webOsConnecting = connecting
            webOsAwaitingPairing = awaitingPairing
            publish()
        },
        onFailed = {
            val failed = activeWebOsDevice
            activeWebOsDevice = null
            webOsConnected = false
            webOsConnecting = false
            webOsAwaitingPairing = false
            // If the LG TV also exposes DLNA AVTransport, fall back cleanly.
            val fallbackUrl = failed?.dlnaControlUrl
            if (failed != null && fallbackUrl != null && wantsCast) {
                activeDlnaDevice = failed
                dlnaClient.start(fallbackUrl, failed.host)
            } else {
                wantsCast = false
                stopStreamHostIfUnused()
            }
            publish()
        }
    )

    private val samsungTizenClient = SamsungTizenCastClient(
        context = activity,
        streamHost = streamHost,
        onStateChanged = { connected, connecting, awaitingPairing ->
            samsungTizenConnected = connected
            samsungTizenConnecting = connecting
            samsungTizenAwaitingPairing = awaitingPairing
            publish()
        },
        onFailed = {
            val failed = activeSamsungTizenDevice
            activeSamsungTizenDevice = null
            samsungTizenConnected = false
            samsungTizenConnecting = false
            samsungTizenAwaitingPairing = false
            // If the Samsung TV also exposes DLNA AVTransport, fall back cleanly.
            val fallbackUrl = failed?.dlnaControlUrl
            if (failed != null && fallbackUrl != null && wantsCast) {
                activeDlnaDevice = failed
                dlnaClient.start(fallbackUrl, failed.host)
            } else {
                wantsCast = false
                stopStreamHostIfUnused()
            }
            publish()
        }
    )

    private var savedStateRestored = false
    private var listening = false
    private var activeScan = false
    private var awaitingConnect = false
    private var wantsCast = false
    private var wantsWebCast = false
    private var connectedRouteId: String? = null
    private var connectedDisplayId: Int? = null
    private var activeDlnaDevice: NetworkTvDevice? = null
    private var activeWebOsDevice: NetworkTvDevice? = null
    private var activeSamsungTizenDevice: NetworkTvDevice? = null
    private var ssdpDevices: List<NetworkTvDevice> = emptyList()
    private var presentation: ScoreboardPresentation? = null
    private var dismissingPresentation = false
    private var hasGoogleCastSession = false
    private var activeCastSession: CastSession? = null
    private var dlnaConnected = false
    private var dlnaConnecting = false
    private var webOsConnected = false
    private var webOsConnecting = false
    private var webOsAwaitingPairing = false
    private var samsungTizenConnected = false
    private var samsungTizenConnecting = false
    private var samsungTizenAwaitingPairing = false

    init {
        runCatching {
            activity.savedStateRegistry.unregisterSavedStateProvider(SAVED_STATE_KEY)
            activity.savedStateRegistry.registerSavedStateProvider(SAVED_STATE_KEY) {
                Bundle().apply {
                    putBoolean(KEY_PREVIEW_OPEN, _uiState.value.isBigScreenPreviewOpen)
                }
            }
        }
        restoreSavedStateIfReady()
    }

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
                stopNetworkTvClients()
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
            if (connectedRouteId != null && connectedDisplayId == null && presentation == null) {
                wantsCast = false
                connectedRouteId = null
            }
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

    override fun onCreate(owner: LifecycleOwner) {
        restoreSavedStateIfReady()
    }

    override fun onStart(owner: LifecycleOwner) {
        restoreSavedStateIfReady()
        start()
    }

    override fun onStop(owner: LifecycleOwner) {
        stop()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        if (!activity.isChangingConfigurations) {
            disconnect()
        }
    }

    fun setTvContent(content: @Composable () -> Unit) {
        tvContent.value = content
    }

    /**
     * Publishes structured scoreboard state for the Custom Web Receiver JSON channel
     * ([CAST_SCOREBOARD_NAMESPACE]). Safe to call on every recomposition — identical
     * snapshots are deduplicated inside [CastMessageChannel].
     */
    fun updateScoreboard(
        scoreboard: CastScoreboardState?,
        waitingTitle: String = ""
    ) {
        val payload = buildCastSnapshotPayloadForContext(
            context = activity,
            scoreboard = scoreboard,
            waitingTitle = waitingTitle
        )
        messageChannel.updatePayload(payload)
        if (streamHost.isRunning) {
            streamHost.notifyContentChanged(invalidateWindow = true)
        }
    }

    fun openSheet() {
        setSheetOpen(true)
    }

    fun dismissSheet() {
        awaitingConnect = false
        setSheetOpen(false)
    }

    fun openBigScreenPreview() {
        dismissSheet()
        _uiState.update { it.copy(isBigScreenPreviewOpen = true) }
    }

    fun closeBigScreenPreview() {
        _uiState.update { it.copy(isBigScreenPreviewOpen = false) }
    }

    fun setSheetOpen(open: Boolean) {
        val scanChanged = activeScan != open
        activeScan = open
        if (scanChanged && listening) {
            mediaRouter.addCallback(selector, routeCallback, callbackFlags())
            if (open) {
                ssdpDiscovery.startScan()
            } else {
                ssdpDiscovery.stopScan()
            }
        }
        publish()
    }

    fun startWebCast() {
        wantsWebCast = true
        if (listening && !streamHost.ensureStarted()) {
            wantsWebCast = false
        }
        publish()
    }

    fun stopWebCast() {
        wantsWebCast = false
        stopStreamHostIfUnused()
        publish()
    }

    fun start() {
        if (listening) return
        listening = true
        displayManager.registerDisplayListener(displayListener, null)
        mediaRouter.addCallback(selector, routeCallback, callbackFlags())
        if (activeScan) {
            ssdpDiscovery.startScan()
        }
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
        ssdpDiscovery.stopScan()
        mirror.stop()
        messageChannel.detach()
        dlnaClient.stop()
        webOsClient.stop()
        samsungTizenClient.stop()
        streamHost.stop()
        dismissPresentation()
        displayManager.unregisterDisplayListener(displayListener)
        mediaRouter.removeCallback(routeCallback)
        castContext?.sessionManager?.removeSessionManagerListener(sessionListener, Session::class.java)
    }

    fun connect(screenId: String) {
        awaitingConnect = true
        when {
            screenId.startsWith(ROUTE_PREFIX) -> {
                val routeId = screenId.removePrefix(ROUTE_PREFIX)
                val route = mediaRouter.routes.firstOrNull { it.id == routeId } ?: return
                stopNetworkTvClients()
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
                stopNetworkTvClients()
                wantsCast = true
                connectedRouteId = null
                connectedDisplayId = displayId
                if (previousRoute != null && mediaRouter.selectedRoute.id == previousRoute) {
                    mediaRouter.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
                }
            }

            screenId.startsWith(LG_WEBOS_PREFIX) -> {
                val device = ssdpDevices.firstOrNull { it.id == screenId } ?: return
                unselectActiveMediaRoute()
                stopNetworkTvClients()
                dismissPresentation()
                wantsCast = true
                connectedRouteId = null
                connectedDisplayId = null
                activeWebOsDevice = device
                webOsClient.start(device.host)
            }

            screenId.startsWith(SAMSUNG_TIZEN_PREFIX) -> {
                val device = ssdpDevices.firstOrNull { it.id == screenId } ?: return
                unselectActiveMediaRoute()
                stopNetworkTvClients()
                dismissPresentation()
                wantsCast = true
                connectedRouteId = null
                connectedDisplayId = null
                activeSamsungTizenDevice = device
                samsungTizenClient.start(device.host)
            }

            screenId.startsWith(DLNA_PREFIX) -> {
                val device = ssdpDevices.firstOrNull { it.id == screenId } ?: return
                val controlUrl = device.dlnaControlUrl ?: return
                unselectActiveMediaRoute()
                stopNetworkTvClients()
                dismissPresentation()
                wantsCast = true
                connectedRouteId = null
                connectedDisplayId = null
                activeDlnaDevice = device
                dlnaClient.start(controlUrl, device.host)
            }

            else -> {
                awaitingConnect = false
                return
            }
        }
        syncCastOutput()
    }

    fun disconnect() {
        awaitingConnect = false
        wantsCast = false
        wantsWebCast = false
        unselectActiveMediaRoute()
        connectedRouteId = null
        connectedDisplayId = null
        stopNetworkTvClients()
        syncCastOutput()
    }

    private fun unselectActiveMediaRoute() {
        val routeId = connectedRouteId
        if (routeId != null && mediaRouter.selectedRoute.id == routeId) {
            mediaRouter.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
        }
    }

    private fun stopNetworkTvClients() {
        activeDlnaDevice = null
        activeWebOsDevice = null
        activeSamsungTizenDevice = null
        dlnaConnected = false
        dlnaConnecting = false
        webOsConnected = false
        webOsConnecting = false
        webOsAwaitingPairing = false
        samsungTizenConnected = false
        samsungTizenConnecting = false
        samsungTizenAwaitingPairing = false
        dlnaClient.stop()
        webOsClient.stop()
        samsungTizenClient.stop()
    }

    private fun stopStreamHostIfUnused() {
        val castNeedsStream = !useCustomCastReceiver && connectedCastSession() != null
        val needsStream = wantsWebCast ||
            (wantsCast && (
                castNeedsStream ||
                    activeDlnaDevice != null ||
                    activeWebOsDevice != null ||
                    activeSamsungTizenDevice != null
                ))
        if (!needsStream) {
            streamHost.stop()
        }
    }

    private fun restoreSavedStateIfReady() {
        if (savedStateRestored || !activity.savedStateRegistry.isRestored) return
        savedStateRestored = true
        val saved = runCatching {
            activity.savedStateRegistry.consumeRestoredStateForKey(SAVED_STATE_KEY)
        }.getOrNull() ?: return
        val previewOpen = saved.getBoolean(KEY_PREVIEW_OPEN, false)
        if (previewOpen) {
            _uiState.update { it.copy(isBigScreenPreviewOpen = true) }
        }
    }

    private fun rememberCastSession(session: Session?) {
        activeCastSession = session as? CastSession
    }

    private fun isMirrorDisplayEvent(displayId: Int): Boolean {
        return streamHost.ignoreDisplayCallbacks || displayId == streamHost.displayId
    }

    private fun syncCastOutput() {
        if (!listening) {
            dismissPresentation()
            mirror.stop()
            messageChannel.detach()
            streamHost.stop()
            publish()
            return
        }
        if (wantsWebCast) {
            if (!streamHost.ensureStarted()) {
                wantsWebCast = false
            }
        }
        if (!wantsCast) {
            dismissPresentation()
            mirror.stop()
            messageChannel.detach()
            CastTaskRemovalService.stop(activity)
            stopNetworkTvClients()
            stopStreamHostIfUnused()
            publish()
            return
        }
        if (activeWebOsDevice != null || activeSamsungTizenDevice != null || activeDlnaDevice != null) {
            dismissPresentation()
            mirror.stop()
            messageChannel.detach()
            CastTaskRemovalService.stop(activity)
            publish()
            return
        }
        val castSession = connectedCastSession()
        if (castSession != null) {
            dismissPresentation()
            CastTaskRemovalService.start(activity)
            if (useCustomCastReceiver) {
                mirror.stop()
                stopStreamHostIfUnused()
                messageChannel.attach(castSession)
            } else {
                messageChannel.detach()
                mirror.start(castSession)
            }
            publish()
            return
        }
        messageChannel.detach()
        CastTaskRemovalService.stop(activity)
        val display = resolveDisplay()
        val mirrorId = streamHost.displayId
        if (display != null &&
            display.isValid &&
            display.displayId != Display.DEFAULT_DISPLAY &&
            display.displayId != mirrorId
        ) {
            mirror.stop()
            stopStreamHostIfUnused()
            showPresentation(display)
        } else {
            dismissPresentation()
            mirror.stop()
            stopStreamHostIfUnused()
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
        val screens = currentScreens()
        if (awaitingConnect && screens.any { it.isConnected }) {
            awaitingConnect = false
            if (activeScan) {
                activeScan = false
                if (listening) {
                    mediaRouter.addCallback(selector, routeCallback, callbackFlags())
                    ssdpDiscovery.stopScan()
                }
            }
        }
        val castingActive = wantsCast && (
            presentation?.isShowing == true ||
                hasGoogleCastSession ||
                dlnaConnected ||
                webOsConnected ||
                samsungTizenConnected
            )
        val webUrl = if (wantsWebCast && streamHost.isRunning) streamHost.baseUrl() else null
        _uiState.update { current ->
            current.copy(
                externalDisplays = screens,
                isCastingToDisplay = castingActive,
                isSheetOpen = activeScan,
                webCastUrl = webUrl,
                isWebCastActive = wantsWebCast && webUrl != null
            )
        }
    }

    private fun currentScreens(): List<ExternalDisplayInfo> {
        val rawRoutes = mediaRouter.routes.filter { it.isCastCandidateRoute() }
        val routes = deduplicateCastRoutes(rawRoutes) { route ->
            runCatching { CastDevice.getFromBundle(route.extras)?.deviceId }.getOrNull()
        }
        val routeDisplayIds = routes.mapNotNull { it.presentationDisplay?.displayId }.toSet()
        val routeNames = routes.map { it.name.trim().lowercase() }.toSet()

        val routeScreens = routes.map { route ->
            val selected = wantsCast && route.id == connectedRouteId
            val isCastRoute = route.isGoogleCastRoute()
            val connecting = if (isCastRoute) {
                selected && !hasGoogleCastSession
            } else {
                selected &&
                    presentation == null &&
                    route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING
            }
            val connected = if (isCastRoute) {
                selected && hasGoogleCastSession
            } else {
                selected && !connecting &&
                    (presentation != null ||
                        route.isSelected ||
                        route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTED)
            }
            val routeHost = runCatching {
                CastDevice.getFromBundle(route.extras)?.inetAddress?.hostAddress
            }.getOrNull()
            ExternalDisplayInfo(
                id = ROUTE_PREFIX + route.id,
                name = route.name,
                isConnected = connected,
                isConnecting = connecting,
                transport = if (isCastRoute) CastTransport.GOOGLE_CAST else CastTransport.PRESENTATION,
                hostAddress = routeHost
            )
        }

        val builtInDisplayIds = builtInDisplayIds()
        val displays = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .filter { it.displayId != Display.DEFAULT_DISPLAY }
            .filter { it.displayId !in builtInDisplayIds }
            .filter { streamHost.displayId == null || it.displayId != streamHost.displayId }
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
                    isConnecting = false,
                    transport = CastTransport.PRESENTATION
                )
            }

        val networkScreens = ssdpDevices.map { device ->
            val isWebOsSelected = activeWebOsDevice?.id == device.id
            val isSamsungSelected = activeSamsungTizenDevice?.id == device.id
            val isDlnaSelected = activeDlnaDevice?.id == device.id
            ExternalDisplayInfo(
                id = device.id,
                name = device.name,
                isConnected = (isWebOsSelected && webOsConnected) ||
                    (isSamsungSelected && samsungTizenConnected) ||
                    (isDlnaSelected && dlnaConnected),
                isConnecting = (isWebOsSelected && webOsConnecting) ||
                    (isSamsungSelected && samsungTizenConnecting) ||
                    (isDlnaSelected && dlnaConnecting),
                transport = device.transport,
                isAwaitingPairing = (isWebOsSelected && webOsAwaitingPairing) ||
                    (isSamsungSelected && samsungTizenAwaitingPairing),
                hostAddress = device.host
            )
        }

        return routeScreens + displays + networkScreens
    }

    private fun builtInDisplayIds(): Set<Int> {
        if (Build.VERSION.SDK_INT < 36) return emptySet()
        return runCatching {
            displayManager
                .getDisplays(DISPLAY_CATEGORY_BUILT_IN_DISPLAYS)
                .map { it.displayId }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private fun callbackFlags(): Int {
        var flags = MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY
        if (activeScan) {
            flags = flags or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
        }
        return flags
    }

    @Suppress("DEPRECATION")
    private fun MediaRouter.RouteInfo.isGoogleCastRoute(): Boolean {
        val castSelector = castContext?.mergedSelector
        val categories = buildList {
            for (filter in controlFilters) {
                for (index in 0 until filter.countCategories()) {
                    add(filter.getCategory(index))
                }
            }
        }
        val hasCastDeviceExtra = runCatching { CastDevice.getFromBundle(extras) != null }
            .getOrDefault(false)
        return isGoogleCastRouteMetadata(
            matchesCastSelector = castSelector != null && matchesSelector(castSelector),
            hasCastDeviceExtra = hasCastDeviceExtra,
            categories = categories,
            routeId = id,
            providerPackageName = runCatching { provider.packageName }.getOrNull()
        )
    }

    @Suppress("DEPRECATION")
    private fun MediaRouter.RouteInfo.isCastCandidateRoute(): Boolean {
        val castDevice = runCatching { CastDevice.getFromBundle(extras) }.getOrNull()
        val hasVideoOut = castDevice?.hasCapability(CastDevice.CAPABILITY_VIDEO_OUT) == true
        val isMultizoneGroup =
            castDevice?.hasCapability(CastDevice.CAPABILITY_MULTIZONE_GROUP) == true
        return isVisualCastRoute(
            isEnabled = isEnabled,
            isDefault = isDefault,
            isBluetooth = isBluetooth,
            name = name,
            deviceType = deviceType,
            matchesSelector = matchesSelector(selector),
            isGoogleCastRoute = isGoogleCastRoute(),
            hasCastDevice = castDevice != null,
            hasVideoOutCapability = hasVideoOut,
            isMultizoneAudioGroup = isMultizoneGroup,
            hasPresentationDisplay = presentationDisplay != null
        )
    }

    private companion object {
        const val ROUTE_PREFIX = "route:"
        const val DISPLAY_PREFIX = "display:"
        const val LG_WEBOS_PREFIX = "lgwebos:"
        const val SAMSUNG_TIZEN_PREFIX = "samsungtizen:"
        const val DLNA_PREFIX = "dlna:"
        const val SAVED_STATE_KEY = "scoredeck_cast_state"
        const val KEY_PREVIEW_OPEN = "preview_open"
        const val DISPLAY_CATEGORY_BUILT_IN_DISPLAYS =
            "android.hardware.display.category.BUILT_IN_DISPLAYS"
    }
}

internal fun normalizeCastDeviceId(rawDeviceId: String?): String? {
    val trimmed = rawDeviceId?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return trimmed.removePrefix(CAST_NEARBY_PREFIX)
}

internal fun <T> deduplicateCastRoutes(
    routes: List<T>,
    deviceIdOf: (T) -> String?
): List<T> {
    val seenDeviceIds = HashSet<String>()
    val result = ArrayList<T>(routes.size)
    for (route in routes) {
        val key = normalizeCastDeviceId(deviceIdOf(route))
        if (key == null || seenDeviceIds.add(key)) {
            result += route
        }
    }
    return result
}

private const val CAST_NEARBY_PREFIX = "__cast_nearby__"

internal fun isVisualCastRoute(
    isEnabled: Boolean,
    isDefault: Boolean,
    isBluetooth: Boolean,
    name: String,
    deviceType: Int,
    matchesSelector: Boolean,
    isGoogleCastRoute: Boolean,
    hasCastDevice: Boolean,
    hasVideoOutCapability: Boolean,
    isMultizoneAudioGroup: Boolean,
    hasPresentationDisplay: Boolean
): Boolean {
    if (!isEnabled || isDefault || isBluetooth) return false
    if (name.isBlank()) return false
    if (isMultizoneAudioGroup) return false
    if (hasCastDevice) {
        // Audio-only Cast speakers (Nest Mini/Audio, Google Home, Cast speakers/soundbars)
        // advertise AUDIO_OUT without VIDEO_OUT; a scoreboard requires a screen.
        return hasVideoOutCapability
    }
    if (deviceType == MediaRouter.RouteInfo.DEVICE_TYPE_REMOTE_SPEAKER ||
        deviceType == MediaRouter.RouteInfo.DEVICE_TYPE_GROUP
    ) {
        return false
    }
    if (hasPresentationDisplay) return true
    if (matchesSelector || isGoogleCastRoute) return true
    return when (deviceType) {
        MediaRouter.RouteInfo.DEVICE_TYPE_TV -> true
        else -> name.contains("chromecast", ignoreCase = true) ||
            name.contains("google tv", ignoreCase = true) ||
            name.contains("android tv", ignoreCase = true)
    }
}

internal fun isGoogleCastRouteMetadata(
    matchesCastSelector: Boolean,
    hasCastDeviceExtra: Boolean,
    categories: Iterable<String>,
    routeId: String,
    providerPackageName: String?
): Boolean {
    if (matchesCastSelector || hasCastDeviceExtra) return true
    if (categories.any { category ->
            category == MediaControlIntent.CATEGORY_REMOTE_PLAYBACK ||
                category.startsWith(GOOGLE_CAST_CATEGORY_PREFIX)
        }
    ) {
        return true
    }
    if (routeId.contains("CastMediaRouteProviderService", ignoreCase = true)) return true
    if (providerPackageName == GMS_PACKAGE_NAME) return true
    return false
}

private const val GOOGLE_CAST_CATEGORY_PREFIX = "com.google.android.gms.cast.CATEGORY_CAST"
private const val GMS_PACKAGE_NAME = "com.google.android.gms"

internal class ScoreboardPresentation(
    private val host: ComponentActivity,
    display: Display,
    private val contentState: MutableState<(@Composable () -> Unit)?>,
    private val onDrawCallback: (() -> Unit)? = null
) : android.app.Presentation(host, display) {

    private var rootComposeView: ComposeView? = null
    private val drawListener = ViewTreeObserver.OnDrawListener {
        onDrawCallback?.invoke()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        super.onCreate(savedInstanceState)
        window?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(android.graphics.Color.parseColor("#0C1017"))
        )
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window?.decorView?.setPadding(0, 0, 0, 0)

        val composeView = ComposeView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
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
        rootComposeView = composeView
        setContentView(composeView)
        if (onDrawCallback != null) {
            composeView.viewTreeObserver.addOnDrawListener(drawListener)
        }
        window?.let { win ->
            win.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            WindowCompat.setDecorFitsSystemWindows(win, false)
            WindowInsetsControllerCompat(win, win.decorView).apply {
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    override fun onStop() {
        val view = rootComposeView
        if (onDrawCallback != null && view != null) {
            val vto = view.viewTreeObserver
            if (vto.isAlive) {
                vto.removeOnDrawListener(drawListener)
            }
        }
        super.onStop()
    }
}
