package com.samsungsecondscreen

import com.samsungsecondscreen.tv.InMemoryCertificatePinStore
import com.samsungsecondscreen.tv.LanTofuCertificatePinner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.X509Certificate
import java.util.concurrent.Executors
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket

class LanTofuCertificatePinnerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun generateSelfSignedKeystore(
        alias: String,
        cn: String,
        startDate: String? = null,
        validityDays: Int = 30
    ): Pair<KeyStore, X509Certificate> {
        val ksFile = File(tempFolder.newFolder(), "$alias.p12")
        val cmd = mutableListOf(
            "keytool", "-genkeypair",
            "-alias", alias,
            "-keyalg", "RSA",
            "-keysize", "2048",
            "-storetype", "PKCS12",
            "-keystore", ksFile.absolutePath,
            "-storepass", "testpass",
            "-keypass", "testpass",
            "-dname", "CN=$cn, OU=Test, O=SamsungSecondScreen, C=US",
            "-validity", validityDays.toString()
        )
        if (startDate != null) {
            cmd.add("-startdate")
            cmd.add(startDate)
        }
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val output = proc.inputStream.bufferedReader().readText()
        val exitCode = proc.waitFor()
        assertEquals("keytool failed: $output", 0, exitCode)

        val ks = KeyStore.getInstance("PKCS12")
        FileInputStream(ksFile).use { ks.load(it, "testpass".toCharArray()) }
        val cert = ks.getCertificate(alias) as X509Certificate
        return ks to cert
    }

    @Test
    fun validatesRfc1918PrivateLanHostsStrictly() {
        // Valid RFC 1918 addresses
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("10.0.0.1"))
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("10.255.255.254"))
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("172.16.0.1"))
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("172.24.88.12"))
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("172.31.255.254"))
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("192.168.0.1"))
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("192.168.1.42"))
        assertTrue(LanTofuCertificatePinner.isPrivateLanHost("192.168.255.254"))

        // Public 172.x outside 172.16.0.0/12 MUST be rejected (fixes old startsWith("172.") bug)
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("172.15.255.254"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("172.32.0.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("172.0.0.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("172.217.14.206"))

        // Public, loopback, link-local, malformed, and hostnames MUST be rejected
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("8.8.8.8"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("1.1.1.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("127.0.0.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("localhost"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("169.254.1.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("192.167.1.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("192.169.1.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("11.0.0.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("256.168.1.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("192.168.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("192.168.1.1.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("010.0.0.1"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost(""))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost(" 192.168.1.42"))
        assertFalse(LanTofuCertificatePinner.isPrivateLanHost("tv.local"))
    }

    @Test
    fun tofuPinsFirstLanCertAcceptsReconnectAndRejectsMitmMismatch() {
        val store = InMemoryCertificatePinStore()
        val pinner = LanTofuCertificatePinner(store)

        val (_, certA) = generateSelfSignedKeystore("tvA", "SmartViewSDK-A")
        val (_, certB) = generateSelfSignedKeystore("tvB", "SmartViewSDK-B")
        val fpA = LanTofuCertificatePinner.sha256Fingerprint(certA)
        val fpB = LanTofuCertificatePinner.sha256Fingerprint(certB)
        assertNotEquals(fpA, fpB)

        // 1. First connection to RFC 1918 LAN IP pins cert A
        val enrolled = pinner.verifyOrPinCertificate("192.168.1.42", arrayOf(certA))
        assertEquals(fpA, LanTofuCertificatePinner.sha256Fingerprint(enrolled))
        assertEquals(fpA, store.getPinnedFingerprint("192.168.1.42"))

        // 2. Subsequent connection with identical cert A succeeds
        val reconnected = pinner.verifyOrPinCertificate("192.168.1.42", arrayOf(certA))
        assertEquals(fpA, LanTofuCertificatePinner.sha256Fingerprint(reconnected))

        // 3. Subsequent connection with DIFFERENT cert B MUST throw CertificateException
        try {
            pinner.verifyOrPinCertificate("192.168.1.42", arrayOf(certB))
            fail("Expected CertificateException for mismatched pinned LAN cert")
        } catch (expected: CertificateException) {
            assertTrue(expected.message.orEmpty().contains("mismatch", ignoreCase = true))
        }

        // 4. Clearing the pin allows re-enrollment of cert B
        pinner.clearPin("192.168.1.42")
        val reEnrolled = pinner.verifyOrPinCertificate("192.168.1.42", arrayOf(certB))
        assertEquals(fpB, LanTofuCertificatePinner.sha256Fingerprint(reEnrolled))
    }

    @Test
    fun rejectsSelfSignedCertForNonLanHostsAndEmptyChains() {
        val store = InMemoryCertificatePinStore()
        val pinner = LanTofuCertificatePinner(store)
        val (_, selfSigned) = generateSelfSignedKeystore("pub", "UntrustedPublic")

        for (host in listOf("8.8.8.8", "127.0.0.1", "172.15.0.1", "172.32.0.1", "example.com")) {
            try {
                pinner.verifyOrPinCertificate(host, arrayOf(selfSigned))
                fail("Expected CertificateException for non-LAN host $host")
            } catch (expected: CertificateException) {
                assertTrue(expected.message.orEmpty().contains("non-LAN", ignoreCase = true))
            }
        }

        try {
            pinner.verifyOrPinCertificate("192.168.1.42", emptyArray())
            fail("Expected CertificateException for empty certificate chain")
        } catch (_: CertificateException) {
            // expected
        }

        try {
            pinner.verifyOrPinCertificate("192.168.1.42", null)
            fail("Expected CertificateException for null certificate chain")
        } catch (_: CertificateException) {
            // expected
        }
    }

    @Test
    fun rejectsExpiredSelfSignedLanCertificate() {
        val store = InMemoryCertificatePinStore()
        val pinner = LanTofuCertificatePinner(store)
        val (_, expiredCert) = generateSelfSignedKeystore(
            alias = "expired",
            cn = "ExpiredTv",
            startDate = "-30d",
            validityDays = 1
        )

        try {
            pinner.verifyOrPinCertificate("10.0.0.55", arrayOf(expiredCert))
            fail("Expected CertificateExpiredException for expired LAN cert")
        } catch (_: CertificateExpiredException) {
            // expected
        }
        assertEquals(null, store.getPinnedFingerprint("10.0.0.55"))
    }

    @Test
    fun fetchesRealTls12LeafCertificateAndEnforcesPlatformPinnedTrustManager() {
        val (ksA, certA) = generateSelfSignedKeystore("tlsServerA", "SamsungTV-8002")
        val (_, certB) = generateSelfSignedKeystore("tlsServerB", "RogueTV-8002")

        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(ksA, "testpass".toCharArray())
        }
        val serverSsl = SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, null, SecureRandom())
        }

        val executor = Executors.newSingleThreadExecutor()
        val serverSocket = serverSsl.serverSocketFactory.createServerSocket(0) as SSLServerSocket
        try {
            val port = serverSocket.localPort
            executor.submit {
                runCatching {
                    serverSocket.accept().use { client ->
                        (client as javax.net.ssl.SSLSocket).startHandshake()
                    }
                }
            }

            val fetchedChain = LanTofuCertificatePinner.fetchTls12PeerCertificates("127.0.0.1", port)
            assertTrue(fetchedChain.isNotEmpty())
            assertEquals(
                LanTofuCertificatePinner.sha256Fingerprint(certA),
                LanTofuCertificatePinner.sha256Fingerprint(fetchedChain[0])
            )

            // Verify platform KeyStore-backed TrustManager accepts pinned certA and rejects rogue certB
            val pinnedTm = LanTofuCertificatePinner.createPinnedTrustManager(fetchedChain[0])
            pinnedTm.checkServerTrusted(arrayOf(certA), "RSA")

            try {
                pinnedTm.checkServerTrusted(arrayOf(certB), "RSA")
                fail("Expected platform pinned TrustManager to reject unpinned certB")
            } catch (_: CertificateException) {
                // expected
            }
        } finally {
            runCatching { serverSocket.close() }
            executor.shutdownNow()
        }
    }
}
