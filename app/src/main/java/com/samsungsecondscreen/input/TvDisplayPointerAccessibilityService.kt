package com.samsungsecondscreen.input

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-local bridge between Jetpack Compose Trackpad UI and [TvDisplayPointerAccessibilityService].
 * Provides a real visible floating mouse pointer on the connected TV display (`tvDisplayId`) and
 * dispatches real Android taps, long-presses, and vertical/horizontal scrolls across ALL 1, 2, or 3
 * side-by-side cast apps — ZERO TV web browser dependency.
 */
object TvPointerBridge {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    @Volatile
    internal var activeService: TvDisplayPointerAccessibilityService? = null

    internal fun onServiceBound(service: TvDisplayPointerAccessibilityService) {
        activeService = service
        _isConnected.value = true
    }

    internal fun onServiceUnbound(service: TvDisplayPointerAccessibilityService) {
        if (activeService === service) {
            activeService = null
            _isConnected.value = false
        }
    }

    fun isServiceEnabledInSettings(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val expected = ComponentName(context, TvDisplayPointerAccessibilityService::class.java).flattenToString()
        val shortExpected = ComponentName(context, TvDisplayPointerAccessibilityService::class.java).flattenToShortString()
        return enabled.contains(expected, ignoreCase = true) ||
            enabled.contains(shortExpected, ignoreCase = true)
    }

    fun updateCursor(displayId: Int, normX: Float, normY: Float): Boolean {
        val svc = activeService ?: return false
        svc.moveCursorOnDisplay(displayId, normX.coerceIn(0f, 1f), normY.coerceIn(0f, 1f))
        return true
    }

    fun hideCursor() {
        activeService?.detachOverlay()
    }

    fun clickAt(displayId: Int, normX: Float, normY: Float, longPress: Boolean = false): Boolean {
        val svc = activeService ?: return false
        return svc.dispatchClickOnDisplay(displayId, normX.coerceIn(0f, 1f), normY.coerceIn(0f, 1f), longPress)
    }

    fun scrollAt(displayId: Int, normX: Float, normY: Float, deltaY: Float): Boolean {
        val svc = activeService ?: return false
        return svc.dispatchScrollOnDisplay(displayId, normX.coerceIn(0f, 1f), normY.coerceIn(0f, 1f), deltaY)
    }

    fun performBack(): Boolean {
        return activeService?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) == true
    }

    fun performHome(): Boolean {
        return activeService?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) == true
    }
}

/**
 * Opt-in AccessibilityService that renders a lightweight touch-passthrough mouse cursor on the
 * connected TV display (`TYPE_ACCESSIBILITY_OVERLAY`) and injects real taps/scrolls via
 * `GestureDescription.Builder.setDisplayId(tvDisplayId)` (Android 11+ API 30+).
 */
class TvDisplayPointerAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "TvPointerA11y"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayWindowManager: WindowManager? = null
    private var cursorOverlayView: TvCursorOverlayView? = null
    private var attachedDisplayId: Int = Display.INVALID_DISPLAY
    private var attachedWidth: Int = 1920
    private var attachedHeight: Int = 1080

    override fun onServiceConnected() {
        super.onServiceConnected()
        TvPointerBridge.onServiceBound(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Strictly gesture/pointer service; does not inspect or store screen content.
    }

    override fun onInterrupt() {
        detachOverlay()
    }

    override fun onDestroy() {
        detachOverlay()
        TvPointerBridge.onServiceUnbound(this)
        super.onDestroy()
    }

    fun moveCursorOnDisplay(displayId: Int, normX: Float, normY: Float) {
        mainHandler.post {
            ensureOverlayAttached(displayId)
            cursorOverlayView?.setCursorNormalized(normX, normY)
        }
    }

    fun dispatchClickOnDisplay(
        displayId: Int,
        normX: Float,
        normY: Float,
        longPress: Boolean
    ): Boolean {
        val (w, h) = resolveDisplaySize(displayId)
        val px = (normX * w).coerceIn(1f, (w - 1).toFloat())
        val py = (normY * h).coerceIn(1f, (h - 1).toFloat())

        mainHandler.post {
            ensureOverlayAttached(displayId)
            cursorOverlayView?.triggerClickPulse(normX, normY)
        }

        val path = Path().apply {
            moveTo(px, py)
            lineTo(px, py)
        }
        val builder = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, if (longPress) 520L else 45L))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setDisplayId(displayId)
        }
        return runCatching {
            dispatchGesture(builder.build(), null, null)
        }.onFailure { err ->
            Log.w(TAG, "Gesture click failed on display $displayId", err)
        }.getOrDefault(false)
    }

    fun dispatchScrollOnDisplay(
        displayId: Int,
        normX: Float,
        normY: Float,
        deltaY: Float
    ): Boolean {
        val (w, h) = resolveDisplaySize(displayId)
        val cx = (normX * w).coerceIn(16f, (w - 16).toFloat())
        val cy = (normY * h).coerceIn(80f, (h - 80).toFloat())

        // Natural scroll direction: dragging down scrolls content down (swipe up on touch surface)
        val strokeHalf = (h * 0.14f).coerceIn(90f, 240f)
        val startY = if (deltaY > 0f) (cy + strokeHalf).coerceAtMost((h - 16).toFloat()) else (cy - strokeHalf).coerceAtLeast(16f)
        val endY = if (deltaY > 0f) (cy - strokeHalf).coerceAtLeast(16f) else (cy + strokeHalf).coerceAtMost((h - 16).toFloat())

        val path = Path().apply {
            moveTo(cx, startY)
            lineTo(cx, endY)
        }
        val builder = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 190L))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setDisplayId(displayId)
        }
        return runCatching {
            dispatchGesture(builder.build(), null, null)
        }.onFailure { err ->
            Log.w(TAG, "Gesture scroll failed on display $displayId", err)
        }.getOrDefault(false)
    }

    private fun resolveDisplaySize(displayId: Int): Pair<Int, Int> {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(displayId) ?: dm.getDisplay(Display.DEFAULT_DISPLAY)
        val mode = display?.mode
        val w = mode?.physicalWidth?.coerceAtLeast(640) ?: attachedWidth
        val h = mode?.physicalHeight?.coerceAtLeast(480) ?: attachedHeight
        return w to h
    }

    private fun ensureOverlayAttached(displayId: Int) {
        if (attachedDisplayId == displayId && cursorOverlayView != null) return
        detachOverlayInternal()

        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(displayId) ?: return
        val mode = display.mode
        attachedWidth = mode.physicalWidth.coerceAtLeast(640)
        attachedHeight = mode.physicalHeight.coerceAtLeast(480)

        runCatching {
            val displayContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                createDisplayContext(display).createWindowContext(
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    null
                )
            } else {
                createDisplayContext(display)
            }
            val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val view = TvCursorOverlayView(displayContext)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            wm.addView(view, params)
            overlayWindowManager = wm
            cursorOverlayView = view
            attachedDisplayId = displayId
        }.onFailure { err ->
            Log.w(TAG, "Unable to attach TV cursor overlay on display $displayId", err)
            detachOverlayInternal()
        }
    }

    fun detachOverlay() {
        mainHandler.post { detachOverlayInternal() }
    }

    private fun detachOverlayInternal() {
        val view = cursorOverlayView
        val wm = overlayWindowManager
        cursorOverlayView = null
        overlayWindowManager = null
        attachedDisplayId = Display.INVALID_DISPLAY
        if (view != null && wm != null) {
            runCatching { wm.removeViewImmediate(view) }
        }
    }
}

/**
 * Hardware-crisp floating mouse arrow cursor rendered directly on the TV screen (`TYPE_ACCESSIBILITY_OVERLAY`).
 */
private class TvCursorOverlayView(context: Context) : View(context) {
    private var normX: Float = 0.5f
    private var normY: Float = 0.5f
    private var pulseAlpha: Int = 0

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0EA5E9")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeJoin = Paint.Join.ROUND
    }
    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#10B981")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val arrowPath = Path()

    private val fadeRunnable = object : Runnable {
        override fun run() {
            if (pulseAlpha > 0) {
                pulseAlpha = (pulseAlpha - 32).coerceAtLeast(0)
                invalidate()
                if (pulseAlpha > 0) postDelayed(this, 16L)
            }
        }
    }

    fun setCursorNormalized(x: Float, y: Float) {
        normX = x.coerceIn(0f, 1f)
        normY = y.coerceIn(0f, 1f)
        invalidate()
    }

    fun triggerClickPulse(x: Float, y: Float) {
        normX = x.coerceIn(0f, 1f)
        normY = y.coerceIn(0f, 1f)
        pulseAlpha = 230
        removeCallbacks(fadeRunnable)
        invalidate()
        postDelayed(fadeRunnable, 16L)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = normX * width
        val cy = normY * height

        if (pulseAlpha > 0) {
            pulsePaint.alpha = pulseAlpha
            val radius = 18f + (230 - pulseAlpha) * 0.16f
            canvas.drawCircle(cx, cy, radius, pulsePaint)
        }

        // Crisp 28px hardware-style mouse pointer arrow
        arrowPath.rewind()
        arrowPath.moveTo(cx, cy)
        arrowPath.lineTo(cx, cy + 30f)
        arrowPath.lineTo(cx + 8f, cy + 23f)
        arrowPath.lineTo(cx + 14f, cy + 33f)
        arrowPath.lineTo(cx + 19f, cy + 30f)
        arrowPath.lineTo(cx + 13f, cy + 20f)
        arrowPath.lineTo(cx + 22f, cy + 20f)
        arrowPath.close()

        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawPath(arrowPath, strokePaint)
    }
}
