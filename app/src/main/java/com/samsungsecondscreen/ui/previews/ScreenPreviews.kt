package com.samsungsecondscreen.ui.previews

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.display.CursorState
import com.samsungsecondscreen.display.SecondScreenState
import com.samsungsecondscreen.display.TrackpadMode
import com.samsungsecondscreen.tv.SamsungTvDevice
import com.samsungsecondscreen.tv.TvConnectionState
import com.samsungsecondscreen.ui.MainUiState
import com.samsungsecondscreen.ui.screens.ExtendWorkspaceTab
import com.samsungsecondscreen.ui.screens.LinkTvTab
import com.samsungsecondscreen.ui.screens.TrackpadTab
import com.samsungsecondscreen.ui.screens.TvRemoteTab
import com.samsungsecondscreen.ui.theme.SamsungSecondScreenTheme
import kotlinx.coroutines.flow.MutableStateFlow

private val sampleTv = SamsungTvDevice(
    id = "preview-tv",
    name = "[TV] Samsung 7 Series (55)",
    ipAddress = "192.168.1.42",
    modelName = "UE55TU7000WXXN",
    wifiMac = "AA:BB:CC:DD:EE:FF",
    resolution = "3840x2160",
    isSeries7 = true
)

private val sampleUiState = MainUiState(
    displayState = SecondScreenState(
        isServiceActive = true,
        connectedDisplayId = 2,
        connectedDisplayName = "Samsung 7 Series (55)",
        connectedDisplayWidth = 1920,
        connectedDisplayHeight = 1080,
        connectedDisplayRefreshHz = 60,
        splitCount = 3,
        slotApps = listOf(
            LaunchableApp("com.example.youtube", "YouTube"),
            LaunchableApp("com.example.notes", "Notes"),
            LaunchableApp("com.example.browser", "Chrome")
        )
    ),
    discoveredTvs = listOf(sampleTv),
    selectedTv = sampleTv,
    tvConnectionState = TvConnectionState.CONNECTED,
    tvStatusMessage = "Tizen Remote linked to Samsung 7 Series (55)",
    localIp = "192.168.1.25",
    isFreeformFlagEnabled = true,
    trackpadMode = TrackpadMode.TV_POINTER,
    trackpadSensitivity = 1.35f
)

@Preview(name = "SplitAppsTab", widthDp = 412, heightDp = 892, showBackground = true)
@Composable
fun SplitAppsTabPreview() {
    SamsungSecondScreenTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ExtendWorkspaceTab(
                state = sampleUiState,
                onSetSplitCount = {},
                onAssignSlotApp = { _, _ -> },
                onSwapSlots = { _, _ -> },
                onLaunchAllOnTv = {},
                onLaunchSlotOnTv = {},
                onToggleStandbyDock = {},
                onRefreshApps = {},
                onOpenWirelessCastSettings = {},
                onOpenDeveloperOptions = {},
                onOpenBluetoothSettings = {}
            )
        }
    }
}

@Preview(name = "TrackpadTab", widthDp = 412, heightDp = 892, showBackground = true)
@Composable
fun TrackpadTabPreview() {
    val cursorFlow = MutableStateFlow(CursorState(x = 0.62f, y = 0.44f))
    SamsungSecondScreenTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TrackpadTab(
                state = sampleUiState,
                cursorStateFlow = cursorFlow,
                onSetTrackpadMode = {},
                onSetSensitivity = {},
                onMovePointer = { _, _ -> },
                onRecenterPointer = {},
                onPrimaryClick = {},
                onSecondaryClickOrBack = {},
                onSwipeDirection = {},
                onScrollVertical = {},
                onSendHome = {},
                onSendKeyboardText = {},
                onSendEnter = {},
                onReconnectTv = {}
            )
        }
    }
}

@Preview(name = "ScreencastLinkTab", widthDp = 412, heightDp = 892, showBackground = true)
@Composable
fun ScreencastLinkTabPreview() {
    SamsungSecondScreenTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            LinkTvTab(
                state = sampleUiState,
                onStartService = {},
                onStopService = {},
                onScanWifi = {},
                onScanSubnet = {},
                onAddManualIp = {},
                onLinkTizenRemote = {},
                onWakeTv = {},
                onOpenWirelessCastSettings = {},
                onOpenDeveloperOptions = {}
            )
        }
    }
}

@Preview(name = "TvRemoteTab", widthDp = 412, heightDp = 892, showBackground = true)
@Composable
fun TvRemoteTabPreview() {
    SamsungSecondScreenTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TvRemoteTab(
                state = sampleUiState,
                onSendKey = {},
                onOpenWirelessCast = {},
                onOpenBluetoothSettings = {},
                onReconnectTv = {},
                onDisconnectTv = {}
            )
        }
    }
}
