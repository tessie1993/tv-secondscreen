package com.samsungsecondscreen.ui.previews

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.audio.AudioControlState
import com.samsungsecondscreen.display.CastOptionMode
import com.samsungsecondscreen.display.CastRouteItem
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
        castMode = CastOptionMode.EXTENDED_MULTI_APP,
        availableCastRoutes = listOf(
            CastRouteItem("route-1", "Samsung 7 Series (55)", "Wireless Miracast • 1080p60", isSelected = true)
        ),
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
    trackpadMode = TrackpadMode.CAST_POINTER,
    trackpadSensitivity = 1.35f,
    isTvPointerServiceEnabled = true,
    audioState = AudioControlState(
        activeSoundSlotIndex = 0,
        volumePercent = 0.72f,
        isMuted = false,
        hasActivePlayback = true,
        activeOutputName = "Samsung 7 Series TV"
    )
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
                onSelectAudioScreen = {},
                onSetVolume = {},
                onToggleMute = {},
                onTogglePlayPause = {},
                onOpenAudioOutputSwitcher = {},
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
                onFocusScreenPointer = {},
                onSelectAudioScreen = {},
                onPrimaryClick = {},
                onSecondaryClickOrBack = {},
                onSwipeDirection = {},
                onScrollVertical = {},
                onSendHome = {},
                onSendKeyboardText = {},
                onSendEnter = {},
                onOpenAccessibilitySettings = {},
                onRequestBluetoothHid = {},
                onConnectBtHost = {},
                onDisconnectBtHost = {},
                onReconnectTv = {}
            )
        }
    }
}

@Preview(name = "ScreencastLinkTab", widthDp = 412, heightDp = 892, fontScale = 1.15f, showBackground = true)
@Composable
fun ScreencastLinkTabPreview() {
    SamsungSecondScreenTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            LinkTvTab(
                state = sampleUiState,
                onStartService = {},
                onStopService = {},
                onSetCastMode = {},
                onSelectCastRoute = {},
                onDisconnectCastRoute = {},
                onScanWifi = {},
                onScanSubnet = {},
                onAddManualIp = {},
                onLinkTizenRemote = {},
                onWakeTv = {},
                onOpenWirelessCastSettings = {},
                onOpenDeveloperOptions = {},
                onOpenAudioOutputSwitcher = {}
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
