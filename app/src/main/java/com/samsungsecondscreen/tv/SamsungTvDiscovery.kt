package com.samsungsecondscreen.tv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Discovers Samsung Smart TVs (including Series 7 Tizen models) over Wi-Fi via:
 * 1. SSDP / UPnP M-SEARCH multicast probes (concurrent non-blocking probing)
 * 2. Samsung REST info endpoint (http://<ip>:8001/api/v2/)
 * 3. Optional local /24 subnet sweep when routers block multicast SSDP
 */
class SamsungTvDiscovery(
    private val context: Context? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(1200, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .build()
) {
    companion object {
        private const val SSDP_ADDRESS = "239.255.255.250"
        private const val SSDP_PORT = 1900

        private val SEARCH_TARGETS = listOf(
            "urn:samsung.com:device:RemoteControlReceiver:1",
            "urn:dial-multiscreen-org:service:dial:1",
            "urn:schemas-upnp-org:device:MediaRenderer:1"
        )

        fun buildMSearchPayload(searchTarget: String): String =
            "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 2\r\n" +
                "ST: $searchTarget\r\n\r\n"

        /**
         * Parses a Samsung TV REST `/api/v2/` JSON payload into a [SamsungTvDevice].
         * Rejects empty `{}` or unrelated non-Samsung JSON payloads with `null`.
         */
        fun parseSamsungInfoJson(ipAddress: String, jsonBody: String): SamsungTvDevice? {
            return runCatching {
                val root = JSONObject(jsonBody)
                val deviceObj = root.optJSONObject("device")
                val device = deviceObj ?: root
                val rawType = root.optString("type", device.optString("type", ""))
                val rawOs = device.optString("OS", "")
                val modelName = device.optString("modelName", "")
                val rawName = device.optString("name", root.optString("name", ""))

                val looksLikeSamsung = deviceObj != null ||
                    rawType.contains("samsung", ignoreCase = true) ||
                    rawOs.equals("Tizen", ignoreCase = true) ||
                    rawName.contains("samsung", ignoreCase = true) ||
                    modelName.isNotBlank()

                if (!looksLikeSamsung) return@runCatching null

                val name = rawName.ifBlank { "Samsung Smart TV" }
                val id = root.optString("id", device.optString("id", "samsung-$ipAddress"))
                    .ifBlank { "samsung-$ipAddress" }
                val os = rawOs.ifBlank { "Tizen" }
                val wifiMac = device.optString("wifiMac", "").ifBlank { null }
                val resolution = device.optString("resolution", "1920x1080").ifBlank { "1920x1080" }
                val tokenAuth = device.optString("TokenAuthSupport", "true").equals("true", ignoreCase = true)
                val powerState = device.optString("PowerState", "on").ifBlank { "on" }

                SamsungTvDevice(
                    id = id,
                    name = name,
                    ipAddress = ipAddress,
                    modelName = modelName,
                    os = os,
                    wifiMac = wifiMac,
                    resolution = resolution,
                    tokenAuthSupport = tokenAuth,
                    isSeries7 = SamsungTvDevice.detectSeries7(name, modelName),
                    powerState = powerState
                )
            }.getOrNull()
        }

        fun extractHostFromSsdpResponse(response: String): String? {
            val locationLine = response.lineSequence()
                .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                ?: return null
            val url = locationLine.substringAfter(":").trim()
            return runCatching { URI(url).host }.getOrNull()
        }
    }

    /**
     * Runs SSDP discovery on the local Wi-Fi network, probing candidate IPs concurrently so
     * non-Samsung UPnP devices never starve out the discovery window, while respecting cancellation.
     */
    fun discoverSsdp(timeoutMs: Int = 3000): Flow<List<SamsungTvDevice>> = channelFlow {
        val foundByIp = ConcurrentHashMap<String, SamsungTvDevice>()
        val candidateIps = ConcurrentHashMap.newKeySet<String>()
        val probeJobs = mutableListOf<kotlinx.coroutines.Job>()

        val wifiManager = context?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("SamsungTvDiscoveryLock")?.apply {
            setReferenceCounted(true)
            runCatching { acquire() }
        }

        try {
            val socket = DatagramSocket().apply {
                soTimeout = 300
                broadcast = true
            }
            socket.use { sock ->
                val group = InetAddress.getByName(SSDP_ADDRESS)
                for (st in SEARCH_TARGETS) {
                    if (!isActive) break
                    val data = buildMSearchPayload(st).toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(data, data.size, group, SSDP_PORT)
                    runCatching { sock.send(packet) }
                }

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(4096)
                while (isActive && System.currentTimeMillis() < deadline) {
                    val responsePacket = DatagramPacket(buf, buf.size)
                    try {
                        sock.receive(responsePacket)
                        val responseStr = String(responsePacket.data, 0, responsePacket.length, Charsets.UTF_8)
                        val senderIp = responsePacket.address?.hostAddress
                        val locationIp = extractHostFromSsdpResponse(responseStr)
                        val ip = locationIp ?: senderIp
                        if (!ip.isNullOrBlank() && candidateIps.add(ip)) {
                            val job = launch(Dispatchers.IO) {
                                val probed = probeSamsungTv(ip)
                                if (probed != null) {
                                    foundByIp[ip] = probed
                                    send(foundByIp.values.sortedByDescending { it.isSeries7 })
                                }
                            }
                            probeJobs.add(job)
                        }
                    } catch (_: SocketTimeoutException) {
                        // continue until deadline or cancellation
                    }
                }
            }
            probeJobs.joinAll()
        } finally {
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            }
        }

        send(foundByIp.values.sortedByDescending { it.isSeries7 })
    }.flowOn(Dispatchers.IO)

    /**
     * Probes a single IP address for a Samsung Smart TV REST API (`:8001/api/v2/`).
     * Immediately cancels the underlying OkHttp socket if the calling coroutine is cancelled.
     */
    suspend fun probeSamsungTv(ipAddress: String): SamsungTvDevice? = withContext(Dispatchers.IO) {
        val cleanIp = ipAddress.trim()
        if (cleanIp.isBlank()) return@withContext null
        if (!LanTofuCertificatePinner.isPrivateLanHost(cleanIp) && cleanIp != "127.0.0.1") {
            return@withContext null
        }

        val request = Request.Builder()
            .url("http://$cleanIp:8001/api/v2/")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).awaitResponse().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string().orEmpty()
                parseSamsungInfoJson(cleanIp, body)
            }
        }.getOrNull()
    }

    /**
     * Parallel /24 subnet sweep targeting port 8001 when multicast SSDP is filtered by router AP isolation.
     */
    suspend fun scanSubnetForSamsungTvs(localIpAddress: String): List<SamsungTvDevice> =
        withContext(Dispatchers.IO) {
            val parts = localIpAddress.split(".")
            if (parts.size != 4) return@withContext emptyList()
            val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
            val semaphore = Semaphore(24)

            val fastClient = httpClient.newBuilder()
                .connectTimeout(450, TimeUnit.MILLISECONDS)
                .readTimeout(600, TimeUnit.MILLISECONDS)
                .build()

            coroutineScope {
                (1..254).map { host ->
                    val candidate = "$prefix.$host"
                    async {
                        if (candidate == localIpAddress) return@async null
                        semaphore.withPermit {
                            val req = Request.Builder()
                                .url("http://$candidate:8001/api/v2/")
                                .get()
                                .build()
                            runCatching {
                                fastClient.newCall(req).awaitResponse().use { resp ->
                                    if (!resp.isSuccessful) return@use null
                                    val body = resp.body?.string().orEmpty()
                                    parseSamsungInfoJson(candidate, body)
                                }
                            }.getOrNull()
                        }
                    }
                }.awaitAll().filterNotNull().sortedByDescending { it.isSeries7 }
            }
        }

    private suspend fun okhttp3.Call.awaitResponse(): okhttp3.Response =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { runCatching { cancel() } }
            enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                    if (cont.isActive) {
                        cont.resumeWith(Result.failure(e))
                    }
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    if (cont.isActive) {
                        cont.resumeWith(Result.success(response))
                    } else {
                        response.close()
                    }
                }
            })
        }
}
