package com.samsungsecondscreen.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import com.samsungsecondscreen.apps.LaunchableApp

/**
 * Monitors native Android Wireless Screencast / Smart View / DeX secondary displays via
 * official Android SDK [MediaRouter] (`ROUTE_TYPE_LIVE_VIDEO`) + [DisplayManager]
 * (`DISPLAY_CATEGORY_PRESENTATION`), reporting exact displayId & physical resolution so
 * real Android apps can be launched side-by-side onto the TV.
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
    private val onError: (String) -> Unit = {}
) {
    companion object {
        private const val TAG = "ScreencastDisplayCtrl"
    }

    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val mediaRouter = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var standbyPresentation: TvSplitStandbyPresentation? = null

    @Volatile
    private var currentDisplay: Display? = null

    @Volatile
    private var standbyDockEnabled: Boolean = false

    @Volatile
    private var cachedSplitCount: Int = 2

    @Volatile
    private var cachedSlots: List<LaunchableApp?> = listOf(null, null, null)

    private var listening = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshPresentationDisplay()
        override fun onDisplayRemoved(displayId: Int) = refreshPresentationDisplay()
        override fun onDisplayChanged(displayId: Int) = refreshPresentationDisplay()
    }

    private val mediaRouterCallback = object : MediaRouter.SimpleCallback() {
        override fun onRouteSelected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) {
            refreshPresentationDisplay()
        }

        override fun onRouteUnselected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) {
            refreshPresentationDisplay()
        }

        override fun onRoutePresentationDisplayChanged(router: MediaRouter?, info: MediaRouter.RouteInfo?) {
            refreshPresentationDisplay()
        }
    }

    fun startMonitoring() {
        if (listening) {
            refreshPresentationDisplay()
            return
        }
        listening = true
        displayManager.registerDisplayListener(displayListener, mainHandler)
        runCatching {
            mediaRouter?.addCallback(
                MediaRouter.ROUTE_TYPE_LIVE_VIDEO,
                mediaRouterCallback,
                MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN
            )
        }
        refreshPresentationDisplay()
    }

    fun stopMonitoring() {
        if (!listening) return
        listening = false
        displayManager.unregisterDisplayListener(displayListener)
        runCatching { mediaRouter?.removeCallback(mediaRouterCallback) }
        runOnMain {
            dismissPresentationInternal()
            currentDisplay = null
            onDisplayChanged(null, null, 1920, 1080, 60)
        }
    }

    fun setStandbyDockEnabled(enabled: Boolean) {
        standbyDockEnabled = enabled
        refreshPresentationDisplay()
    }

    fun updateStandbyPreview(splitCount: Int, slots: List<LaunchableApp?>) {
        cachedSplitCount = splitCount.coerceIn(1, 3)
        cachedSlots = slots
        runOnMain {
            standbyPresentation?.updatePreview(cachedSplitCount, cachedSlots)
        }
    }

    private fun resolvePresentationDisplay(): Pair<Display, String>? {
        val route = runCatching { mediaRouter?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO) }.getOrNull()
        val routeDisplay = route?.presentationDisplay
        if (routeDisplay != null && routeDisplay.displayId != Display.DEFAULT_DISPLAY) {
            val friendlyName = route.name?.toString()?.takeIf { it.isNotBlank() }
                ?: routeDisplay.name
                ?: "Samsung Wireless Display"
            return routeDisplay to friendlyName
        }

        val dmDisplay = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        if (dmDisplay != null) {
            return dmDisplay to (dmDisplay.name ?: "Samsung Wireless Display")
        }
        return null
    }

    private fun refreshPresentationDisplay() {
        val resolved = resolvePresentationDisplay()
        runOnMain {
            val target = resolved?.first
            val friendlyName = resolved?.second
            currentDisplay = target

            if (target == null) {
                dismissPresentationInternal()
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

            if (!standbyDockEnabled) {
                // Keep TV completely unobstructed so real launched Android apps run natively!
                dismissPresentationInternal()
                return@runOnMain
            }

            if (standbyPresentation?.display?.displayId != target.displayId) {
                dismissPresentationInternal()
                standbyPresentation = runCatching {
                    val displayContext = context.createDisplayContext(target)
                    TvSplitStandbyPresentation(displayContext, target).apply {
                        updatePreview(cachedSplitCount, cachedSlots)
                        show()
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Failed to show standby preview on display ${target.displayId}", err)
                    onError("Standby preview unavailable: ${err.message ?: err.javaClass.simpleName}")
                }.getOrNull()
            } else {
                standbyPresentation?.updatePreview(cachedSplitCount, cachedSlots)
            }
        }
    }

    private fun dismissPresentationInternal() {
        val old = standbyPresentation
        standbyPresentation = null
        runCatching { old?.dismiss() }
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
