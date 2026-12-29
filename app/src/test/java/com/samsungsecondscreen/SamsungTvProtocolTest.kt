package com.samsungsecondscreen

import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.tv.SamsungTizenRemote
import com.samsungsecondscreen.tv.SamsungTvDevice
import com.samsungsecondscreen.tv.SamsungTvDiscovery
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungTvProtocolTest {

    @Test
    fun detectsSamsung7SeriesModels() {
        assertTrue(SamsungTvDevice.detectSeries7("[TV] Samsung 7 Series (55)", "UE55TU7000WXXN"))
        assertTrue(SamsungTvDevice.detectSeries7("Living Room TV", "UN50AU7000FXZA"))
        assertTrue(SamsungTvDevice.detectSeries7("Bedroom", "UE43CU7100KXXU"))
        assertTrue(SamsungTvDevice.detectSeries7("Office", "UN65DU7200FXZA"))
        assertTrue(SamsungTvDevice.detectSeries7("Lounge", "UE55RU7400"))
        assertFalse(SamsungTvDevice.detectSeries7("LG WebOS TV", "OLED55C3"))
    }

    @Test
    fun parsesSamsungRestApiV2Info() {
        val sampleJson = """
            {
              "device": {
                "OS": "Tizen",
                "TokenAuthSupport": "true",
                "id": "uuid:1234-5678",
                "ip": "192.168.1.42",
                "modelName": "UE55TU7000WXXN",
                "name": "[TV] Samsung 7 Series (55)",
                "resolution": "3840x2160",
                "wifiMac": "AA:BB:CC:DD:EE:FF"
              },
              "id": "uuid:1234-5678",
              "name": "[TV] Samsung 7 Series (55)"
            }
        """.trimIndent()

        val tv = SamsungTvDiscovery.parseSamsungInfoJson("192.168.1.42", sampleJson)
        assertNotNull(tv)
        assertEquals("Samsung 7 Series (55)", tv!!.displayTitle)
        assertEquals("UE55TU7000WXXN", tv.modelName)
        assertEquals("AA:BB:CC:DD:EE:FF", tv.wifiMac)
        assertTrue(tv.tokenAuthSupport)
        assertTrue(tv.isSeries7)
    }

    @Test
    fun extractsHostFromSsdpResponse() {
        val response = """
            HTTP/1.1 200 OK
            CACHE-CONTROL: max-age=1800
            LOCATION: http://192.168.1.88:9197/dmr
            ST: urn:samsung.com:device:RemoteControlReceiver:1
        """.trimIndent()

        assertEquals("192.168.1.88", SamsungTvDiscovery.extractHostFromSsdpResponse(response))
    }

    @Test
    fun buildsTizenWebSocketAndRemoteKeyPayloads() {
        val wssUrl = SamsungTizenRemote.buildWebSocketUrl(
            ipAddress = "192.168.1.42",
            appName = "Tv secondscreen",
            useSecurePort = true,
            token = "98765432"
        )
        assertTrue(wssUrl.startsWith("wss://192.168.1.42:8002/api/v2/channels/samsung.remote.control?name="))
        assertTrue(wssUrl.endsWith("&token=98765432"))

        val keyJson = JSONObject(SamsungTizenRemote.buildRemoteKeyPayload(SamsungRemoteKey.VOL_UP))
        assertEquals("KEY_VOLUP", keyJson.getJSONObject("params").getString("DataOfCmd"))
    }

    @Test
    fun buildsValidWakeOnLanMagicPacket() {
        val packet = SamsungTizenRemote.buildWakeOnLanPacket("AA:BB:CC:DD:EE:FF")
        assertEquals(102, packet.size)
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }
        assertEquals(0xAA.toByte(), packet[6])
        assertEquals(0xFF.toByte(), packet[11])
        assertEquals(0xAA.toByte(), packet[96])
        assertEquals(0xFF.toByte(), packet[101])
    }
}
