package com.samsungsecondscreen

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.audio.AudioControlState
import com.samsungsecondscreen.display.CastOptionMode
import com.samsungsecondscreen.display.CastRouteItem
import com.samsungsecondscreen.display.CursorState
import com.samsungsecondscreen.display.SecondScreenState
import com.samsungsecondscreen.display.TrackpadMode
import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.tv.SamsungTvDevice
import com.samsungsecondscreen.tv.TvConnectionState
import com.samsungsecondscreen.ui.MainUiState
import com.samsungsecondscreen.ui.screens.ExtendWorkspaceTab
import com.samsungsecondscreen.ui.screens.LinkTvTab
import com.samsungsecondscreen.ui.screens.TrackpadTab
import com.samsungsecondscreen.ui.screens.TvRemoteTab
import com.samsungsecondscreen.ui.theme.SamsungSecondScreenTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ComposeUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockTv = SamsungTvDevice(
        id = "tv-1",
        name = "[TV] Samsung 7 Series (55)",
        ipAddress = "192.168.1.42",
        modelName = "UE55TU7000WXXN",
        isSeries7 = true
    )

    @Test
    fun trackpadTabSwitchesEnginesTeleportsAcrossScreensClicksAndSendsTvKeyboardText() {
        var selectedMode = TrackpadMode.CAST_POINTER
        var focusedSlot = -1
        var audioSlot = -1
        var clickedPrimary = false
        var clickedSecondary = false
        var recentered = false
        var sentText = ""
        val cursorFlow = MutableStateFlow(CursorState(x = 0.5f, y = 0.5f))

        composeRule.setContent {
            SamsungSecondScreenTheme {
                TrackpadTab(
                    state = MainUiState(
                        displayState = SecondScreenState(splitCount = 3),
                        selectedTv = mockTv,
                        tvConnectionState = TvConnectionState.CONNECTED,
                        trackpadMode = selectedMode,
                        isTvPointerServiceEnabled = true
                    ),
                    cursorStateFlow = cursorFlow,
                    onSetTrackpadMode = { selectedMode = it },
                    onSetSensitivity = {},
                    onMovePointer = { _, _ -> },
                    onRecenterPointer = { recentered = true },
                    onFocusScreenPointer = { focusedSlot = it },
                    onSelectAudioScreen = { audioSlot = it },
                    onPrimaryClick = { clickedPrimary = true },
                    onSecondaryClickOrBack = { clickedSecondary = true },
                    onSwipeDirection = {},
                    onScrollVertical = {},
                    onSendHome = {},
                    onSendKeyboardText = { sentText = it },
                    onSendEnter = {},
                    onOpenAccessibilitySettings = {},
                    onRequestBluetoothHid = {},
                    onConnectBtHost = {},
                    onDisconnectBtHost = {},
                    onReconnectTv = {}
                )
            }
        }

        composeRule.onNodeWithText("Samsung TV Trackpad").assertIsDisplayed()
        composeRule.onNodeWithText("Screen 1").assertIsDisplayed()
        composeRule.onNodeWithText("Screen 3").assertIsDisplayed().performClick()
        assertEquals(2, focusedSlot)

        composeRule.onNodeWithText("Center").performClick()
        assertTrue(recentered)

        composeRule.onNodeWithText("Left Click").performClick()
        assertTrue(clickedPrimary)

        composeRule.onNodeWithText("Back").performClick()
        assertTrue(clickedSecondary)

        composeRule.onNodeWithText("BT Mouse").performClick()
        assertEquals(TrackpadMode.BLUETOOTH_HID, selectedMode)

        composeRule.onNodeWithText("Tizen D-Pad").performClick()
        assertEquals(TrackpadMode.SWIPE_DPAD, selectedMode)

        composeRule.onNodeWithText("S2").performClick()
        assertEquals(1, audioSlot)

        composeRule.onNodeWithText("Type text to Samsung TV").performTextInput("Hello Samsung")
        composeRule.onNodeWithContentDescription("Send to TV").performClick()
        assertEquals("Hello Samsung", sentText)
    }

    @Test
    fun extendWorkspaceTabSwitchesSplitCountsLaunchesAppsAndSelectsPerScreenSound() {
        var chosenSplitCount = 2
        var launchedAll = false
        var chosenAudioSlot = 0
        var openedAudioOutput = false
        val app1 = LaunchableApp("com.example.youtube", "YouTube")
        val app2 = LaunchableApp("com.example.notes", "Notes")

        composeRule.setContent {
            SamsungSecondScreenTheme {
                ExtendWorkspaceTab(
                    state = MainUiState(
                        displayState = SecondScreenState(
                            connectedDisplayId = 2,
                            connectedDisplayName = "Samsung 7 Series (55)",
                            connectedDisplayWidth = 1920,
                            connectedDisplayHeight = 1080,
                            splitCount = 2,
                            slotApps = listOf(app1, app2, null)
                        ),
                        installedApps = listOf(app1, app2),
                        audioState = AudioControlState(
                            activeSoundSlotIndex = 0,
                            activeOutputName = "Samsung TV Audio"
                        )
                    ),
                    onSetSplitCount = { chosenSplitCount = it },
                    onAssignSlotApp = { _, _ -> },
                    onSwapSlots = { _, _ -> },
                    onLaunchAllOnTv = { launchedAll = true },
                    onLaunchSlotOnTv = {},
                    onSelectAudioScreen = { chosenAudioSlot = it },
                    onSetVolume = {},
                    onToggleMute = {},
                    onTogglePlayPause = {},
                    onOpenAudioOutputSwitcher = { openedAudioOutput = true },
                    onRefreshApps = {},
                    onOpenWirelessCastSettings = {},
                    onOpenDeveloperOptions = {},
                    onOpenBluetoothSettings = {}
                )
            }
        }

        composeRule.onNodeWithText("3 Split Apps").performClick()
        assertEquals(3, chosenSplitCount)

        composeRule.onNodeWithText("Launch 2 Apps Side-by-Side on TV").assertIsEnabled().performClick()
        assertTrue(launchedAll)

        // Per-Screen Sound Control card verification
        composeRule.onNodeWithText("S2: Notes").performScrollTo().performClick()
        assertEquals(1, chosenAudioSlot)

        composeRule.onNodeWithText("Mute All").performScrollTo().performClick()
        assertEquals(-1, chosenAudioSlot)

        composeRule.onNodeWithText("Output").performScrollTo().performClick()
        assertTrue(openedAudioOutput)
    }

    @Test
    fun tvRemoteTabSendsKeysWhenConnectedAndDisablesWhenDisconnected() {
        val sentKeys = mutableListOf<SamsungRemoteKey>()
        composeRule.setContent {
            SamsungSecondScreenTheme {
                TvRemoteTab(
                    state = MainUiState(
                        selectedTv = mockTv,
                        tvConnectionState = TvConnectionState.CONNECTED,
                        tvStatusMessage = "Tizen Remote linked"
                    ),
                    onSendKey = { sentKeys.add(it) },
                    onOpenWirelessCast = {},
                    onOpenBluetoothSettings = {},
                    onReconnectTv = {},
                    onDisconnectTv = {}
                )
            }
        }

        composeRule.onNodeWithText("OK").performScrollTo().assertIsEnabled().performClick()
        composeRule.onNodeWithContentDescription("Up").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Volume Up").performScrollTo().performClick()
        assertEquals(
            listOf(SamsungRemoteKey.ENTER, SamsungRemoteKey.UP, SamsungRemoteKey.VOL_UP),
            sentKeys
        )
    }

    @Test
    fun tvRemoteTabDisablesDpadWhenDisconnected() {
        composeRule.setContent {
            SamsungSecondScreenTheme {
                TvRemoteTab(
                    state = MainUiState(
                        selectedTv = null,
                        tvConnectionState = TvConnectionState.DISCONNECTED
                    ),
                    onSendKey = {},
                    onOpenWirelessCast = {},
                    onOpenBluetoothSettings = {},
                    onReconnectTv = {},
                    onDisconnectTv = {}
                )
            }
        }

        composeRule.onNodeWithText("OK").assertIsNotEnabled()
    }

    @Test
    fun linkTvTabSelectsCastOptionsConnectsCastRouteAndPairsDiscoveredTv() {
        var scannedWifi = false
        var scannedSubnet = false
        var chosenCastMode = CastOptionMode.EXTENDED_MULTI_APP
        var selectedRouteId = ""
        var pairedTv: SamsungTvDevice? = null
        var wokeTv: SamsungTvDevice? = null

        val mockRoute = CastRouteItem(
            id = "route-samsung-7",
            name = "[TV] Samsung 7 Series (55)",
            description = "Miracast / Live Display",
            isSelected = false
        )

        composeRule.setContent {
            SamsungSecondScreenTheme {
                LinkTvTab(
                    state = MainUiState(
                        displayState = SecondScreenState(
                            availableCastRoutes = listOf(mockRoute)
                        ),
                        discoveredTvs = listOf(mockTv),
                        localIp = "192.168.1.20"
                    ),
                    onStartService = {},
                    onStopService = {},
                    onSetCastMode = { chosenCastMode = it },
                    onSelectCastRoute = { selectedRouteId = it },
                    onDisconnectCastRoute = {},
                    onScanWifi = { scannedWifi = true },
                    onScanSubnet = { scannedSubnet = true },
                    onAddManualIp = {},
                    onLinkTizenRemote = { pairedTv = it },
                    onWakeTv = { wokeTv = it },
                    onOpenWirelessCastSettings = {},
                    onOpenDeveloperOptions = {},
                    onOpenAudioOutputSwitcher = {}
                )
            }
        }

        composeRule.onNodeWithText("Mirror Split").performClick()
        assertEquals(CastOptionMode.MIRROR_SPLIT, chosenCastMode)

        composeRule.onNodeWithText("Cast").performScrollTo().performClick()
        assertEquals("route-samsung-7", selectedRouteId)

        composeRule.onNodeWithText("Scan Wi-Fi").performScrollTo().performClick()
        assertTrue(scannedWifi)

        composeRule.onNodeWithText("Deep Scan").performScrollTo().performClick()
        assertTrue(scannedSubnet)

        composeRule.onNodeWithText("Samsung 7 Series (55)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pair").performScrollTo().performClick()
        assertEquals(mockTv, pairedTv)

        assertEquals(null, wokeTv)
    }
}
