package com.samsungsecondscreen

import com.samsungsecondscreen.tv.SamsungTizenRemote
import com.samsungsecondscreen.tv.SamsungTvDevice
import com.samsungsecondscreen.tv.TvConnectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

class SamsungTizenRemoteTest {

    private fun allocateClosedPort(): Int {
        ServerSocket(0).use { sock ->
            return sock.localPort
        }
    }

    @Test
    fun transitionsCleanlyToErrorAfterBoundedPort8001FallbackOnRefusedLocalhostPorts() {
        val closedSecurePort = allocateClosedPort()
        val closedLegacyPort = allocateClosedPort()

        val remote = SamsungTizenRemote(
            context = null,
            securePort = closedSecurePort,
            legacyPort = closedLegacyPort
        )
        try {
            val unreachableTv = SamsungTvDevice(
                id = "test-unreachable-tv",
                name = "Samsung 7 Test TV",
                ipAddress = "127.0.0.1",
                modelName = "UE55TU7000",
                tokenAuthSupport = true,
                isSeries7 = true
            )

            remote.connect(unreachableTv)

            val deadlineMs = System.currentTimeMillis() + 5000L
            while (remote.connectionState.value != TvConnectionState.ERROR &&
                System.currentTimeMillis() < deadlineMs
            ) {
                Thread.sleep(25)
            }

            assertEquals(
                "Expected finite fallback to terminate in ERROR instead of infinite reconnect loop",
                TvConnectionState.ERROR,
                remote.connectionState.value
            )
            assertTrue(
                "Expected informative error message, got: ${remote.statusMessage.value}",
                remote.statusMessage.value.contains("failed", ignoreCase = true)
            )

            // Confirm state stays ERROR and does not re-enter CONNECTING
            Thread.sleep(150)
            assertEquals(TvConnectionState.ERROR, remote.connectionState.value)
        } finally {
            remote.disconnect()
        }
    }

    @Test
    fun delegatesPrivateLanHostValidation() {
        assertTrue(SamsungTizenRemote.isPrivateLanHost("192.168.1.50"))
        assertTrue(SamsungTizenRemote.isPrivateLanHost("172.16.0.10"))
        assertFalse(SamsungTizenRemote.isPrivateLanHost("172.32.0.10"))
        assertFalse(SamsungTizenRemote.isPrivateLanHost("8.8.8.8"))
    }
}
