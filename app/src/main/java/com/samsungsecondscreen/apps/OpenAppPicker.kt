package com.samsungsecondscreen.apps

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import android.view.Display
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

@Immutable
data class LaunchableApp(
    val packageName: String,
    val label: String
)

@Immutable
data class SplitBoundsInfo(
    val slotIndex: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    fun toRect(): Rect = Rect(left, top, right, bottom)
    fun resolutionLabel(): String = "${width}×${height}"
}

data class MultiAppLaunchSummary(
    val launchedOnTvCount: Int,
    val launchedOnPhoneCount: Int,
    val failedCount: Int
)

object OpenAppPicker {

    // Bounded in-memory LRU cache preventing redundant PackageManager IPC & Bitmap churn during scrolling
    private val iconCache = LruCache<String, ImageBitmap>(120)

    fun getCachedAppIcon(packageName: String, sizePx: Int = 96): ImageBitmap? {
        return iconCache.get("$packageName:$sizePx")
    }

    /**
     * Queries all launchable user apps on the phone (Play-compliant LAUNCHER <queries> intent).
     * Call on Dispatchers.IO.
     */
    fun loadLaunchableApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val selfPkg = context.packageName
        val seen = HashSet<String>()
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == selfPkg || !seen.add(pkg)) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            LaunchableApp(packageName = pkg, label = label)
        }.sortedBy { it.label.lowercase() }
    }

    fun loadAppIconBitmap(context: Context, packageName: String, sizePx: Int = 96): Bitmap? {
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }

    fun loadAppIconImageBitmap(context: Context, packageName: String, sizePx: Int = 96): ImageBitmap? {
        val key = "$packageName:$sizePx"
        iconCache.get(key)?.let { return it }
        val loaded = loadAppIconBitmap(context, packageName, sizePx)?.asImageBitmap() ?: return null
        iconCache.put(key, loaded)
        return loaded
    }

    /**
     * Computes exact non-overlapping side-by-side split-screen / portrait-pane bounds
     * for [splitCount] (1, 2, or 3) apps across a TV display of [displayWidth] x [displayHeight].
     */
    fun computeSideBySideBounds(
        displayWidth: Int,
        displayHeight: Int,
        splitCount: Int
    ): List<SplitBoundsInfo> {
        val count = splitCount.coerceIn(1, 3)
        val safeW = displayWidth.coerceAtLeast(640)
        val safeH = displayHeight.coerceAtLeast(480)
        val slotWidth = safeW / count
        return (0 until count).map { idx ->
            val left = idx * slotWidth
            val right = if (idx == count - 1) safeW else (idx + 1) * slotWidth
            SplitBoundsInfo(
                slotIndex = idx,
                left = left,
                top = 0,
                right = right,
                bottom = safeH
            )
        }
    }

    /**
     * Checks whether Android Developer Options freeform/desktop mode on external displays is enabled.
     * Note: Samsung Wireless DeX handles multi-window natively even when these developer flags are 0.
     */
    fun isExternalMultiWindowFlagEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val freeform = runCatching { Settings.Global.getInt(cr, "enable_freeform_support", 0) }.getOrDefault(0)
        val desktop = runCatching { Settings.Global.getInt(cr, "force_desktop_mode_on_external_displays", 0) }.getOrDefault(0)
        return freeform == 1 || desktop == 1
    }

    /**
     * Launches a single picked Android app onto the Samsung TV secondary display with exact
     * split-screen/freeform [bounds] via official Android [ActivityOptions.setLaunchDisplayId]
     * and [ActivityOptions.setLaunchBounds]. Prefers an [android.app.Activity] context per
     * official Android Connected Displays guidance.
     */
    fun launchAppInTvSlot(
        context: Context,
        packageName: String,
        tvDisplayId: Int,
        bounds: SplitBoundsInfo,
        adjacent: Boolean,
        reorderToFront: Boolean = false
    ): Boolean {
        if (tvDisplayId == Display.DEFAULT_DISPLAY) return false
        val baseIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val intent = Intent(baseIntent).apply {
            var flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (!reorderToFront) {
                flags = flags or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            } else {
                flags = flags or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            if (adjacent) {
                flags = flags or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
            }
            addFlags(flags)
        }
        val options = ActivityOptions.makeBasic().apply {
            launchDisplayId = tvDisplayId
            setLaunchBounds(bounds.toRect())
        }
        return runCatching {
            context.startActivity(intent, options.toBundle())
            true
        }.getOrDefault(false)
    }

    /**
     * Launches an app on the phone (using FLAG_ACTIVITY_LAUNCH_ADJACENT when requested for split-screen mirroring).
     */
    fun launchAppOnPhone(
        context: Context,
        packageName: String,
        adjacent: Boolean = false
    ): Boolean {
        val baseIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val intent = Intent(baseIntent).apply {
            var flags = if (context is android.app.Activity) 0 else Intent.FLAG_ACTIVITY_NEW_TASK
            if (adjacent) {
                flags = flags or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            }
            if (flags != 0) addFlags(flags)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
