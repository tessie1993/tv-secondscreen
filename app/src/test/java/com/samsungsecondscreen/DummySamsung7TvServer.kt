package com.samsungsecondscreen

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket

/**
 * Live Dummy Samsung 7 Series Smart TV (Tizen OS) network simulator for end-to-end testing.
 *
 * Speaks the real Samsung 7 TV LAN protocols over real TCP/TLS/WebSocket/UDP sockets:
 * - HTTP REST `/api/v2/` device descriptor endpoint
 * - Self-signed TLS 1.2 `wss://` Tizen Remote WebSocket (`/api/v2/channels/samsung.remote.control`)
 * - Optional legacy plaintext `ws://` Tizen Remote WebSocket
 * - Records every incoming request URI, pairing token, remote key, Trackpad `ProcessMouseDevice`
 *   event, and `SendInputString` / `SendInputEnd` keyboard event.
 */
class DummySamsung7TvServer(
    val hostIp: String,
    private val tempDir: File,
    val modelName: String = "UE55TU7000WXXN",
    val tvName: String = "[TV] Samsung 7 Series (55)",
    val resolution: String = "3840x2160",
    val wifiMac: String = "AA:BB:CC:DD:EE:FF",
    val issuedToken: String = "dummy-tizen-token-7000",
    @Volatile var handshakeBehavior: HandshakeBehavior = HandshakeBehavior.APPROVE,
    restPortRequested: Int = 8001,
    secureWsPortRequested: Int = 0,
    enableSecureWs: Boolean = true,
    enableLegacyWs: Boolean = false
) : AutoCloseable {

    enum class HandshakeBehavior {
        APPROVE,
        DENY_UNAUTHORIZED,
        TIMEOUT
    }

    val receivedRequests = CopyOnWriteArrayList<String>()
    val receivedMessages = LinkedBlockingQueue<String>()
    val allReceivedMessages = CopyOnWriteArrayList<String>()
    val serverErrors = CopyOnWriteArrayList<String>()

    private val executor: ExecutorService = Executors.newCachedThreadPool()
    @Volatile private var running = true

    private var restServer: ServerSocket? = null
    private var secureWsServer: SSLServerSocket? = null
    private var legacyWsServer: ServerSocket? = null
    private val activeSockets = CopyOnWriteArrayList<Socket>()

    val restPort: Int
    val secureWsPort: Int
    val legacyWsPort: Int
    val serverCert: X509Certificate?

    init {
        val bindAddr = InetAddress.getByName(hostIp)

        // 1. HTTP REST /api/v2/ endpoint
        val httpSock = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(bindAddr, restPortRequested))
            }
        }.getOrElse {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(bindAddr, 0))
            }
        }
        restServer = httpSock
        restPort = httpSock.localPort
        executor.submit { acceptHttpLoop(httpSock) }

        // 2. Self-signed TLS 1.2 WebSocket endpoint (like Samsung Tizen port 8002)
        if (enableSecureWs) {
            val (ks, cert) = generateSelfSignedKeystore("dummy-tv-${System.nanoTime()}", "SmartViewSDK")
            serverCert = cert
            val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
                init(ks, "testpass".toCharArray())
            }
            val sslCtx = SSLContext.getInstance("TLSv1.2").apply {
                init(kmf.keyManagers, null, SecureRandom())
            }
            val sslSock = (sslCtx.serverSocketFactory.createServerSocket() as SSLServerSocket).apply {
                reuseAddress = true
                enabledProtocols = arrayOf("TLSv1.2")
                bind(InetSocketAddress(bindAddr, secureWsPortRequested))
            }
            secureWsServer = sslSock
            secureWsPort = sslSock.localPort
            executor.submit { acceptWebSocketLoop(sslSock) }
        } else {
            serverCert = null
            // Reserve a closed port so client immediately sees Connection Refused
            secureWsPort = ServerSocket(0, 50, bindAddr).use { it.localPort }
        }

        // 3. Optional legacy plaintext WebSocket endpoint (like 2016-2017 MU/KU port 8001)
        if (enableLegacyWs) {
            val wsSock = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(bindAddr, 0))
            }
            legacyWsServer = wsSock
            legacyWsPort = wsSock.localPort
            executor.submit { acceptWebSocketLoop(wsSock) }
        } else {
            legacyWsPort = ServerSocket(0, 50, bindAddr).use { it.localPort }
        }
    }

    fun awaitMessage(timeoutMs: Long = 4000L): String? {
        return receivedMessages.poll(timeoutMs, TimeUnit.MILLISECONDS)
    }

    private fun acceptHttpLoop(server: ServerSocket) {
        while (running && !server.isClosed) {
            val client = runCatching { server.accept() }.getOrNull() ?: break
            activeSockets.add(client)
            executor.submit { handleHttpClient(client) }
        }
    }

    private fun handleHttpClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 3000
            val input = BufferedInputStream(sock.getInputStream())
            val reqHeader = readHttpHeaders(input) ?: return
            val requestLine = reqHeader.lineSequence().firstOrNull().orEmpty()
            receivedRequests.add("HTTP: $requestLine")

            val body = """
                {
                  "device": {
                    "FrameTVSupport": "false",
                    "GamePadSupport": "true",
                    "ImeSyncedSupport": "true",
                    "OS": "Tizen",
                    "PowerState": "on",
                    "TokenAuthSupport": "true",
                    "id": "uuid:dummy-samsung-7-tv",
                    "ip": "$hostIp",
                    "modelName": "$modelName",
                    "name": "$tvName",
                    "resolution": "$resolution",
                    "type": "Samsung SmartTV",
                    "wifiMac": "$wifiMac"
                  },
                  "id": "uuid:dummy-samsung-7-tv",
                  "name": "$tvName",
                  "type": "Samsung SmartTV",
                  "uri": "http://$hostIp:$restPort/api/v2/"
                }
            """.trimIndent().toByteArray(Charsets.UTF_8)

            val response = (
                "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: application/json; charset=utf-8\r\n" +
                    "Content-Length: ${body.size}\r\n" +
                    "Connection: close\r\n\r\n"
                ).toByteArray(Charsets.US_ASCII)
            val out = sock.getOutputStream()
            out.write(response)
            out.write(body)
            out.flush()
        }
    }

    private fun acceptWebSocketLoop(server: ServerSocket) {
        while (running && !server.isClosed) {
            val client = runCatching { server.accept() }.getOrNull() ?: break
            activeSockets.add(client)
            executor.submit { handleWebSocketClient(client) }
        }
    }

    private fun handleWebSocketClient(socket: Socket) {
        runCatching {
            socket.use { sock ->
                sock.soTimeout = 10_000
                val input = DataInputStream(BufferedInputStream(sock.getInputStream()))
                val out = sock.getOutputStream()

                val rawHeaders = readHttpHeaders(input) ?: return
                val lines = rawHeaders.split("\r\n")
                val requestLine = lines.firstOrNull().orEmpty()
                receivedRequests.add("WS: $requestLine")

                val wsKey = lines.firstOrNull { it.startsWith("Sec-WebSocket-Key:", ignoreCase = true) }
                    ?.substringAfter(":")
                    ?.trim()
                    ?: return

                val accept = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1")
                        .digest((wsKey + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.US_ASCII))
                )
                val upgradeResp = (
                    "HTTP/1.1 101 Switching Protocols\r\n" +
                        "Upgrade: websocket\r\n" +
                        "Connection: Upgrade\r\n" +
                        "Sec-WebSocket-Accept: $accept\r\n\r\n"
                    ).toByteArray(Charsets.US_ASCII)
                out.write(upgradeResp)
                out.flush()

                // Send Tizen channel handshake event immediately after WebSocket open
                val handshakeJson = when (handshakeBehavior) {
                    HandshakeBehavior.APPROVE ->
                        """{"event":"ms.channel.connect","data":{"clients":[{"id":"dummy-1"}],"id":"dummy-1","token":"$issuedToken"}}"""
                    HandshakeBehavior.DENY_UNAUTHORIZED ->
                        """{"event":"ms.channel.unauthorized"}"""
                    HandshakeBehavior.TIMEOUT ->
                        """{"event":"ms.channel.timeOut"}"""
                }
                sendWsTextFrame(out, handshakeJson)

                // Read client frames until disconnect
                while (running && !sock.isClosed) {
                    val b0 = input.read()
                    if (b0 == -1) break
                    val b1 = input.read()
                    if (b1 == -1) break

                    val opcode = b0 and 0x0F
                    val masked = (b1 and 0x80) != 0
                    var payloadLen = (b1 and 0x7F).toLong()
                    if (payloadLen == 126L) {
                        payloadLen = input.readUnsignedShort().toLong()
                    } else if (payloadLen == 127L) {
                        payloadLen = input.readLong()
                    }

                    val maskKey = if (masked) ByteArray(4).also { input.readFully(it) } else null
                    val payload = ByteArray(payloadLen.toInt())
                    input.readFully(payload)
                    if (maskKey != null) {
                        for (i in payload.indices) {
                            payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                        }
                    }

                    when (opcode) {
                        0x1 -> { // Text frame
                            val text = String(payload, Charsets.UTF_8)
                            allReceivedMessages.add(text)
                            receivedMessages.offer(text)
                        }
                        0x8 -> { // Close frame
                            sendWsControlFrame(out, 0x8, ByteArray(0))
                            break
                        }
                        0x9 -> { // Ping -> Pong
                            sendWsControlFrame(out, 0xA, payload)
                        }
                    }
                }
            }
        }.onFailure { err ->
            if (running) {
                serverErrors.add("${err.javaClass.simpleName}: ${err.message}")
            }
        }
    }

    private fun readHttpHeaders(input: java.io.InputStream): String? {
        val baos = ByteArrayOutputStream()
        var matched = 0
        while (baos.size() < 16_384) {
            val b = input.read()
            if (b == -1) return null
            baos.write(b)
            matched = when {
                matched == 0 && b == '\r'.code -> 1
                matched == 1 && b == '\n'.code -> 2
                matched == 2 && b == '\r'.code -> 3
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) {
                return baos.toString(Charsets.US_ASCII.name())
            }
        }
        return null
    }

    private fun sendWsTextFrame(out: OutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        synchronized(out) {
            out.write(0x81) // FIN + text opcode
            when {
                bytes.size <= 125 -> out.write(bytes.size)
                bytes.size <= 65535 -> {
                    out.write(126)
                    out.write((bytes.size ushr 8) and 0xFF)
                    out.write(bytes.size and 0xFF)
                }
                else -> throw IllegalArgumentException("Frame too large")
            }
            out.write(bytes)
            out.flush()
        }
    }

    private fun sendWsControlFrame(out: OutputStream, opcode: Int, payload: ByteArray) {
        synchronized(out) {
            out.write(0x80 or (opcode and 0x0F))
            out.write(payload.size and 0x7F)
            out.write(payload)
            out.flush()
        }
    }

    private fun generateSelfSignedKeystore(alias: String, cn: String): Pair<KeyStore, X509Certificate> {
        val ksFile = File(tempDir, "$alias.p12")
        val cmd = listOf(
            "keytool", "-genkeypair",
            "-alias", alias,
            "-keyalg", "RSA",
            "-keysize", "2048",
            "-storetype", "PKCS12",
            "-keystore", ksFile.absolutePath,
            "-storepass", "testpass",
            "-keypass", "testpass",
            "-dname", "CN=$cn, OU=DummyTV, O=Samsung7Test, C=US",
            "-validity", "30"
        )
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val output = proc.inputStream.bufferedReader().readText()
        check(proc.waitFor() == 0) { "keytool failed: $output" }

        val ks = KeyStore.getInstance("PKCS12")
        FileInputStream(ksFile).use { ks.load(it, "testpass".toCharArray()) }
        val cert = ks.getCertificate(alias) as X509Certificate
        return ks to cert
    }

    override fun close() {
        running = false
        runCatching { restServer?.close() }
        runCatching { secureWsServer?.close() }
        runCatching { legacyWsServer?.close() }
        activeSockets.forEach { runCatching { it.close() } }
        executor.shutdownNow()
    }

    companion object {
        /**
         * Finds an active RFC 1918 private LAN IPv4 address on this host (e.g. `192.168.0.2`),
         * allowing tests to exercise the exact production LAN TOFU TLS pinning code path!
         */
        fun findLocalRfc1918Ip(): String {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses.toList()) {
                    if (addr is Inet4Address && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress
                        if (!ip.isNullOrBlank()) return ip
                    }
                }
            }
            return "127.0.0.1"
        }
    }
}
