package com.samsungsecondscreen.display

import androidx.compose.runtime.Immutable
import com.samsungsecondscreen.apps.LaunchableApp

enum class TrackpadMode(val label: String, val hint: String) {
    CAST_POINTER(
        label = "TV Cast Mouse",
        hint = "1-finger move cursor across Screens 1–3 • Tap click • 2-finger scroll active screen"
    ),
    BLUETOOTH_HID(
        label = "BT Mouse",
        hint = "Real Bluetooth hardware mouse & scroll wheel for Samsung TV (no browser needed)"
    ),
    SWIPE_DPAD(
        label = "Tizen D-Pad",
        hint = "Swipe any direction for Samsung TV menus • Tap OK • 2-finger tap Back"
    )
}

enum class CastOptionMode(val label: String, val subtitle: String) {
    EXTENDED_MULTI_APP(
        label = "Extended TV",
        subtitle = "Place 1, 2, or 3 apps side-by-side on secondary TV display"
    ),
    MIRROR_SPLIT(
        label = "Mirror Split",
        subtitle = "Launch split apps on mirrored display (works without Desktop Mode)"
    ),
    WIRED_USB_HDMI(
        label = "USB-C / HDMI",
        subtitle = "Auto-detects wired DisplayPort/HDMI TV & external monitors"
    )
}

@Immutable
data class CastRouteItem(
    val id: String,
    val name: String,
    val description: String,
    val isSelected: Boolean,
    val isConnecting: Boolean = false
)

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
    val castMode: CastOptionMode = CastOptionMode.EXTENDED_MULTI_APP,
    val availableCastRoutes: List<CastRouteItem> = emptyList(),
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
