package com.samsungsecondscreen

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.samsungsecondscreen.display.CursorState
import com.samsungsecondscreen.display.SecondScreenState
import com.samsungsecondscreen.display.TrackpadMode
import com.samsungsecondscreen.tv.LanTofuCertificatePinner
import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.tv.SamsungTizenRemote
import com.samsungsecondscreen.tv.SamsungTvDevice
import com.samsungsecondscreen.tv.SamsungTvDiscovery
import com.samsungsecondscreen.tv.TvConnectionState
import com.samsungsecondscreen.ui.MainUiState
import com.samsungsecondscreen.ui.screens.TrackpadTab
import com.samsungsecondscreen.ui.screens.TvRemoteTab
import com.samsungsecondscreen.ui.theme.SamsungSecondScreenTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

/**
 * Full end-to-end tests exercising the real app stack (Discovery REST, RFC 1918 TLS TOFU pinning,
 * Tizen WebSocket pairing/tokens, Remote keys, Trackpad ProcessMouseDevice, TV Keyboard input,
 * legacy port 8001 fallback, MITM cert rejection, and live Compose UI tabs) against a real live
 * [DummySamsung7TvServer] speaking Samsung Tizen protocols over real TCP/TLS sockets.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class DummySamsungTvE2ETest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitConnectionState(
        remote: SamsungTizenRemote,
        expected: TvConnectionState,
        dummyTv: DummySamsung7TvServer? = null,
        timeoutMs: Long = 5000L
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (remote.connectionState.value != expected && System.currentTimeMillis() < deadline) {
            Thread.sleep(25)
        }
        assertEquals(
            "Timed out waiting for $expected (actual=${remote.connectionState.value}, msg=${remote.statusMessage.value}, reqs=${dummyTv?.receivedRequests}, errs=${dummyTv?.serverErrors})",
            expected,
            remote.connectionState.value
        )
    }

    @Test
    fun fullEndToEnd_Discovery_TlsTofuPairing_TokenReuse_Remote_Trackpad_AndKeyboardOnDummyTv() = runBlocking {
        val lanIp = DummySamsung7TvServer.findLocalRfc1918Ip()
        assertTrue("Expected RFC 1918 LAN IP for full TLS TOFU test, got $lanIp", LanTofuCertificatePinner.isPrivateLanHost(lanIp))

        DummySamsung7TvServer(
            hostIp = lanIp,
            tempDir = tempFolder.newFolder("dummy-tv-1"),
            restPortRequested = 8001,
            enableSecureWs = true
        ).use { dummyTv ->
            // 1. REAL HTTP Discovery against http://<lanIp>:8001/api/v2/
            assertEquals("Expected Dummy TV HTTP REST on default Samsung port 8001", 8001, dummyTv.restPort)
            val discovery = SamsungTvDiscovery(context = null)
            val discoveredTv = discovery.probeSamsungTv(lanIp)
            assertNotNull("App failed to discover Dummy Samsung 7 TV on $lanIp:8001", discoveredTv)
            assertEquals("Samsung 7 Series (55)", discoveredTv!!.displayTitle)
            assertEquals("UE55TU7000WXXN", discoveredTv.modelName)
            assertEquals("3840x2160", discoveredTv.resolution)
            assertTrue(discoveredTv.isSeries7)
            assertTrue(discoveredTv.tokenAuthSupport)

            // 2. REAL Self-Signed TLS 1.2 TOFU Certificate Pinning + WebSocket Pairing
            val probedChain = LanTofuCertificatePinner.fetchTls12PeerCertificates(lanIp, dummyTv.secureWsPort)
            assertTrue("Expected non-empty TLS cert chain from Dummy TV", probedChain.isNotEmpty())

            val remote = SamsungTizenRemote(
                context = null,
                securePort = dummyTv.secureWsPort,
                legacyPort = dummyTv.legacyWsPort
            )
            try {
                remote.connect(discoveredTv)
                awaitConnectionState(remote, TvConnectionState.CONNECTED, dummyTv)

                // Token issued by Dummy TV must be saved automatically
                assertEquals("dummy-tizen-token-7000", remote.getSavedToken(lanIp))

                // 3. REAL Remote Key Command over TLS WebSocket
                assertTrue(remote.sendKey(SamsungRemoteKey.VOL_UP))
                val keyMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()) { "Dummy TV did not receive VOL_UP" })
                assertEquals("ms.remote.control", keyMsg.getString("method"))
                assertEquals("SendRemoteKey", keyMsg.getJSONObject("params").getString("TypeOfRemote"))
                assertEquals("KEY_VOLUP", keyMsg.getJSONObject("params").getString("DataOfCmd"))

                // 4. REAL Trackpad Mouse Move + LeftClick + RightClick over TLS WebSocket
                assertTrue(remote.sendMouseMove(1920, 1080))
                val moveMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()) { "Dummy TV did not receive Mouse Move" })
                val moveParams = moveMsg.getJSONObject("params")
                assertEquals("ProcessMouseDevice", moveParams.getString("TypeOfRemote"))
                assertEquals("Move", moveParams.getString("Cmd"))
                assertEquals(1920, moveParams.getJSONObject("Position").getInt("x"))
                assertEquals(1080, moveParams.getJSONObject("Position").getInt("y"))

                assertTrue(remote.sendMouseClick(rightClick = false))
                val leftClickMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()))
                assertEquals("LeftClick", leftClickMsg.getJSONObject("params").getString("Cmd"))

                assertTrue(remote.sendMouseClick(rightClick = true))
                val rightClickMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()))
                assertEquals("RightClick", rightClickMsg.getJSONObject("params").getString("Cmd"))

                // 5. REAL Direct TV Keyboard Input (SendInputString + SendInputEnd)
                assertTrue(remote.sendInputText("Samsung 7 Works!"))
                val inputMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()))
                assertEquals("SendInputString", inputMsg.getJSONObject("params").getString("TypeOfRemote"))
                val decodedText = String(
                    Base64.getDecoder().decode(inputMsg.getJSONObject("params").getString("Cmd")),
                    Charsets.UTF_8
                )
                assertEquals("Samsung 7 Works!", decodedText)

                val endMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()))
                assertEquals("SendInputEnd", endMsg.getJSONObject("params").getString("TypeOfRemote"))

                // 6. Reconnect reuses both pinned TLS cert AND saved pairing token in URL!
                remote.disconnect()
                awaitConnectionState(remote, TvConnectionState.DISCONNECTED)

                remote.connect(discoveredTv)
                awaitConnectionState(remote, TvConnectionState.CONNECTED)

                val lastWsReq = dummyTv.receivedRequests.last { it.startsWith("WS:") }
                assertTrue(
                    "Expected reconnect WS request to include saved token, got: $lastWsReq",
                    lastWsReq.contains("token=dummy-tizen-token-7000")
                )
            } finally {
                remote.close()
            }
        }
    }

    @Test
    fun liveComposeUi_TrackpadAndRemoteTabs_DriveRealDummySamsungTvOverTls() {
        val lanIp = DummySamsung7TvServer.findLocalRfc1918Ip()

        DummySamsung7TvServer(
            hostIp = lanIp,
            tempDir = tempFolder.newFolder("dummy-tv-ui"),
            restPortRequested = 0,
            enableSecureWs = true
        ).use { dummyTv ->
            val tv = SamsungTvDevice(
                id = "dummy-ui-tv",
                name = dummyTv.tvName,
                ipAddress = lanIp,
                modelName = dummyTv.modelName,
                resolution = "3840x2160",
                tokenAuthSupport = true,
                isSeries7 = true
            )
            val remote = SamsungTizenRemote(
                context = null,
                securePort = dummyTv.secureWsPort,
                legacyPort = dummyTv.legacyWsPort
            )
            try {
                remote.connect(tv)
                awaitConnectionState(remote, TvConnectionState.CONNECTED)

                val cursorFlow = MutableStateFlow(CursorState(x = 0.5f, y = 0.5f))

                // Wire REAL TrackpadTab Compose UI straight into live SamsungTizenRemote -> live Dummy TV!
                composeRule.setContent {
                    SamsungSecondScreenTheme {
                        TrackpadTab(
                            state = MainUiState(
                                displayState = SecondScreenState(splitCount = 2),
                                selectedTv = tv,
                                tvConnectionState = TvConnectionState.CONNECTED,
                                trackpadMode = TrackpadMode.TV_POINTER
                            ),
                            cursorStateFlow = cursorFlow,
                            onSetTrackpadMode = {},
                            onSetSensitivity = {},
                            onMovePointer = { _, _ -> },
                            onRecenterPointer = { remote.sendMouseMove(1920, 1080) },
                            onPrimaryClick = { remote.sendMouseClick(rightClick = false) },
                            onSecondaryClickOrBack = { remote.sendMouseClick(rightClick = true) },
                            onSwipeDirection = { remote.sendKey(it) },
                            onScrollVertical = {},
                            onSendHome = { remote.sendKey(SamsungRemoteKey.HOME) },
                            onSendKeyboardText = { remote.sendInputText(it) },
                            onSendEnter = { remote.sendKey(SamsungRemoteKey.ENTER) },
                            onReconnectTv = {}
                        )
                    }
                }

                // Perform real Compose UI clicks & keyboard input
                composeRule.onNodeWithText("Center").assertIsDisplayed().performClick()
                val centerMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()))
                assertEquals("Move", centerMsg.getJSONObject("params").getString("Cmd"))
                assertEquals(1920, centerMsg.getJSONObject("params").getJSONObject("Position").getInt("x"))

                composeRule.onNodeWithText("Left Click").performClick()
                assertEquals("LeftClick", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("Cmd"))

                composeRule.onNodeWithText("Right").performClick()
                assertEquals("RightClick", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("Cmd"))

                composeRule.onNodeWithContentDescription("Home").performClick()
                assertEquals("KEY_HOME", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("DataOfCmd"))

                composeRule.onNodeWithText("Type text to Samsung TV").performTextInput("YouTube 4K")
                composeRule.onNodeWithContentDescription("Send to TV").performClick()
                val kbMsg = JSONObject(requireNotNull(dummyTv.awaitMessage()))
                assertEquals("YouTube 4K", String(Base64.getDecoder().decode(kbMsg.getJSONObject("params").getString("Cmd"))))
                assertEquals("SendInputEnd", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("TypeOfRemote"))
            } finally {
                remote.close()
            }
        }
    }

    @Test
    fun liveComposeUi_TvRemoteTab_DrivesRealDummySamsungTvOverTls() {
        val lanIp = DummySamsung7TvServer.findLocalRfc1918Ip()

        DummySamsung7TvServer(
            hostIp = lanIp,
            tempDir = tempFolder.newFolder("dummy-tv-remote-ui"),
            restPortRequested = 0,
            enableSecureWs = true
        ).use { dummyTv ->
            val tv = SamsungTvDevice(
                id = "dummy-remote-tv",
                name = dummyTv.tvName,
                ipAddress = lanIp,
                modelName = dummyTv.modelName,
                resolution = "3840x2160",
                tokenAuthSupport = true,
                isSeries7 = true
            )
            val remote = SamsungTizenRemote(
                context = null,
                securePort = dummyTv.secureWsPort,
                legacyPort = dummyTv.legacyWsPort
            )
            try {
                remote.connect(tv)
                awaitConnectionState(remote, TvConnectionState.CONNECTED, dummyTv)

                composeRule.setContent {
                    SamsungSecondScreenTheme {
                        TvRemoteTab(
                            state = MainUiState(
                                selectedTv = tv,
                                tvConnectionState = TvConnectionState.CONNECTED,
                                tvStatusMessage = "Tizen Remote linked to ${tv.displayTitle}"
                            ),
                            onSendKey = { remote.sendKey(it) },
                            onOpenWirelessCast = {},
                            onOpenBluetoothSettings = {},
                            onReconnectTv = {},
                            onDisconnectTv = { remote.disconnect() }
                        )
                    }
                }

                composeRule.onNodeWithText("OK").performScrollTo().performClick()
                assertEquals("KEY_ENTER", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("DataOfCmd"))

                composeRule.onNodeWithContentDescription("Up").performScrollTo().performClick()
                assertEquals("KEY_UP", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("DataOfCmd"))

                composeRule.onNodeWithContentDescription("Volume Up").performScrollTo().performClick()
                assertEquals("KEY_VOLUP", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("DataOfCmd"))

                composeRule.onNodeWithContentDescription("Mute").performScrollTo().performClick()
                assertEquals("KEY_MUTE", JSONObject(requireNotNull(dummyTv.awaitMessage())).getJSONObject("params").getString("DataOfCmd"))

                composeRule.onNodeWithText("Unlink").performScrollTo().performClick()
                awaitConnectionState(remote, TvConnectionState.DISCONNECTED, dummyTv)
            } finally {
                remote.close()
            }
        }
    }

    @Test
    fun dummyTv_UnauthorizedClearsToken_LegacyFallbackWorks_AndMitmCertChangeIsRejected() {
        val lanIp = DummySamsung7TvServer.findLocalRfc1918Ip()

        // Case A: TV denies pairing ("ms.channel.unauthorized") -> token cleared, clean ERROR state
        DummySamsung7TvServer(
            hostIp = lanIp,
            tempDir = tempFolder.newFolder("dummy-tv-deny"),
            restPortRequested = 0,
            handshakeBehavior = DummySamsung7TvServer.HandshakeBehavior.DENY_UNAUTHORIZED,
            enableSecureWs = true
        ).use { denyTv ->
            val tv = SamsungTvDevice("deny-tv", "Samsung 7 TV", lanIp, tokenAuthSupport = true, isSeries7 = true)
            val remote = SamsungTizenRemote(null, securePort = denyTv.secureWsPort, legacyPort = denyTv.legacyWsPort)
            try {
                remote.saveToken(lanIp, "stale-old-token")
                remote.connect(tv)
                awaitConnectionState(remote, TvConnectionState.ERROR)
                assertNull("Stale token must be cleared on unauthorized", remote.getSavedToken(lanIp))
                assertTrue(remote.statusMessage.value.contains("denied", ignoreCase = true))
            } finally {
                remote.close()
            }
        }

        // Case B: Older Samsung 7 TV with port 8002 closed -> automatic fallback to legacy ws:// port!
        DummySamsung7TvServer(
            hostIp = lanIp,
            tempDir = tempFolder.newFolder("dummy-tv-legacy"),
            restPortRequested = 0,
            enableSecureWs = false,
            enableLegacyWs = true
        ).use { legacyTv ->
            val tv = SamsungTvDevice("legacy-tv", "Samsung MU7000", lanIp, tokenAuthSupport = true, isSeries7 = true)
            val remote = SamsungTizenRemote(null, securePort = legacyTv.secureWsPort, legacyPort = legacyTv.legacyWsPort)
            try {
                remote.connect(tv)
                awaitConnectionState(remote, TvConnectionState.CONNECTED)
                assertTrue(remote.sendKey(SamsungRemoteKey.ENTER))
                val msg = JSONObject(requireNotNull(legacyTv.awaitMessage()))
                assertEquals("KEY_ENTER", msg.getJSONObject("params").getString("DataOfCmd"))
            } finally {
                remote.close()
            }
        }

        // Case C: Rogue MITM Dummy TV presents a DIFFERENT certificate on the exact same IP & port -> REJECTED!
        val tv = SamsungTvDevice("pin-tv", "Samsung 7 TV", lanIp, tokenAuthSupport = true, isSeries7 = true)
        val sharedRemote: SamsungTizenRemote
        val fixedPort: Int
        DummySamsung7TvServer(hostIp = lanIp, tempDir = tempFolder.newFolder("mitm-1"), restPortRequested = 0, enableSecureWs = true).use { tv1 ->
            fixedPort = tv1.secureWsPort
            sharedRemote = SamsungTizenRemote(null, securePort = fixedPort, legacyPort = tv1.legacyWsPort)
            sharedRemote.connect(tv)
            awaitConnectionState(sharedRemote, TvConnectionState.CONNECTED)
            sharedRemote.disconnect()
        }
        try {
            DummySamsung7TvServer(
                hostIp = lanIp,
                tempDir = tempFolder.newFolder("mitm-2"),
                restPortRequested = 0,
                secureWsPortRequested = fixedPort,
                enableSecureWs = true
            ).use {
                sharedRemote.connect(tv)
                awaitConnectionState(sharedRemote, TvConnectionState.ERROR)
                assertTrue(
                    "Expected TLS verification error for MITM cert, got: ${sharedRemote.statusMessage.value}",
                    sharedRemote.statusMessage.value.contains("TLS", ignoreCase = true) ||
                        sharedRemote.statusMessage.value.contains("certificate", ignoreCase = true)
                )
            }
        } finally {
            sharedRemote.close()
        }
    }
}
