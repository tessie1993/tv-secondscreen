package com.samsungsecondscreen

import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.apps.OpenAppPicker
import com.samsungsecondscreen.service.SecondScreenSession
import com.samsungsecondscreen.tv.SamsungTizenRemote
import com.samsungsecondscreen.tv.SamsungTvDiscovery
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class TrackpadAndSplitScreenTest {

    @Test
    fun buildsValidTizenProcessMouseMovePayload() {
        val raw = SamsungTizenRemote.buildMouseMovePayload(x = 1280, y = 720, timestampMs = 1700000000000L)
        val json = JSONObject(raw)
        assertEquals("ms.remote.control", json.getString("method"))
        val params = json.getJSONObject("params")
        assertEquals("Move", params.getString("Cmd"))
        assertEquals("ProcessMouseDevice", params.getString("TypeOfRemote"))
        val pos = params.getJSONObject("Position")
        assertEquals(1280, pos.getInt("x"))
        assertEquals(720, pos.getInt("y"))
        assertEquals("1700000000000", pos.getString("Time"))
    }

    @Test
    fun buildsValidTizenMouseClickPayloads() {
        val left = JSONObject(SamsungTizenRemote.buildMouseClickPayload(rightClick = false))
        assertEquals("LeftClick", left.getJSONObject("params").getString("Cmd"))
        assertEquals("ProcessMouseDevice", left.getJSONObject("params").getString("TypeOfRemote"))

        val right = JSONObject(SamsungTizenRemote.buildMouseClickPayload(rightClick = true))
        assertEquals("RightClick", right.getJSONObject("params").getString("Cmd"))
        assertEquals("ProcessMouseDevice", right.getJSONObject("params").getString("TypeOfRemote"))
    }

    @Test
    fun buildsValidTizenKeyboardInputPayloads() {
        val input = JSONObject(SamsungTizenRemote.buildInputStringPayload("Samsung TV 4K"))
        val params = input.getJSONObject("params")
        assertEquals("SendInputString", params.getString("TypeOfRemote"))
        assertEquals("base64", params.getString("DataOfCmd"))
        val decoded = String(Base64.getDecoder().decode(params.getString("Cmd")), Charsets.UTF_8)
        assertEquals("Samsung TV 4K", decoded)

        val end = JSONObject(SamsungTizenRemote.buildInputEndPayload())
        assertEquals("SendInputEnd", end.getJSONObject("params").getString("TypeOfRemote"))
    }

    @Test
    fun computesExactNonOverlappingSplitBoundsFor1_2_And_3Screens() {
        val one = OpenAppPicker.computeSideBySideBounds(1920, 1080, 1)
        assertEquals(1, one.size)
        assertEquals(0, one[0].left)
        assertEquals(1920, one[0].right)
        assertEquals("1920×1080", one[0].resolutionLabel())

        val two = OpenAppPicker.computeSideBySideBounds(1920, 1080, 2)
        assertEquals(2, two.size)
        assertEquals(0, two[0].left)
        assertEquals(960, two[0].right)
        assertEquals(960, two[1].left)
        assertEquals(1920, two[1].right)

        // Odd width must still cover full right edge with zero 1px gap
        val three = OpenAppPicker.computeSideBySideBounds(1921, 1080, 3)
        assertEquals(3, three.size)
        assertEquals(0, three[0].left)
        assertEquals(three[0].right, three[1].left)
        assertEquals(three[1].right, three[2].left)
        assertEquals(1921, three[2].right)
        assertTrue(three.all { it.top == 0 && it.bottom == 1080 })
    }

    @Test
    fun secondScreenSessionManagesSlotsClampingAndSwapping() {
        val appA = LaunchableApp("com.example.a", "App A")
        val appB = LaunchableApp("com.example.b", "App B")
        SecondScreenSession.setSplitCount(99)
        assertEquals(3, SecondScreenSession.state.value.splitCount)

        SecondScreenSession.setSplitCount(0)
        assertEquals(1, SecondScreenSession.state.value.splitCount)

        SecondScreenSession.assignSlotApp(0, appA)
        SecondScreenSession.assignSlotApp(1, appB)
        assertEquals(appA, SecondScreenSession.state.value.slotApps[0])
        assertEquals(appB, SecondScreenSession.state.value.slotApps[1])

        SecondScreenSession.swapSlots(0, 1)
        assertEquals(appB, SecondScreenSession.state.value.slotApps[0])
        assertEquals(appA, SecondScreenSession.state.value.slotApps[1])

        // Clean up shared singleton state
        SecondScreenSession.assignSlotApp(0, null)
        SecondScreenSession.assignSlotApp(1, null)
        SecondScreenSession.setSplitCount(2)
    }

    @Test
    fun rejectsNonSamsungJsonPayloadsCleanly() {
        assertNull(SamsungTvDiscovery.parseSamsungInfoJson("192.168.1.99", "{}"))
        assertNull(SamsungTvDiscovery.parseSamsungInfoJson("192.168.1.99", """{"router":"Netgear"}"""))
        assertNull(SamsungTvDiscovery.parseSamsungInfoJson("192.168.1.99", "not json"))
    }
}
