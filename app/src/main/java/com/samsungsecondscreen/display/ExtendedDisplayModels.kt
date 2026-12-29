package com.samsungsecondscreen.display

import androidx.compose.runtime.Immutable
import com.samsungsecondscreen.apps.LaunchableApp

enum class TrackpadMode(val label: String, val hint: String) {
    TV_POINTER(
        label = "TV Mouse",
        hint = "1-finger move • Tap click • 2-finger tap Back • 2-finger scroll"
    ),
    SWIPE_DPAD(
        label = "Swipe D-Pad",
        hint = "Swipe any direction to navigate • Tap OK • 2-finger tap Back"
    )
}

@Immutable
data class CursorState(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val clickPulse: Int = 0,
    val lastDirectionLabel: String? = null
)

@Immutable
data class SecondScreenState(
    val isServiceActive: Boolean = false,
    val connectedDisplayId: Int? = null,
    val connectedDisplayName: String? = null,
    val connectedDisplayWidth: Int = 1920,
    val connectedDisplayHeight: Int = 1080,
    val connectedDisplayRefreshHz: Int = 60,
    val splitCount: Int = 2,
    val slotApps: List<LaunchableApp?> = listOf(null, null, null),
    val showStandbyDockOnTv: Boolean = false,
    val lastError: String? = null
) {
    val isWirelessDisplayConnected: Boolean
        get() = connectedDisplayId != null

    val connectedDisplayInfo: String?
        get() = if (isWirelessDisplayConnected) {
            "${connectedDisplayWidth}×${connectedDisplayHeight} • ${connectedDisplayRefreshHz} Hz"
        } else {
            null
        }
}
