package com.samsungsecondscreen.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter

/**
 * Monitors native Android Wireless Screencast / Smart View / Miracast / USB-C / HDMI secondary
 * displays using official AndroidX [MediaRouter] + [DisplayManager] (`displayId != DEFAULT_DISPLAY`).
 *
 * Strictly avoids calling `Presentation.show()` from a Service or ApplicationContext (which fails
 * with `OplusViewRootImplHooks$ColorW -- the specified display can not be found` on ColorOS/Android 14+).
 */
class VirtualDisplayController(
    private val context: Context,
    private val onDisplayChanged: (
        displayId: Int?,
        displayName: String?,
        width: Int,
        height: Int,
        refreshHz: Int
    ) -> Unit,
    private val onRoutesChanged: (List<CastRouteItem>) -> Unit = {},
    private val onError: (String) -> Unit = {}
) {
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val platformRouter = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? android.media.MediaRouter
    private val androidxRouter: MediaRouter? = runCatching { MediaRouter.getInstance(context) }.getOrNull()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val routeSelector = MediaRouteSelector.Builder()
        .addControlCategory(MediaControlIntent.CATEGORY_LIVE_VIDEO)
        .addControlCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK)
        .build()

    private var listening = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshAll()
        override fun onDisplayRemoved(displayId: Int) = refreshAll()
        override fun onDisplayChanged(displayId: Int) = refreshAll()
    }

    private val androidxCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshAll()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshAll()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshAll()
        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshAll()
        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshAll()
        override fun onRoutePresentationDisplayChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshAll()
    }

    fun startMonitoring() {
        if (listening) {
            refreshAll()
            return
        }
        listening = true
        displayManager.registerDisplayListener(displayListener, mainHandler)
        runOnMain {
            runCatching {
                androidxRouter?.addCallback(
                    routeSelector,
                    androidxCallback,
                    MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
                )
            }
            refreshAll()
        }
    }

    fun stopMonitoring() {
        if (!listening) return
        listening = false
        displayManager.unregisterDisplayListener(displayListener)
        runOnMain {
            runCatching { androidxRouter?.removeCallback(androidxCallback) }
            onDisplayChanged(null, null, 1920, 1080, 60)
        }
    }

    fun selectCastRoute(routeId: String): Boolean {
        val router = androidxRouter ?: return false
        val target = router.routes.firstOrNull { it.id == routeId } ?: return false
        return runCatching {
            router.selectRoute(target)
            true
        }.onFailure { err ->
            onError("Could not switch cast route: ${err.message}")
        }.getOrDefault(false)
    }

    fun disconnectCastRoute() {
        runOnMain {
            runCatching {
                androidxRouter?.unselect(MediaRouter.UNSELECT_REASON_DISCONNECTED)
            }
            refreshAll()
        }
    }

    private fun resolveExternalDisplay(): Pair<Display, String>? {
        // 1. Check platform live-video MediaRouter route first for friendly TV name
        val route = runCatching {
            platformRouter?.getSelectedRoute(android.media.MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
        }.getOrNull()
        val routeDisplay = route?.presentationDisplay
        if (routeDisplay != null && routeDisplay.displayId != Display.DEFAULT_DISPLAY) {
            val friendlyName = route.name?.toString()?.takeIf { it.isNotBlank() }
                ?: routeDisplay.name
                ?: "Samsung Wireless Display"
            return routeDisplay to friendlyName
        }

        // 2. Check all external displays (per Android Connected Displays guide: covers Miracast, Smart View, USB-C, HDMI)
        val presentationDisplay = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        if (presentationDisplay != null) {
            return presentationDisplay to (presentationDisplay.name ?: "External TV Display")
        }

        val anyExternal = displayManager.displays
            .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        if (anyExternal != null) {
            return anyExternal to (anyExternal.name ?: "External TV Display")
        }
        return null
    }

    private fun snapshotCastRoutes(): List<CastRouteItem> {
        val router = androidxRouter ?: return emptyList()
        return runCatching {
            router.routes
                .filter { !it.isDefault && it.isEnabled && it.matchesSelector(routeSelector) }
                .map { route ->
                    CastRouteItem(
                        id = route.id,
                        name = route.name.ifBlank { "Wireless Display" },
                        description = route.description.orEmpty().ifBlank { "Wireless Cast / Live Video" },
                        isSelected = route.isSelected,
                        isConnecting = route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING
                    )
                }
        }.getOrDefault(emptyList())
    }

    private fun refreshAll() {
        runOnMain {
            onRoutesChanged(snapshotCastRoutes())
            val resolved = resolveExternalDisplay()
            val target = resolved?.first
            val friendlyName = resolved?.second

            if (target == null) {
                onDisplayChanged(null, null, 1920, 1080, 60)
                return@runOnMain
            }

            val mode = target.mode
            onDisplayChanged(
                target.displayId,
                friendlyName,
                mode.physicalWidth.coerceAtLeast(640),
                mode.physicalHeight.coerceAtLeast(480),
                mode.refreshRate.toInt().coerceAtLeast(30)
            )
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun releaseAll() {
        stopMonitoring()
    }
}
