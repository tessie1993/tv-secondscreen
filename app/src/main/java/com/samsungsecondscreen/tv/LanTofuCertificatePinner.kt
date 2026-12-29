package com.samsungsecondscreen.tv

import android.content.SharedPreferences
import okhttp3.OkHttpClient
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Persistence contract for Trust-On-First-Use (TOFU) LAN TV certificate pins.
 */
interface CertificatePinStore {
    fun getPinnedFingerprint(host: String): String?
    fun getPinnedCertificateDer(host: String): ByteArray?
    fun savePin(host: String, sha256Hex: String, certDer: ByteArray)
    fun clearPin(host: String)
}

/**
 * In-memory TOFU pin store used for unit testing or contexts without [SharedPreferences].
 */
class InMemoryCertificatePinStore : CertificatePinStore {
    private val fingerprints = ConcurrentHashMap<String, String>()
    private val certsDer = ConcurrentHashMap<String, ByteArray>()

    override fun getPinnedFingerprint(host: String): String? = fingerprints[host]

    override fun getPinnedCertificateDer(host: String): ByteArray? = certsDer[host]?.copyOf()

    override fun savePin(host: String, sha256Hex: String, certDer: ByteArray) {
        fingerprints[host] = sha256Hex
        certsDer[host] = certDer.copyOf()
    }

    override fun clearPin(host: String) {
        fingerprints.remove(host)
        certsDer.remove(host)
    }
}

/**
 * [SharedPreferences]-backed TOFU pin store keyed strictly by RFC 1918 LAN IP address.
 */
class SharedPreferencesPinStore(
    private val prefs: SharedPreferences
) : CertificatePinStore {
    override fun getPinnedFingerprint(host: String): String? =
        prefs.getString("cert_sha256_$host", null)

    override fun getPinnedCertificateDer(host: String): ByteArray? {
        val encoded = prefs.getString("cert_der_$host", null) ?: return null
        return runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()
    }

    override fun savePin(host: String, sha256Hex: String, certDer: ByteArray) {
        val encoded = Base64.getEncoder().encodeToString(certDer)
        prefs.edit()
            .putString("cert_sha256_$host", sha256Hex)
            .putString("cert_der_$host", encoded)
            .apply()
    }

    override fun clearPin(host: String) {
        prefs.edit()
            .remove("cert_sha256_$host")
            .remove("cert_der_$host")
            .apply()
    }
}

/**
 * RFC 1918 LAN-scoped Trust-On-First-Use (TOFU) certificate validator and pinner for Samsung Tizen TVs.
 *
 * Uses Android's platform [TrustManagerFactory] exclusively (no custom [X509TrustManager] subclass):
 * 1. Delegates to Android's default system CA [TrustManagerFactory] first.
 * 2. If system trust fails, allows TOFU pinning ONLY when:
 *    - The target host is a strictly parsed RFC 1918 private IPv4 address (`10.0.0.0/8`,
 *      `172.16.0.0/12`, or `192.168.0.0/16`).
 *    - The certificate chain is non-empty and the leaf X.509 certificate passes [X509Certificate.checkValidity].
 *    - Either no pin exists yet for that LAN host (first connection -> pin SHA-256 + DER),
 *      or the leaf certificate's SHA-256 matches the previously pinned fingerprint.
 * 3. Configures OkHttp using a platform [TrustManagerFactory] initialized with an in-memory [KeyStore]
 *    containing ONLY the verified pinned leaf certificate, plus strict RFC 1918 fingerprint-checked
 *    hostname verification.
 */
class LanTofuCertificatePinner(
    private val pinStore: CertificatePinStore,
    private val systemTrustManager: X509TrustManager = loadSystemTrustManager()
) {
    private val pinLock = Any()

    companion object {
        private const val TLS_CONTENT_ALERT = 0x15
        private const val TLS_CONTENT_HANDSHAKE = 0x16
        private const val TLS_HANDSHAKE_CERTIFICATE = 0x0B
        private const val TLS_HANDSHAKE_SERVER_HELLO_DONE = 0x0E

        /**
         * Strictly validates whether [host] is a canonical RFC 1918 private IPv4 address:
         * - `10.0.0.0/8` (`10.x.x.x`)
         * - `172.16.0.0/12` (`172.16.x.x` .. `172.31.x.x`)
         * - `192.168.0.0/16` (`192.168.x.x`)
         */
        fun isPrivateLanHost(host: String): Boolean {
            if (host.isEmpty() || host.length > 15) return false
            val parts = host.split('.')
            if (parts.size != 4) return false

            val octets = IntArray(4)
            for (i in 0 until 4) {
                val part = parts[i]
                if (part.isEmpty() || part.length > 3) return false
                if (part.length > 1 && part[0] == '0') return false
                for (ch in part) {
                    if (ch !in '0'..'9') return false
                }
                val value = part.toIntOrNull() ?: return false
                if (value !in 0..255) return false
                octets[i] = value
            }

            return when {
                octets[0] == 10 -> true
                octets[0] == 172 && octets[1] in 16..31 -> true
                octets[0] == 192 && octets[1] == 168 -> true
                else -> false
            }
        }

        fun sha256Fingerprint(cert: X509Certificate): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            val hex = StringBuilder(digest.size * 2)
            for (b in digest) {
                hex.append(String.format("%02x", b.toInt() and 0xFF))
            }
            return hex.toString()
        }

        fun loadSystemTrustManager(): X509TrustManager {
            val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            factory.init(null as KeyStore?)
            return factory.trustManagers
                .filterIsInstance<X509TrustManager>()
                .firstOrNull()
                ?: throw IllegalStateException("No default platform X509TrustManager available")
        }

        /**
         * Builds a platform [X509TrustManager] backed by an in-memory [KeyStore] trusting ONLY [pinnedCert].
         */
        fun createPinnedTrustManager(pinnedCert: X509Certificate): X509TrustManager {
            val keyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                load(null, null)
                setCertificateEntry("samsung-tv-lan-pin", pinnedCert)
            }
            val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            factory.init(keyStore)
            return factory.trustManagers
                .filterIsInstance<X509TrustManager>()
                .firstOrNull()
                ?: throw IllegalStateException("Unable to create platform TrustManager for pinned certificate")
        }

        fun decodeCertificate(derBytes: ByteArray): X509Certificate {
            val certFactory = CertificateFactory.getInstance("X.509")
            return certFactory.generateCertificate(ByteArrayInputStream(derBytes)) as X509Certificate
        }

        /**
         * Performs a lightweight TLS 1.2 ClientHello probe to read the server's plaintext X.509
         * Certificate handshake message (RFC 5246 §7.4.2) without disabling platform TLS verification.
         */
        @Throws(IOException::class, CertificateException::class)
        fun fetchTls12PeerCertificates(
            host: String,
            port: Int,
            connectTimeoutMs: Int = 3500
        ): Array<X509Certificate> {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
                socket.soTimeout = connectTimeoutMs

                val out = socket.getOutputStream()
                out.write(buildTls12ClientHello())
                out.flush()

                val input = DataInputStream(socket.getInputStream())
                val handshakeBuffer = ByteArrayOutputStream()
                val certFactory = CertificateFactory.getInstance("X.509")

                var recordsRead = 0
                while (recordsRead < 32) {
                    val contentType = input.read()
                    if (contentType == -1) break
                    val versionMajor = input.read()
                    val versionMinor = input.read()
                    val recordLenHi = input.read()
                    val recordLenLo = input.read()
                    if (versionMajor == -1 || versionMinor == -1 || recordLenHi == -1 || recordLenLo == -1) {
                        throw EOFException("Truncated TLS record header from $host:$port")
                    }
                    val recordLen = (recordLenHi shl 8) or recordLenLo
                    if (recordLen !in 0..20480) {
                        throw IOException("Invalid TLS record length ($recordLen) from $host:$port")
                    }
                    val payload = ByteArray(recordLen)
                    input.readFully(payload)
                    recordsRead++

                    if (contentType == TLS_CONTENT_ALERT) {
                        val level = payload.getOrNull(0)?.toInt()?.and(0xFF) ?: -1
                        val desc = payload.getOrNull(1)?.toInt()?.and(0xFF) ?: -1
                        throw IOException("TLS alert (level=$level, desc=$desc) from $host:$port")
                    }
                    if (contentType != TLS_CONTENT_HANDSHAKE) {
                        continue
                    }

                    handshakeBuffer.write(payload)
                    val parsed = tryParseCertificateMessage(handshakeBuffer.toByteArray(), certFactory)
                    if (parsed != null) {
                        return parsed
                    }
                }
            }
            throw CertificateException("Server $host:$port did not send an X.509 certificate chain")
        }

        private fun tryParseCertificateMessage(
            bytes: ByteArray,
            certFactory: CertificateFactory
        ): Array<X509Certificate>? {
            var offset = 0
            while (offset + 4 <= bytes.size) {
                val hsType = bytes[offset].toInt() and 0xFF
                val hsLen = ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                    ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 3].toInt() and 0xFF)
                val bodyStart = offset + 4
                val bodyEnd = bodyStart + hsLen
                if (bodyEnd > bytes.size) {
                    // Fragmented across another TLS record; wait for more bytes
                    return null
                }

                if (hsType == TLS_HANDSHAKE_CERTIFICATE) {
                    if (hsLen < 3) {
                        throw CertificateException("Malformed TLS Certificate handshake message")
                    }
                    val listLen = ((bytes[bodyStart].toInt() and 0xFF) shl 16) or
                        ((bytes[bodyStart + 1].toInt() and 0xFF) shl 8) or
                        (bytes[bodyStart + 2].toInt() and 0xFF)
                    var pos = bodyStart + 3
                    val listEnd = minOf(pos + listLen, bodyEnd)
                    val certs = ArrayList<X509Certificate>()
                    while (pos + 3 <= listEnd) {
                        val certLen = ((bytes[pos].toInt() and 0xFF) shl 16) or
                            ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
                            (bytes[pos + 2].toInt() and 0xFF)
                        pos += 3
                        if (certLen <= 0 || pos + certLen > listEnd) {
                            throw CertificateException("Malformed DER certificate entry in TLS chain")
                        }
                        val cert = certFactory.generateCertificate(
                            ByteArrayInputStream(bytes, pos, certLen)
                        ) as X509Certificate
                        certs.add(cert)
                        pos += certLen
                    }
                    if (certs.isEmpty()) {
                        throw CertificateException("Empty TLS Certificate handshake message")
                    }
                    return certs.toTypedArray()
                }
                if (hsType == TLS_HANDSHAKE_SERVER_HELLO_DONE) {
                    throw CertificateException("Server completed TLS hello without sending a certificate")
                }

                offset = bodyEnd
            }
            return null
        }

        private fun buildTls12ClientHello(): ByteArray {
            val random = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val cipherSuites = intArrayOf(
                0xC02F, // TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256
                0xC030, // TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384
                0xC02B, // TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256
                0xC02C, // TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384
                0xC013, // TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA
                0xC014, // TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA
                0x009C, // TLS_RSA_WITH_AES_128_GCM_SHA256
                0x009D, // TLS_RSA_WITH_AES_256_GCM_SHA384
                0x002F, // TLS_RSA_WITH_AES_128_CBC_SHA
                0x0035  // TLS_RSA_WITH_AES_256_CBC_SHA
            )

            val extensions = ByteArrayOutputStream().apply {
                // supported_groups (0x000A): x25519, secp256r1, secp384r1
                writeU16(0x000A)
                writeU16(8)
                writeU16(6)
                writeU16(0x001D)
                writeU16(0x0017)
                writeU16(0x0018)

                // ec_point_formats (0x000B): uncompressed
                writeU16(0x000B)
                writeU16(2)
                write(1)
                write(0)

                // signature_algorithms (0x000D)
                val sigAlgs = intArrayOf(
                    0x0401, 0x0501, 0x0601,
                    0x0403, 0x0503, 0x0603,
                    0x0804, 0x0805, 0x0806,
                    0x0201
                )
                writeU16(0x000D)
                writeU16(2 + sigAlgs.size * 2)
                writeU16(sigAlgs.size * 2)
                for (alg in sigAlgs) writeU16(alg)
            }.toByteArray()

            val body = ByteArrayOutputStream().apply {
                // client_version: TLS 1.2 (0x0303)
                write(0x03)
                write(0x03)
                write(random)
                // session_id length = 0
                write(0x00)
                // cipher_suites
                writeU16(cipherSuites.size * 2)
                for (cs in cipherSuites) writeU16(cs)
                // compression_methods: 1 (null)
                write(0x01)
                write(0x00)
                // extensions
                writeU16(extensions.size)
                write(extensions)
            }.toByteArray()

            val handshake = ByteArrayOutputStream().apply {
                write(0x01) // ClientHello
                write((body.size ushr 16) and 0xFF)
                write((body.size ushr 8) and 0xFF)
                write(body.size and 0xFF)
                write(body)
            }.toByteArray()

            return ByteArrayOutputStream().apply {
                write(TLS_CONTENT_HANDSHAKE)
                write(0x03)
                write(0x01) // TLS 1.0 record layer version for broad server compatibility
                writeU16(handshake.size)
                write(handshake)
            }.toByteArray()
        }

        private fun ByteArrayOutputStream.writeU16(value: Int) {
            write((value ushr 8) and 0xFF)
            write(value and 0xFF)
        }
    }

    /**
     * Verifies [chain] against Android's default system [TrustManagerFactory] first.
     * On [CertificateException], applies RFC 1918 LAN-scoped TOFU certificate pinning:
     * - Rejects non-LAN hosts with [CertificateException].
     * - Rejects empty/malformed/expired chains with [CertificateException].
     * - Pins the leaf SHA-256 fingerprint on first connection to a LAN IP.
     * - Rejects any subsequent connection to the same LAN IP whose leaf SHA-256 differs.
     */
    @Throws(CertificateException::class)
    fun verifyOrPinCertificate(
        host: String,
        chain: Array<out X509Certificate>?,
        authType: String = "RSA"
    ): X509Certificate {
        if (chain.isNullOrEmpty()) {
            throw CertificateException("Empty server certificate chain for $host")
        }

        try {
            systemTrustManager.checkServerTrusted(chain, authType)
            return chain[0]
        } catch (systemError: CertificateException) {
            if (!isPrivateLanHost(host)) {
                throw CertificateException(
                    "Untrusted TLS certificate for non-LAN host '$host': ${systemError.message}",
                    systemError
                )
            }
        }

        val leaf = chain[0]
        leaf.checkValidity()
        if (leaf.publicKey == null || leaf.encoded.isEmpty()) {
            throw CertificateException("Malformed X.509 leaf certificate from LAN host $host")
        }

        val fingerprint = sha256Fingerprint(leaf)
        synchronized(pinLock) {
            val pinned = pinStore.getPinnedFingerprint(host)
            if (pinned == null) {
                pinStore.savePin(host, fingerprint, leaf.encoded)
            } else {
                val expectedBytes = pinned.toByteArray(Charsets.US_ASCII)
                val actualBytes = fingerprint.toByteArray(Charsets.US_ASCII)
                if (!MessageDigest.isEqual(expectedBytes, actualBytes)) {
                    throw CertificateException(
                        "TLS certificate fingerprint mismatch for LAN TV $host (expected $pinned, received $fingerprint)"
                    )
                }
            }
        }
        return leaf
    }

    fun getPinnedFingerprint(host: String): String? = pinStore.getPinnedFingerprint(host)

    fun clearPin(host: String) {
        synchronized(pinLock) {
            pinStore.clearPin(host)
        }
    }

    /**
     * Resolves an [OkHttpClient] pinned to the verified LAN TV certificate using Android's
     * platform [TrustManagerFactory]. For non-LAN hosts, returns a standard system-trusted client.
     */
    @Throws(IOException::class, CertificateException::class)
    fun createOkHttpClientForHost(
        host: String,
        port: Int,
        baseBuilder: () -> OkHttpClient.Builder
    ): OkHttpClient {
        if (!isPrivateLanHost(host)) {
            return baseBuilder().build()
        }

        val pinnedCert = resolveOrEnrollLanCertificate(host, port)
        val pinnedFingerprint = sha256Fingerprint(pinnedCert)
        val platformTrustManager = createPinnedTrustManager(pinnedCert)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(platformTrustManager), SecureRandom())
        }

        return baseBuilder()
            .sslSocketFactory(sslContext.socketFactory, platformTrustManager)
            .hostnameVerifier { hostname, session ->
                if (!isPrivateLanHost(hostname)) {
                    return@hostnameVerifier HttpsURLConnection.getDefaultHostnameVerifier()
                        .verify(hostname, session)
                }
                if (hostname != host) return@hostnameVerifier false
                val peerLeaf = runCatching {
                    session.peerCertificates?.firstOrNull() as? X509Certificate
                }.getOrNull() ?: return@hostnameVerifier false
                val peerFp = runCatching { sha256Fingerprint(peerLeaf) }.getOrNull()
                    ?: return@hostnameVerifier false
                MessageDigest.isEqual(
                    pinnedFingerprint.toByteArray(Charsets.US_ASCII),
                    peerFp.toByteArray(Charsets.US_ASCII)
                )
            }
            .build()
    }

    @Throws(IOException::class, CertificateException::class)
    private fun resolveOrEnrollLanCertificate(host: String, port: Int): X509Certificate {
        val existingDer = synchronized(pinLock) { pinStore.getPinnedCertificateDer(host) }
        val existingFp = synchronized(pinLock) { pinStore.getPinnedFingerprint(host) }
        if (existingDer != null && existingFp != null) {
            val cached = runCatching { decodeCertificate(existingDer) }.getOrNull()
            if (cached != null) {
                val cachedFp = sha256Fingerprint(cached)
                if (cachedFp == existingFp) {
                    cached.checkValidity()
                    return cached
                }
            }
        }

        val chain = fetchTls12PeerCertificates(host, port)
        return verifyOrPinCertificate(host, chain)
    }
}
