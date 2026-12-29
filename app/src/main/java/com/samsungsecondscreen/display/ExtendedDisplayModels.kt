package com.samsungsecondscreen.display

import androidx.compose.runtime.Immutable
import com.samsungsecondscreen.apps.LaunchableApp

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
