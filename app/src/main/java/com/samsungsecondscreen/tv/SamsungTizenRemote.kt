package com.samsungsecondscreen.tv

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.cert.CertificateException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException

/**
 * Controls a Samsung 7 Series (Tizen OS) Smart TV over local Wi-Fi using the Tizen Remote API:
 * - Secure WebSocket remote control on port 8002 (with RFC 1918 TOFU TLS cert pinning & pairing token)
 * - Bounded legacy WebSocket fallback on port 8001 (at most once for 2016–2017 MU/KU models)
 * - Sends Wake-on-LAN magic packets to wake the TV from standby
 */
class SamsungTizenRemote(
    private val context: Context? = null,
    private val appName: String = "Tv secondscreen",
    private val securePort: Int = DEFAULT_SECURE_PORT,
    private val legacyPort: Int = DEFAULT_LEGACY_PORT
) {
    private val prefs by lazy {
        context?.getSharedPreferences("samsung_tv_tokens", Context.MODE_PRIVATE)
    }

    private val pinStore: CertificatePinStore by lazy {
        val sharedPrefs = prefs
        if (sharedPrefs != null) {
            SharedPreferencesPinStore(sharedPrefs)
        } else {
            InMemoryCertificatePinStore()
        }
    }

    private val certificatePinner: LanTofuCertificatePinner by lazy {
        LanTofuCertificatePinner(pinStore)
    }

    private val remoteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionAttemptCounter = AtomicLong(0L)
    private val wsLock = Any()

    private val _connectionState = MutableStateFlow(TvConnectionState.DISCONNECTED)
    val connectionState: StateFlow<TvConnectionState> = _connectionState.asStateFlow()

    private val _statusMessage = MutableStateFlow("Not paired with a TV")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    @Volatile
    private var activeTv: SamsungTvDevice? = null

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var connectJob: Job? = null

    private val inMemoryTokens = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val defaultHttpClient: OkHttpClient by lazy { baseClientBuilder().build() }

    companion object {
        const val DEFAULT_SECURE_PORT = 8002
        const val DEFAULT_LEGACY_PORT = 8001

        fun isPrivateLanHost(host: String): Boolean =
            LanTofuCertificatePinner.isPrivateLanHost(host)

        fun encodeAppName(name: String): String {
            return java.util.Base64.getEncoder().encodeToString(name.toByteArray(Charsets.UTF_8))
        }

        fun buildWebSocketUrl(
            ipAddress: String,
            appName: String,
            useSecurePort: Boolean,
            token: String?,
            securePort: Int = DEFAULT_SECURE_PORT,
            legacyPort: Int = DEFAULT_LEGACY_PORT
        ): String {
            val encodedName = encodeAppName(appName)
            val scheme = if (useSecurePort) "wss" else "ws"
            val port = if (useSecurePort) securePort else legacyPort
            val tokenSuffix = if (!token.isNullOrBlank()) "&token=$token" else ""
            return "$scheme://$ipAddress:$port/api/v2/channels/samsung.remote.control?name=$encodedName$tokenSuffix"
        }

        fun buildRemoteKeyPayload(key: SamsungRemoteKey): String {
            return JSONObject().apply {
                put("method", "ms.remote.control")
                put("params", JSONObject().apply {
                    put("Cmd", "Click")
                    put("DataOfCmd", key.code)
                    put("Option", "false")
                    put("TypeOfRemote", "SendRemoteKey")
                })
            }.toString()
        }

        fun buildMouseMovePayload(x: Int, y: Int, timestampMs: Long = System.currentTimeMillis()): String {
            return JSONObject().apply {
                put("method", "ms.remote.control")
                put("params", JSONObject().apply {
                    put("Cmd", "Move")
                    put("Position", JSONObject().apply {
                        put("x", x)
                        put("y", y)
                        put("Time", timestampMs.toString())
                    })
                    put("TypeOfRemote", "ProcessMouseDevice")
                })
            }.toString()
        }

        fun buildMouseClickPayload(rightClick: Boolean = false): String {
            return JSONObject().apply {
                put("method", "ms.remote.control")
                put("params", JSONObject().apply {
                    put("Cmd", if (rightClick) "RightClick" else "LeftClick")
                    put("TypeOfRemote", "ProcessMouseDevice")
                })
            }.toString()
        }

        fun buildInputStringPayload(text: String): String {
            val encoded = encodeAppName(text)
            return JSONObject().apply {
                put("method", "ms.remote.control")
                put("params", JSONObject().apply {
                    put("Cmd", encoded)
                    put("DataOfCmd", "base64")
                    put("TypeOfRemote", "SendInputString")
                })
            }.toString()
        }

        fun buildInputEndPayload(): String {
            return JSONObject().apply {
                put("method", "ms.remote.control")
                put("params", JSONObject().apply {
                    put("TypeOfRemote", "SendInputEnd")
                })
            }.toString()
        }

        fun buildWakeOnLanPacket(macAddress: String): ByteArray {
            val hexBytes = macAddress
                .trim()
                .split(":", "-")
                .filter { it.isNotBlank() }
            require(hexBytes.size == 6) { "Invalid MAC address: $macAddress" }

            val macBytes = ByteArray(6) { idx -> hexBytes[idx].toInt(16).toByte() }
            val packet = ByteArray(6 + 16 * 6)
            for (i in 0 until 6) {
                packet[i] = 0xFF.toByte()
            }
            for (repeat in 0 until 16) {
                System.arraycopy(macBytes, 0, packet, 6 + repeat * 6, 6)
            }
            return packet
        }
    }

    fun getSavedToken(tvIp: String): String? =
        prefs?.getString("token_$tvIp", null) ?: inMemoryTokens[tvIp]

    fun clearPinnedCertificate(tvIp: String) {
        certificatePinner.clearPin(tvIp)
    }

    internal fun saveToken(tvIp: String, token: String) {
        inMemoryTokens[tvIp] = token
        prefs?.edit()?.putString("token_$tvIp", token)?.apply()
    }

    internal fun clearToken(tvIp: String) {
        inMemoryTokens.remove(tvIp)
        prefs?.edit()?.remove("token_$tvIp")?.apply()
    }

    fun connect(tv: SamsungTvDevice) {
        disconnect()
        val attemptId = connectionAttemptCounter.incrementAndGet()
        activeTv = tv
        _connectionState.value = TvConnectionState.CONNECTING
        _statusMessage.value = "Connecting Tizen Remote to ${tv.displayTitle}..."

        connectJob = remoteScope.launch {
            if (attemptId != connectionAttemptCounter.get()) return@launch

            val savedToken = getSavedToken(tv.ipAddress)
            var useSecure = tv.tokenAuthSupport
            var initialFallbackAlreadyUsed = false

            val client: OkHttpClient = if (useSecure && isPrivateLanHost(tv.ipAddress)) {
                try {
                    certificatePinner.createOkHttpClientForHost(
                        host = tv.ipAddress,
                        port = securePort,
                        baseBuilder = defaultHttpClient::newBuilder
                    )
                } catch (certErr: CertificateException) {
                    if (attemptId == connectionAttemptCounter.get()) {
                        _connectionState.value = TvConnectionState.ERROR
                        _statusMessage.value =
                            "TV certificate verification failed: ${certErr.message ?: "Untrusted certificate"}"
                    }
                    return@launch
                } catch (_: IOException) {
                    useSecure = false
                    initialFallbackAlreadyUsed = true
                    activeTv = tv.copy(tokenAuthSupport = false)
                    defaultHttpClient
                }
            } else {
                defaultHttpClient
            }

            if (attemptId != connectionAttemptCounter.get()) return@launch

            val initialUrl = buildWebSocketUrl(
                ipAddress = tv.ipAddress,
                appName = appName,
                useSecurePort = useSecure,
                token = if (useSecure) savedToken else null,
                securePort = securePort,
                legacyPort = legacyPort
            )

            val listener = object : WebSocketListener() {
                private var triedLegacyFallback = initialFallbackAlreadyUsed

                private fun isCurrentSocket(socket: WebSocket): Boolean {
                    return attemptId == connectionAttemptCounter.get() &&
                        socket === this@SamsungTizenRemote.webSocket
                }

                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (!isCurrentSocket(webSocket)) return
                    _connectionState.value = TvConnectionState.AWAITING_TV_APPROVAL
                    _statusMessage.value = "Check your Samsung TV and tap Allow if prompted"
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (!isCurrentSocket(webSocket)) return
                    handleTvEvent(tv, text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (!isCurrentSocket(webSocket)) return

                    if (t is SSLException || t.cause is CertificateException) {
                        _connectionState.value = TvConnectionState.ERROR
                        _statusMessage.value =
                            "TV TLS verification failed: ${t.message ?: "Certificate rejected"}"
                        return
                    }

                    if (activeTv?.tokenAuthSupport == true &&
                        !triedLegacyFallback &&
                        _connectionState.value == TvConnectionState.CONNECTING
                    ) {
                        triedLegacyFallback = true
                        val fallbackTv = tv.copy(tokenAuthSupport = false)
                        activeTv = fallbackTv
                        val legacyUrl = buildWebSocketUrl(
                            ipAddress = tv.ipAddress,
                            appName = appName,
                            useSecurePort = false,
                            token = null,
                            securePort = securePort,
                            legacyPort = legacyPort
                        )
                        synchronized(wsLock) {
                            if (attemptId != connectionAttemptCounter.get()) return
                            val fallbackWs = defaultHttpClient.newWebSocket(
                                Request.Builder().url(legacyUrl).build(),
                                this
                            )
                            this@SamsungTizenRemote.webSocket = fallbackWs
                        }
                        return
                    }

                    _connectionState.value = TvConnectionState.ERROR
                    _statusMessage.value = "TV remote failed: ${t.message ?: "Unreachable"}"
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (!isCurrentSocket(webSocket)) return
                    if (_connectionState.value != TvConnectionState.ERROR) {
                        _connectionState.value = TvConnectionState.DISCONNECTED
                        _statusMessage.value = "Disconnected from ${tv.displayTitle}"
                    }
                }
            }

            synchronized(wsLock) {
                if (attemptId != connectionAttemptCounter.get()) return@launch
                val newWs = client.newWebSocket(Request.Builder().url(initialUrl).build(), listener)
                if (attemptId != connectionAttemptCounter.get()) {
                    newWs.cancel()
                } else {
                    webSocket = newWs
                }
            }
        }
    }

    internal fun handleTvEvent(tv: SamsungTvDevice, rawJson: String) {
        val json = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val event = json.optString("event")
        when (event) {
            "ms.channel.connect" -> {
                val data = json.optJSONObject("data")
                val token = data?.optString("token").orEmpty()
                if (token.isNotBlank()) {
                    saveToken(tv.ipAddress, token)
                }
                _connectionState.value = TvConnectionState.CONNECTED
                _statusMessage.value = "Tizen Remote linked to ${tv.displayTitle}"
            }

            "ms.channel.unauthorized" -> {
                clearToken(tv.ipAddress)
                _connectionState.value = TvConnectionState.ERROR
                _statusMessage.value = "Connection denied on TV. Saved token cleared — retry and tap Allow on TV."
            }

            "ms.channel.timeOut" -> {
                _connectionState.value = TvConnectionState.ERROR
                _statusMessage.value = "Pairing timed out on TV. Please retry and select Allow."
            }
        }
    }

    fun sendKey(key: SamsungRemoteKey): Boolean {
        val ws = webSocket ?: return false
        return ws.send(buildRemoteKeyPayload(key))
    }

    fun sendMouseMove(x: Int, y: Int): Boolean {
        val ws = webSocket ?: return false
        return ws.send(buildMouseMovePayload(x, y))
    }

    fun sendMouseClick(rightClick: Boolean = false): Boolean {
        val ws = webSocket ?: return false
        return ws.send(buildMouseClickPayload(rightClick))
    }

    fun sendInputText(text: String): Boolean {
        val ws = webSocket ?: return false
        val sent = ws.send(buildInputStringPayload(text))
        if (sent) {
            ws.send(buildInputEndPayload())
        }
        return sent
    }

    suspend fun wakeTv(macAddress: String, tvIpAddress: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val magicPacket = buildWakeOnLanPacket(macAddress)
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    val broadcastAddress = InetAddress.getByName("255.255.255.255")
                    socket.send(DatagramPacket(magicPacket, magicPacket.size, broadcastAddress, 9))
                    if (!tvIpAddress.isNullOrBlank()) {
                        val parts = tvIpAddress.split(".")
                        if (parts.size == 4) {
                            val subnetBroadcast = InetAddress.getByName("${parts[0]}.${parts[1]}.${parts[2]}.255")
                            socket.send(DatagramPacket(magicPacket, magicPacket.size, subnetBroadcast, 9))
                        }
                    }
                }
                true
            }.getOrDefault(false)
        }

    fun disconnect() {
        connectionAttemptCounter.incrementAndGet()
        connectJob?.cancel()
        connectJob = null
        val oldWs = synchronized(wsLock) {
            val current = webSocket
            webSocket = null
            current
        }
        oldWs?.close(1000, "User disconnected")
        activeTv = null
        _connectionState.value = TvConnectionState.DISCONNECTED
    }

    fun close() {
        disconnect()
        remoteScope.coroutineContext[Job]?.cancel()
    }

    private fun baseClientBuilder(): OkHttpClient.Builder {
        return OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
    }
}
