package com.samsungsecondscreen.service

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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.samsungsecondscreen.MainActivity
import com.samsungsecondscreen.R
import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.display.SecondScreenState
import com.samsungsecondscreen.display.VirtualDisplayController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared reactive controller bridging [SecondScreenService] and Jetpack Compose UI.
 */
object SecondScreenSession {
    private val _state = MutableStateFlow(SecondScreenState())
    val state: StateFlow<SecondScreenState> = _state.asStateFlow()

    @Volatile
    internal var activeService: SecondScreenService? = null

    internal fun updateState(transform: (SecondScreenState) -> SecondScreenState) {
        _state.update(transform)
    }

    fun clearLastError() {
        _state.update { if (it.lastError != null) it.copy(lastError = null) else it }
    }

    fun setSplitCount(count: Int) {
        val clamped = count.coerceIn(1, 3)
        _state.update { it.copy(splitCount = clamped) }
        activeService?.syncStandbyPreview(clamped, _state.value.slotApps)
    }

    fun assignSlotApp(slotIndex: Int, app: LaunchableApp?) {
        val idx = slotIndex.coerceIn(0, 2)
        var updated: List<LaunchableApp?> = listOf(null, null, null)
        _state.update { cur ->
            val mutable = MutableList(3) { i -> cur.slotApps.getOrNull(i) }
            mutable[idx] = app
            updated = mutable.toList()
            cur.copy(slotApps = updated)
        }
        activeService?.syncStandbyPreview(_state.value.splitCount, updated)
    }

    fun swapSlots(firstIndex: Int, secondIndex: Int) {
        val a = firstIndex.coerceIn(0, 2)
        val b = secondIndex.coerceIn(0, 2)
        if (a == b) return
        var updated: List<LaunchableApp?> = listOf(null, null, null)
        _state.update { cur ->
            val mutable = MutableList(3) { i -> cur.slotApps.getOrNull(i) }
            val tmp = mutable[a]
            mutable[a] = mutable[b]
            mutable[b] = tmp
            updated = mutable.toList()
            cur.copy(slotApps = updated)
        }
        activeService?.syncStandbyPreview(_state.value.splitCount, updated)
    }

    fun setStandbyDockEnabled(enabled: Boolean) {
        _state.update { it.copy(showStandbyDockOnTv = enabled) }
        activeService?.applyStandbyDock(enabled)
    }
}

/**
 * Lightweight foreground service monitoring the Samsung 7 TV Wireless Screencast display.
 */
class SecondScreenService : Service() {

    private lateinit var displayController: VirtualDisplayController

    @Volatile
    private var isStopping: Boolean = false

    @Volatile
    private var hadConnectedDisplay: Boolean = false

    companion object {
        private const val CHANNEL_ID = "samsung_second_screen_channel"
        private const val NOTIFICATION_ID = 7001

        const val ACTION_START = "com.samsungsecondscreen.action.START_SCREENCAST_LINK"
        const val ACTION_STOP = "com.samsungsecondscreen.action.STOP_SCREENCAST_LINK"

        fun start(context: Context): Boolean {
            val intent = Intent(context, SecondScreenService::class.java).apply {
                action = ACTION_START
            }
            return runCatching {
                context.startForegroundService(intent)
                true
            }.onFailure { err ->
                SecondScreenSession.updateState {
                    it.copy(lastError = "Screencast monitor paused in background: ${err.javaClass.simpleName}")
                }
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, SecondScreenService::class.java))
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isStopping = false
        hadConnectedDisplay = false
        SecondScreenSession.activeService = this
        createNotificationChannel()

        displayController = VirtualDisplayController(
            context = applicationContext,
            onDisplayChanged = { displayId, displayName, width, height, refreshHz ->
                SecondScreenSession.updateState {
                    it.copy(
                        connectedDisplayId = displayId,
                        connectedDisplayName = displayName,
                        connectedDisplayWidth = width,
                        connectedDisplayHeight = height,
                        connectedDisplayRefreshHz = refreshHz
                    )
                }
                if (displayId != null) {
                    hadConnectedDisplay = true
                } else if (hadConnectedDisplay && !isStopping) {
                    // External TV display disconnected: end connectedDevice FGS cleanly per Play Policy
                    stopAllAndFinish()
                    return@VirtualDisplayController
                }
                if (!isStopping) {
                    updateNotification()
                }
            },
            onError = { msg ->
                SecondScreenSession.updateState { it.copy(lastError = msg) }
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopAllAndFinish()
            return START_NOT_STICKY
        }

        isStopping = false
        promoteForeground()
        val st = SecondScreenSession.state.value
        displayController.updateStandbyPreview(st.splitCount, st.slotApps)
        displayController.setStandbyDockEnabled(st.showStandbyDockOnTv)
        displayController.startMonitoring()

        SecondScreenSession.updateState { it.copy(isServiceActive = true, lastError = null) }
        updateNotification()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isStopping = true
        SecondScreenSession.activeService = null
        displayController.releaseAll()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
        SecondScreenSession.updateState {
            it.copy(
                isServiceActive = false,
                connectedDisplayId = null,
                connectedDisplayName = null
            )
        }
        super.onDestroy()
    }

    internal fun applyStandbyDock(enabled: Boolean) {
        displayController.setStandbyDockEnabled(enabled)
        if (!isStopping) {
            updateNotification()
        }
    }

    internal fun syncStandbyPreview(splitCount: Int, slots: List<LaunchableApp?>) {
        displayController.updateStandbyPreview(splitCount, slots)
    }

    private fun stopAllAndFinish() {
        isStopping = true
        displayController.releaseAll()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    private fun promoteForeground() {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun updateNotification() {
        if (isStopping || SecondScreenSession.activeService !== this) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val st = SecondScreenSession.state.value
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SecondScreenService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val contentText = st.connectedDisplayName?.let { name ->
            "Linked to $name (${st.connectedDisplayWidth}×${st.connectedDisplayHeight})"
        } ?: "Ready — connect Samsung TV via Smart View / Cast"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_second_screen)
            .setContentTitle("Tv secondscreen")
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Wireless Screencast Multi-App Link",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Monitors your Samsung 7 TV wireless display for side-by-side app launching"
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }
}
