package com.samsungsecondscreen.ui

import android.app.Application
import android.os.SystemClock
import androidx.compose.ui.util.packInts
import androidx.compose.ui.util.unpackInt1
import androidx.compose.ui.util.unpackInt2
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.apps.OpenAppPicker
import com.samsungsecondscreen.display.CursorState
import com.samsungsecondscreen.display.SecondScreenState
import com.samsungsecondscreen.display.TrackpadMode
import com.samsungsecondscreen.net.NetworkUtils
import com.samsungsecondscreen.service.SecondScreenService
import com.samsungsecondscreen.service.SecondScreenSession
import com.samsungsecondscreen.tv.SamsungRemoteKey
import com.samsungsecondscreen.tv.SamsungTizenRemote
import com.samsungsecondscreen.tv.SamsungTvDevice
import com.samsungsecondscreen.tv.SamsungTvDiscovery
import com.samsungsecondscreen.tv.TvConnectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot

data class MainUiState(
    val displayState: SecondScreenState = SecondScreenState(),
    val discoveredTvs: List<SamsungTvDevice> = emptyList(),
    val selectedTv: SamsungTvDevice? = null,
    val tvConnectionState: TvConnectionState = TvConnectionState.DISCONNECTED,
    val tvStatusMessage: String = "Tap Scan Wi-Fi to pair your Samsung 7 Tizen Remote",
    val isScanning: Boolean = false,
    val isSubnetScanning: Boolean = false,
    val localIp: String? = null,
    val installedApps: List<LaunchableApp> = emptyList(),
    val recentApps: List<LaunchableApp> = emptyList(),
    val isLoadingApps: Boolean = false,
    val isFreeformFlagEnabled: Boolean = false,
    val launchFeedback: String? = null,
    val trackpadMode: TrackpadMode = TrackpadMode.TV_POINTER,
    val trackpadSensitivity: Float = 1.35f
)

class SecondScreenViewModel(application: Application) : AndroidViewModel(application) {

    private val discovery = SamsungTvDiscovery(application.applicationContext)
    private val remote = SamsungTizenRemote(application.applicationContext)

    private val _discoveredTvs = MutableStateFlow<List<SamsungTvDevice>>(emptyList())
    private val _selectedTv = MutableStateFlow<SamsungTvDevice?>(null)
    private val _isScanning = MutableStateFlow(false)
    private val _isSubnetScanning = MutableStateFlow(false)
    private val _localIp = MutableStateFlow<String?>(null)
    private val _installedApps = MutableStateFlow<List<LaunchableApp>>(emptyList())
    private val _recentApps = MutableStateFlow<List<LaunchableApp>>(emptyList())
    private val _isLoadingApps = MutableStateFlow(false)
    private val _isFreeformFlagEnabled = MutableStateFlow(false)
    private val _launchFeedback = MutableStateFlow<String?>(null)
    private val _trackpadMode = MutableStateFlow(TrackpadMode.TV_POINTER)
    private val _trackpadSensitivity = MutableStateFlow(1.35f)

    // High-frequency pointer state kept strictly separate from MainUiState for 0Hz full-screen recomposition!
    private val _cursorState = MutableStateFlow(CursorState())
    val cursorState: StateFlow<CursorState> = _cursorState.asStateFlow()

    // Single conflated primitive channel: 0 per-frame coroutine allocations, strictly in-order, never drops final coordinate
    private val pointerChannel = Channel<Long>(Channel.CONFLATED)

    private var scanJob: Job? = null
    private var subnetScanJob: Job? = null
    private var launchJob: Job? = null
    private var lastAutoStartMs: Long = 0L
    private var lastScrollKeyMs: Long = 0L

    val uiState: StateFlow<MainUiState> = combine(
        SecondScreenSession.state,
        _discoveredTvs,
        _selectedTv,
        remote.connectionState,
        remote.statusMessage,
        _isScanning,
        _isSubnetScanning,
        _localIp,
        _installedApps,
        _recentApps,
        _isLoadingApps,
        _isFreeformFlagEnabled,
        _launchFeedback,
        _trackpadMode,
        _trackpadSensitivity
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MainUiState(
            displayState = values[0] as SecondScreenState,
            discoveredTvs = values[1] as List<SamsungTvDevice>,
            selectedTv = values[2] as SamsungTvDevice?,
            tvConnectionState = values[3] as TvConnectionState,
            tvStatusMessage = values[4] as String,
            isScanning = values[5] as Boolean,
            isSubnetScanning = values[6] as Boolean,
            localIp = values[7] as String?,
            installedApps = values[8] as List<LaunchableApp>,
            recentApps = values[9] as List<LaunchableApp>,
            isLoadingApps = values[10] as Boolean,
            isFreeformFlagEnabled = values[11] as Boolean,
            launchFeedback = values[12] as String?,
            trackpadMode = values[13] as TrackpadMode,
            trackpadSensitivity = values[14] as Float
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        startPointerPump()
        refreshEnvironmentState()
        refreshConnectedDisplaySnapshot()
        loadLaunchableApps()
        scanForSamsungTvs()
    }

    private fun startPointerPump() {
        viewModelScope.launch(Dispatchers.IO) {
            for (packed in pointerChannel) {
                val px = unpackInt1(packed)
                val py = unpackInt2(packed)
                remote.sendMouseMove(px, py)
                delay(16L) // ~60Hz pacing without ever dropping the final resting coordinate
            }
        }
    }

    fun refreshEnvironmentState() {
        viewModelScope.launch(Dispatchers.IO) {
            _localIp.value = NetworkUtils.getLocalWifiIpAddress()
            _isFreeformFlagEnabled.value = OpenAppPicker.isExternalMultiWindowFlagEnabled(getApplication())
        }
    }

    /**
     * Passively checks for an active wireless/external TV display without launching a foreground
     * service when idle (Play Console Foreground Services Policy compliance). Only promotes
     * [SecondScreenService] once an actual external display is connected.
     */
    fun refreshConnectedDisplaySnapshot() {
        val dm = getApplication<Application>().getSystemService(android.content.Context.DISPLAY_SERVICE)
            as? android.hardware.display.DisplayManager ?: return
        val external = dm.getDisplays(android.hardware.display.DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId != android.view.Display.DEFAULT_DISPLAY }
        if (external != null) {
            val mode = external.mode
            SecondScreenSession.updateState {
                it.copy(
                    connectedDisplayId = external.displayId,
                    connectedDisplayName = external.name ?: "Samsung Wireless Display",
                    connectedDisplayWidth = mode.physicalWidth.coerceAtLeast(640),
                    connectedDisplayHeight = mode.physicalHeight.coerceAtLeast(480),
                    connectedDisplayRefreshHz = mode.refreshRate.toInt().coerceAtLeast(30)
                )
            }
            startScreencastService()
        } else if (SecondScreenSession.activeService == null) {
            SecondScreenSession.updateState {
                it.copy(connectedDisplayId = null, connectedDisplayName = null)
            }
        }
    }

    fun loadLaunchableApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            try {
                val apps = withContext(Dispatchers.IO) {
                    OpenAppPicker.loadLaunchableApps(getApplication())
                }
                _installedApps.value = apps
            } finally {
                _isLoadingApps.value = false
            }
        }
    }

    fun dismissBanner() {
        SecondScreenSession.clearLastError()
        _launchFeedback.value = null
    }

    fun startScreencastService() {
        val now = SystemClock.elapsedRealtime()
        if (SecondScreenSession.activeService != null || now - lastAutoStartMs < 1200L) return
        lastAutoStartMs = now
        SecondScreenService.start(getApplication())
    }

    fun stopScreencastService() {
        SecondScreenService.stop(getApplication())
    }

    // --- Real Multi-App Split-Screen Controls ---

    fun setSplitCount(count: Int) {
        SecondScreenSession.setSplitCount(count)
    }

    fun assignSlotApp(slotIndex: Int, app: LaunchableApp?) {
        SecondScreenSession.assignSlotApp(slotIndex, app)
        if (app != null) {
            recordRecentApp(app)
        }
    }

    fun swapSlots(firstIndex: Int, secondIndex: Int) {
        SecondScreenSession.swapSlots(firstIndex, secondIndex)
    }

    fun setStandbyDockEnabled(enabled: Boolean) {
        if (enabled && SecondScreenSession.state.value.isWirelessDisplayConnected) {
            startScreencastService()
        }
        SecondScreenSession.setStandbyDockEnabled(enabled)
    }

    private fun recordRecentApp(app: LaunchableApp) {
        _recentApps.update { current ->
            listOf(app) + current.filterNot { it.packageName == app.packageName }.take(9)
        }
    }

    fun launchAllSplitAppsOnTv() {
        val ds = SecondScreenSession.state.value
        val activeSlots = ds.slotApps.take(ds.splitCount.coerceIn(1, 3))
        val nonNullSlots = activeSlots.mapIndexedNotNull { idx, app ->
            if (app != null) idx to app else null
        }
        if (nonNullSlots.isEmpty()) {
            _launchFeedback.value = "Pick at least one app for your split screen slots first."
            return
        }

        SecondScreenSession.setStandbyDockEnabled(false)

        val tvDisplayId = ds.connectedDisplayId
        val boundsList = OpenAppPicker.computeSideBySideBounds(
            displayWidth = ds.connectedDisplayWidth,
            displayHeight = ds.connectedDisplayHeight,
            splitCount = ds.splitCount
        )

        launchJob?.cancel()
        launchJob = viewModelScope.launch {
            if (tvDisplayId == null) {
                var launched = 0
                nonNullSlots.forEachIndexed { order, (_, app) ->
                    if (order > 0) delay(320L)
                    if (OpenAppPicker.launchAppOnPhone(getApplication(), app.packageName, adjacent = order > 0)) {
                        launched++
                    }
                }
                _launchFeedback.value = if (launched > 0) {
                    "Opened $launched app(s) on phone (connect Smart View / DeX to launch directly onto TV display)."
                } else {
                    "Could not launch selected apps."
                }
                return@launch
            }

            var launchedOnTv = 0
            nonNullSlots.forEachIndexed { order, (slotIdx, app) ->
                if (order > 0) delay(360L)
                val currentDisplayId = SecondScreenSession.state.value.connectedDisplayId ?: return@forEachIndexed
                val slotBounds = boundsList[slotIdx]
                val ok = OpenAppPicker.launchAppInTvSlot(
                    context = getApplication(),
                    packageName = app.packageName,
                    tvDisplayId = currentDisplayId,
                    bounds = slotBounds,
                    adjacent = order > 0
                )
                if (ok) launchedOnTv++
            }

            _launchFeedback.value = if (launchedOnTv > 0) {
                "Launched $launchedOnTv app(s) side-by-side on ${ds.connectedDisplayName ?: "Samsung TV"}!"
            } else {
                "Your device restricted launching onto external display — enable Freeform/Desktop mode or Wireless DeX."
            }
        }
    }

    fun launchSingleSlotOnTv(slotIndex: Int) {
        val ds = SecondScreenSession.state.value
        val app = ds.slotApps.getOrNull(slotIndex) ?: return
        SecondScreenSession.setStandbyDockEnabled(false)
        recordRecentApp(app)

        val tvDisplayId = ds.connectedDisplayId
        if (tvDisplayId == null) {
            val ok = OpenAppPicker.launchAppOnPhone(getApplication(), app.packageName, adjacent = false)
            _launchFeedback.value = if (ok) "Opened ${app.label} on phone" else "Could not open ${app.label}"
            return
        }

        val bounds = OpenAppPicker.computeSideBySideBounds(
            displayWidth = ds.connectedDisplayWidth,
            displayHeight = ds.connectedDisplayHeight,
            splitCount = ds.splitCount
        )[slotIndex.coerceIn(0, ds.splitCount - 1)]

        val ok = OpenAppPicker.launchAppInTvSlot(
            context = getApplication(),
            packageName = app.packageName,
            tvDisplayId = tvDisplayId,
            bounds = bounds,
            adjacent = slotIndex > 0
        )
        _launchFeedback.value = if (ok) {
            "Opened ${app.label} in TV Screen ${slotIndex + 1} (${bounds.resolutionLabel()})"
        } else {
            "Could not launch ${app.label} on TV display"
        }
    }

    // --- Improved Dual-Mode Trackpad (Samsung Tizen Pointer + Swipe D-Pad + TV Keyboard) ---

    fun setTrackpadMode(mode: TrackpadMode) {
        _trackpadMode.value = mode
    }

    fun setTrackpadSensitivity(sensitivity: Float) {
        _trackpadSensitivity.value = sensitivity.coerceIn(0.5f, 2.5f)
    }

    private fun resolveTvPointerResolution(): Long {
        val tvRes = _selectedTv.value?.resolution.orEmpty()
        val parts = tvRes.lowercase().split("x")
        if (parts.size == 2) {
            val w = parts[0].trim().toIntOrNull()
            val h = parts[1].trim().toIntOrNull()
            if (w != null && h != null && w >= 640 && h >= 480) {
                return packInts(w, h)
            }
        }
        val ds = SecondScreenSession.state.value
        return packInts(
            ds.connectedDisplayWidth.coerceAtLeast(1280),
            ds.connectedDisplayHeight.coerceAtLeast(720)
        )
    }

    fun moveTrackpadPointer(deltaXNormalized: Float, deltaYNormalized: Float) {
        val sensitivity = _trackpadSensitivity.value
        val speed = hypot(deltaXNormalized.toDouble(), deltaYNormalized.toDouble()).toFloat()
        // Gentle velocity acceleration: slow drags = precision, fast flicks = full-TV glide
        val accel = (1f + (speed * 6.5f).coerceAtMost(1.35f)) * sensitivity
        var next = CursorState()
        _cursorState.update { cur ->
            next = cur.copy(
                x = (cur.x + deltaXNormalized * accel).coerceIn(0f, 1f),
                y = (cur.y + deltaYNormalized * accel).coerceIn(0f, 1f),
                lastDirectionLabel = null
            )
            next
        }

        val packedRes = resolveTvPointerResolution()
        val tvW = unpackInt1(packedRes)
        val tvH = unpackInt2(packedRes)
        val px = (next.x * tvW).toInt().coerceIn(0, tvW)
        val py = (next.y * tvH).toInt().coerceIn(0, tvH)
        pointerChannel.trySend(packInts(px, py))
    }

    fun recenterTrackpadPointer() {
        _cursorState.update { it.copy(x = 0.5f, y = 0.5f, lastDirectionLabel = "Centered") }
        val packedRes = resolveTvPointerResolution()
        val tvW = unpackInt1(packedRes)
        val tvH = unpackInt2(packedRes)
        pointerChannel.trySend(packInts(tvW / 2, tvH / 2))
    }

    fun trackpadPrimaryClick() {
        _cursorState.update { it.copy(clickPulse = it.clickPulse + 1) }
        val mode = _trackpadMode.value
        viewModelScope.launch(Dispatchers.IO) {
            if (mode == TrackpadMode.TV_POINTER) {
                remote.sendMouseClick(rightClick = false)
            } else {
                remote.sendKey(SamsungRemoteKey.ENTER)
            }
        }
    }

    fun trackpadSecondaryClickOrBack() {
        val mode = _trackpadMode.value
        viewModelScope.launch(Dispatchers.IO) {
            if (mode == TrackpadMode.TV_POINTER) {
                if (!remote.sendMouseClick(rightClick = true)) {
                    remote.sendKey(SamsungRemoteKey.RETURN)
                }
            } else {
                remote.sendKey(SamsungRemoteKey.RETURN)
            }
        }
    }

    fun trackpadSwipeDirection(key: SamsungRemoteKey) {
        _cursorState.update { it.copy(lastDirectionLabel = key.label) }
        viewModelScope.launch(Dispatchers.IO) {
            remote.sendKey(key)
        }
    }

    fun trackpadScrollVertical(deltaY: Float) {
        if (abs(deltaY) < 0.5f) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastScrollKeyMs < 110L) return
        lastScrollKeyMs = now
        val key = if (deltaY > 0f) SamsungRemoteKey.DOWN else SamsungRemoteKey.UP
        _cursorState.update { it.copy(lastDirectionLabel = if (deltaY > 0f) "Scroll Down" else "Scroll Up") }
        viewModelScope.launch(Dispatchers.IO) {
            remote.sendKey(key)
        }
    }

    fun sendTvKeyboardText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val sent = remote.sendInputText(text)
            if (!sent) {
                _launchFeedback.value = "Pair your Samsung 7 TV in Screencast tab to send keyboard text."
            }
        }
    }

    // --- Samsung 7 Tizen Remote & Discovery ---

    fun scanForSamsungTvs() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _isScanning.value = true
            try {
                discovery.discoverSsdp(timeoutMs = 3200).collect { found ->
                    mergeDiscoveredTvs(found)
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun scanSubnetForSamsungTvs() {
        subnetScanJob?.cancel()
        subnetScanJob = viewModelScope.launch {
            _isSubnetScanning.value = true
            try {
                val ip = withContext(Dispatchers.IO) { NetworkUtils.getLocalWifiIpAddress() }
                    ?: return@launch
                _localIp.value = ip
                val found = discovery.scanSubnetForSamsungTvs(ip)
                mergeDiscoveredTvs(found)
            } finally {
                _isSubnetScanning.value = false
            }
        }
    }

    fun addManualTvIp(ipAddress: String) {
        val cleanIp = ipAddress.trim()
        if (cleanIp.isBlank()) return
        viewModelScope.launch {
            val probed = discovery.probeSamsungTv(cleanIp)
                ?: SamsungTvDevice(
                    id = "manual-$cleanIp",
                    name = "Samsung 7 Smart TV",
                    ipAddress = cleanIp,
                    modelName = "Manual Wi-Fi TV",
                    isSeries7 = true,
                    isManual = true
                )
            mergeDiscoveredTvs(listOf(probed))
            linkTizenRemote(probed)
        }
    }

    private fun mergeDiscoveredTvs(incoming: List<SamsungTvDevice>) {
        if (incoming.isEmpty()) return
        _discoveredTvs.update { current ->
            val byIp = LinkedHashMap<String, SamsungTvDevice>()
            current.forEach { byIp[it.ipAddress] = it }
            incoming.forEach { byIp[it.ipAddress] = it }
            byIp.values.sortedByDescending { it.isSeries7 }
        }
    }

    fun linkTizenRemote(tv: SamsungTvDevice) {
        _selectedTv.value = tv
        remote.connect(tv)
    }

    fun reconnectSelectedTv() {
        val tv = _selectedTv.value ?: return
        remote.connect(tv)
    }

    fun disconnectTv() {
        remote.disconnect()
    }

    fun sendRemoteKey(key: SamsungRemoteKey) {
        viewModelScope.launch(Dispatchers.IO) {
            remote.sendKey(key)
        }
    }

    fun wakeTv(tv: SamsungTvDevice) {
        val mac = tv.wifiMac ?: return
        viewModelScope.launch {
            remote.wakeTv(mac, tv.ipAddress)
        }
    }

    override fun onCleared() {
        pointerChannel.close()
        remote.close()
        super.onCleared()
    }
}
