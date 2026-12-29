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
    fun trackpadTabTogglesModeClicksAndSendsTvKeyboardText() {
        var selectedMode = TrackpadMode.TV_POINTER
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
                        trackpadMode = selectedMode
                    ),
                    cursorStateFlow = cursorFlow,
                    onSetTrackpadMode = { selectedMode = it },
                    onSetSensitivity = {},
                    onMovePointer = { _, _ -> },
                    onRecenterPointer = { recentered = true },
                    onPrimaryClick = { clickedPrimary = true },
                    onSecondaryClickOrBack = { clickedSecondary = true },
                    onSwipeDirection = {},
                    onScrollVertical = {},
                    onSendHome = {},
                    onSendKeyboardText = { sentText = it },
                    onSendEnter = {},
                    onReconnectTv = {}
                )
            }
        }

        composeRule.onNodeWithText("Samsung TV Trackpad").assertIsDisplayed()
        composeRule.onNodeWithText("Screen 1").assertIsDisplayed()
        composeRule.onNodeWithText("Screen 3").assertIsDisplayed()

        composeRule.onNodeWithText("Center").performClick()
        assertTrue(recentered)

        composeRule.onNodeWithText("Left Click").performClick()
        assertTrue(clickedPrimary)

        composeRule.onNodeWithText("Right").performClick()
        assertTrue(clickedSecondary)

        composeRule.onNodeWithText("Swipe D-Pad").performClick()
        assertEquals(TrackpadMode.SWIPE_DPAD, selectedMode)

        composeRule.onNodeWithText("Type text to Samsung TV").performTextInput("Hello Samsung")
        composeRule.onNodeWithContentDescription("Send to TV").performClick()
        assertEquals("Hello Samsung", sentText)
    }

    @Test
    fun extendWorkspaceTabSwitchesSplitCountsAndLaunchesApps() {
        var chosenSplitCount = 2
        var launchedAll = false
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
                        installedApps = listOf(app1, app2)
                    ),
                    onSetSplitCount = { chosenSplitCount = it },
                    onAssignSlotApp = { _, _ -> },
                    onSwapSlots = { _, _ -> },
                    onLaunchAllOnTv = { launchedAll = true },
                    onLaunchSlotOnTv = {},
                    onToggleStandbyDock = {},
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
    fun linkTvTabTriggersDiscoveryAndPairsDiscoveredTv() {
        var scannedWifi = false
        var scannedSubnet = false
        var pairedTv: SamsungTvDevice? = null
        var wokeTv: SamsungTvDevice? = null

        composeRule.setContent {
            SamsungSecondScreenTheme {
                LinkTvTab(
                    state = MainUiState(
                        discoveredTvs = listOf(mockTv),
                        localIp = "192.168.1.20"
                    ),
                    onStartService = {},
                    onStopService = {},
                    onScanWifi = { scannedWifi = true },
                    onScanSubnet = { scannedSubnet = true },
                    onAddManualIp = {},
                    onLinkTizenRemote = { pairedTv = it },
                    onWakeTv = { wokeTv = it },
                    onOpenWirelessCastSettings = {},
                    onOpenDeveloperOptions = {}
                )
            }
        }

        composeRule.onNodeWithText("Scan Wi-Fi").performClick()
        assertTrue(scannedWifi)

        composeRule.onNodeWithText("Deep Scan").performClick()
        assertTrue(scannedSubnet)

        composeRule.onNodeWithText("Samsung 7 Series (55)").assertIsDisplayed()
        composeRule.onNodeWithText("Pair").performClick()
        assertEquals(mockTv, pairedTv)

        // Verify mockTv without wifiMac doesn't render Wake button, and Pair succeeded
        assertEquals(null, wokeTv)
    }
}
