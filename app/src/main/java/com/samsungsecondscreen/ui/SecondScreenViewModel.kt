package com.samsungsecondscreen.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.samsungsecondscreen.apps.LaunchableApp
import com.samsungsecondscreen.apps.OpenAppPicker
import com.samsungsecondscreen.audio.AudioControlState
import com.samsungsecondscreen.audio.ScreenAudioController
import com.samsungsecondscreen.display.CastOptionMode
import com.samsungsecondscreen.display.CursorState
import com.samsungsecondscreen.display.SecondScreenState
import com.samsungsecondscreen.display.TrackpadMode
import com.samsungsecondscreen.input.BluetoothHidMouseController
import com.samsungsecondscreen.input.BluetoothHidState
import com.samsungsecondscreen.input.TvPointerBridge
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
import kotlin.math.roundToInt

data class MainUiState(
    val displayState: SecondScreenState = SecondScreenState(),
    val discoveredTvs: List<SamsungTvDevice> = emptyList(),
    val selectedTv: SamsungTvDevice? = null,
    val tvConnectionState: TvConnectionState = TvConnectionState.DISCONNECTED,
    val tvStatusMessage: String = "Tap Scan to pair your Samsung 7 Tizen Remote",
    val isScanning: Boolean = false,
    val isSubnetScanning: Boolean = false,
    val localIp: String? = null,
    val installedApps: List<LaunchableApp> = emptyList(),
    val recentApps: List<LaunchableApp> = emptyList(),
    val isLoadingApps: Boolean = false,
    val isFreeformFlagEnabled: Boolean = false,
    val launchFeedback: String? = null,
    val trackpadMode: TrackpadMode = TrackpadMode.CAST_POINTER,
    val trackpadSensitivity: Float = 1.35f,
    val isTvPointerServiceEnabled: Boolean = false,
    val bluetoothHidState: BluetoothHidState = BluetoothHidState(),
    val audioState: AudioControlState = AudioControlState()
)

class SecondScreenViewModel(application: Application) : AndroidViewModel(application) {

    private val discovery = SamsungTvDiscovery(application.applicationContext)
    private val remote = SamsungTizenRemote(application.applicationContext)
    private val btHidMouse = BluetoothHidMouseController(application.applicationContext)
    private val audioController = ScreenAudioController(application.applicationContext)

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
    private val _trackpadMode = MutableStateFlow(TrackpadMode.CAST_POINTER)
    private val _trackpadSensitivity = MutableStateFlow(1.35f)
    private val _audioState = MutableStateFlow(audioController.readSnapshot(0))
    private val _activeSoundSlot = MutableStateFlow(0)

    // High-frequency pointer state kept strictly separate from MainUiState for 0Hz full-screen recomposition!
    private val _cursorState = MutableStateFlow(CursorState())
    val cursorState: StateFlow<CursorState> = _cursorState.asStateFlow()

    private var scanJob: Job? = null
    private var subnetScanJob: Job? = null
    private var launchJob: Job? = null
    private var lastAutoStartMs: Long = 0L
    private var lastScrollDispatchMs: Long = 0L

    private val environmentFlow = combine(
        _isScanning,
        _isSubnetScanning,
        _localIp,
        _installedApps,
        _recentApps,
        _isLoadingApps,
        _isFreeformFlagEnabled,
        _launchFeedback
    ) { v -> v }

    private val inputFlow = combine(
        _trackpadMode,
        _trackpadSensitivity,
        TvPointerBridge.isConnected,
        btHidMouse.state,
        _audioState
    ) { mode, sens, a11yConnected, btState, audio ->
        InputSnapshot(mode, sens, a11yConnected, btState, audio)
    }

    private data class InputSnapshot(
        val mode: TrackpadMode,
        val sensitivity: Float,
        val a11yConnected: Boolean,
        val btState: BluetoothHidState,
        val audio: AudioControlState
    )

    val uiState: StateFlow<MainUiState> = combine(
        SecondScreenSession.state,
        _discoveredTvs,
        _selectedTv,
        remote.connectionState,
        remote.statusMessage,
        environmentFlow,
        inputFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val env = values[5] as Array<Any?>
        val inp = values[6] as InputSnapshot
        MainUiState(
            displayState = values[0] as SecondScreenState,
            discoveredTvs = values[1] as List<SamsungTvDevice>,
            selectedTv = values[2] as SamsungTvDevice?,
            tvConnectionState = values[3] as TvConnectionState,
            tvStatusMessage = values[4] as String,
            isScanning = env[0] as Boolean,
            isSubnetScanning = env[1] as Boolean,
            localIp = env[2] as String?,
            installedApps = env[3] as List<LaunchableApp>,
            recentApps = env[4] as List<LaunchableApp>,
            isLoadingApps = env[5] as Boolean,
            isFreeformFlagEnabled = env[6] as Boolean,
            launchFeedback = env[7] as String?,
            trackpadMode = inp.mode,
            trackpadSensitivity = inp.sensitivity,
            isTvPointerServiceEnabled = inp.a11yConnected,
            bluetoothHidState = inp.btState,
            audioState = inp.audio
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        refreshEnvironmentState()
        refreshConnectedDisplaySnapshot()
        refreshPointerAndAudioState()
        loadLaunchableApps()
        scanForSamsungTvs()
    }

    fun refreshEnvironmentState() {
        viewModelScope.launch(Dispatchers.IO) {
            _localIp.value = NetworkUtils.getLocalWifiIpAddress()
            _isFreeformFlagEnabled.value = OpenAppPicker.isExternalMultiWindowFlagEnabled(getApplication())
        }
    }

    fun refreshPointerAndAudioState() {
        _audioState.value = audioController.readSnapshot(_activeSoundSlot.value)
        btHidMouse.refreshPairedHosts()
    }

    /**
     * Passively checks for an active wireless/wired external TV display without starting a
     * foreground service while idle (Play Console Foreground Services Policy compliance).
     */
    fun refreshConnectedDisplaySnapshot() {
        val dm = getApplication<Application>().getSystemService(Context.DISPLAY_SERVICE)
            as? DisplayManager ?: return
        val external = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
            ?: dm.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }

        if (external != null) {
            val mode = external.mode
            SecondScreenSession.updateState {
                it.copy(
                    connectedDisplayId = external.displayId,
                    connectedDisplayName = external.name ?: "Samsung TV Display",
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
            TvPointerBridge.hideCursor()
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

    // --- Casting Options ---

    fun setCastMode(mode: CastOptionMode) {
        SecondScreenSession.setCastMode(mode)
    }

    fun selectCastRoute(routeId: String) {
        startScreencastService()
        val ok = SecondScreenSession.selectCastRoute(routeId)
        if (!ok) {
            _launchFeedback.value = "Open Wireless Cast settings to connect your Samsung TV."
        }
    }

    fun disconnectCastRoute() {
        SecondScreenSession.disconnectCastRoute()
    }

    // --- Real Multi-App 1 / 2 / 3 Side-by-Side Split-Screen Controls ---

    fun setSplitCount(count: Int) {
        val clamped = count.coerceIn(1, 3)
        SecondScreenSession.setSplitCount(clamped)
        if (_activeSoundSlot.value >= clamped) {
            _activeSoundSlot.value = 0
            _audioState.value = audioController.readSnapshot(0)
        }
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

    private fun recordRecentApp(app: LaunchableApp) {
        _recentApps.update { current ->
            listOf(app) + current.filterNot { it.packageName == app.packageName }.take(9)
        }
    }

    fun launchAllSplitAppsOnTv(activity: Activity? = null) {
        val launchContext: Context = activity ?: getApplication()
        val ds = SecondScreenSession.state.value
        val activeSlots = ds.slotApps.take(ds.splitCount.coerceIn(1, 3))
        val nonNullSlots = activeSlots.mapIndexedNotNull { idx, app ->
            if (app != null) idx to app else null
        }
        if (nonNullSlots.isEmpty()) {
            _launchFeedback.value = "Pick at least one app for your split screen slots first."
            return
        }

        val tvDisplayId = ds.connectedDisplayId
        val useExtended = tvDisplayId != null && ds.castMode != CastOptionMode.MIRROR_SPLIT
        val boundsList = OpenAppPicker.computeSideBySideBounds(
            displayWidth = ds.connectedDisplayWidth,
            displayHeight = ds.connectedDisplayHeight,
            splitCount = ds.splitCount
        )

        launchJob?.cancel()
        launchJob = viewModelScope.launch {
            if (!useExtended) {
                var launched = 0
                nonNullSlots.forEachIndexed { order, (_, app) ->
                    if (order > 0) delay(340L)
                    if (OpenAppPicker.launchAppOnPhone(launchContext, app.packageName, adjacent = order > 0)) {
                        launched++
                    }
                }
                _launchFeedback.value = if (launched > 0) {
                    "Opened $launched app(s) side-by-side (Mirror Split mode)."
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
                    context = launchContext,
                    packageName = app.packageName,
                    tvDisplayId = currentDisplayId,
                    bounds = slotBounds,
                    adjacent = order > 0
                )
                if (ok) launchedOnTv++
            }

            if (launchedOnTv > 0) {
                // Show live TV pointer immediately if user enabled the Accessibility pointer
                val cur = _cursorState.value
                SecondScreenSession.state.value.connectedDisplayId?.let { id ->
                    TvPointerBridge.updateCursor(id, cur.x, cur.y)
                }
                _launchFeedback.value =
                    "Launched $launchedOnTv app(s) side-by-side on ${ds.connectedDisplayName ?: "Samsung TV"}!"
            } else {
                _launchFeedback.value =
                    "Enable 'Freeform windows on secondary display' in Developer Options or switch Cast mode to Mirror Split."
            }
        }
    }

    fun launchSingleSlotOnTv(slotIndex: Int, activity: Activity? = null) {
        val launchContext: Context = activity ?: getApplication()
        val ds = SecondScreenSession.state.value
        val app = ds.slotApps.getOrNull(slotIndex) ?: return
        recordRecentApp(app)

        val tvDisplayId = ds.connectedDisplayId
        if (tvDisplayId == null || ds.castMode == CastOptionMode.MIRROR_SPLIT) {
            val ok = OpenAppPicker.launchAppOnPhone(launchContext, app.packageName, adjacent = slotIndex > 0)
            _launchFeedback.value = if (ok) "Opened ${app.label}" else "Could not open ${app.label}"
            return
        }

        val bounds = OpenAppPicker.computeSideBySideBounds(
            displayWidth = ds.connectedDisplayWidth,
            displayHeight = ds.connectedDisplayHeight,
            splitCount = ds.splitCount
        )[slotIndex.coerceIn(0, ds.splitCount - 1)]

        val ok = OpenAppPicker.launchAppInTvSlot(
            context = launchContext,
            packageName = app.packageName,
            tvDisplayId = tvDisplayId,
            bounds = bounds,
            adjacent = slotIndex > 0
        )
        _launchFeedback.value = if (ok) {
            "Opened ${app.label} in Screen ${slotIndex + 1} (${bounds.resolutionLabel()})"
        } else {
            "Could not launch ${app.label} on TV display"
        }
    }

    // --- Per-Screen Audio Source Selector (Choose Sound from Screen 1, 2, or 3!) ---

    fun selectAudioScreen(slotIndex: Int, activity: Activity? = null) {
        val ds = SecondScreenSession.state.value
        if (slotIndex < 0) {
            audioController.pauseOtherScreensAudio()
            audioController.setMuted(true)
            _activeSoundSlot.value = -1
            _audioState.value = audioController.readSnapshot(-1)
            _launchFeedback.value = "All TV screen audio muted."
            return
        }

        val clamped = slotIndex.coerceIn(0, ds.splitCount - 1)
        val targetApp = ds.slotApps.getOrNull(clamped)
        _activeSoundSlot.value = clamped

        viewModelScope.launch {
            // 1. Pause/silence audio currently playing in the other side-by-side screens
            audioController.pauseOtherScreensAudio()
            audioController.setMuted(false)

            // 2. Focus chosen screen's app inside its exact TV split bounds & resume its audio
            if (targetApp != null) {
                val launchContext: Context = activity ?: getApplication()
                val tvDisplayId = ds.connectedDisplayId
                if (tvDisplayId != null && ds.castMode != CastOptionMode.MIRROR_SPLIT) {
                    val bounds = OpenAppPicker.computeSideBySideBounds(
                        ds.connectedDisplayWidth,
                        ds.connectedDisplayHeight,
                        ds.splitCount
                    )[clamped]
                    OpenAppPicker.launchAppInTvSlot(
                        context = launchContext,
                        packageName = targetApp.packageName,
                        tvDisplayId = tvDisplayId,
                        bounds = bounds,
                        adjacent = false,
                        reorderToFront = true
                    )
                }
                delay(220L)
                audioController.resumeFocusedScreenAudio()
                _launchFeedback.value = "Sound switched to Screen ${clamped + 1} (${targetApp.label})"
            } else {
                _launchFeedback.value = "Sound focus set to Screen ${clamped + 1} (pick an app for this slot)"
            }
            _audioState.value = audioController.readSnapshot(clamped)
        }
    }

    fun setMediaVolume(fraction: Float) {
        audioController.setVolumePercent(fraction)
        _audioState.value = audioController.readSnapshot(_activeSoundSlot.value)
    }

    fun toggleMediaMute() {
        val nextMuted = !_audioState.value.isMuted
        audioController.setMuted(nextMuted)
        _audioState.value = audioController.readSnapshot(if (nextMuted) -1 else _activeSoundSlot.value.coerceAtLeast(0))
    }

    fun toggleMediaPlayPause() {
        audioController.togglePlayPause()
        _audioState.value = audioController.readSnapshot(_activeSoundSlot.value)
    }

    // --- Redone Real Mouse & Scroll Engines (ZERO TV Browser Mouse!) ---

    fun setTrackpadMode(mode: TrackpadMode) {
        _trackpadMode.value = mode
        if (mode == TrackpadMode.BLUETOOTH_HID) {
            btHidMouse.refreshPairedHosts()
        }
    }

    fun setTrackpadSensitivity(sensitivity: Float) {
        _trackpadSensitivity.value = sensitivity.coerceIn(0.5f, 2.5f)
    }

    fun initBluetoothHidMouse() {
        btHidMouse.register()
    }

    fun connectBluetoothHidHost(address: String) {
        btHidMouse.connectHost(address)
    }

    fun disconnectBluetoothHidHost() {
        btHidMouse.disconnectHost()
    }

    private fun resolveTargetPointerDisplayId(): Int {
        return SecondScreenSession.state.value.connectedDisplayId ?: Display.DEFAULT_DISPLAY
    }

    fun moveTrackpadPointer(deltaXNormalized: Float, deltaYNormalized: Float) {
        val sensitivity = _trackpadSensitivity.value
        val speed = hypot(deltaXNormalized.toDouble(), deltaYNormalized.toDouble()).toFloat()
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

        when (_trackpadMode.value) {
            TrackpadMode.CAST_POINTER -> {
                val targetDisplay = resolveTargetPointerDisplayId()
                TvPointerBridge.updateCursor(targetDisplay, next.x, next.y)
            }
            TrackpadMode.BLUETOOTH_HID -> {
                val dx = (deltaXNormalized * accel * 420f).roundToInt().coerceIn(-127, 127)
                val dy = (deltaYNormalized * accel * 420f).roundToInt().coerceIn(-127, 127)
                if (dx != 0 || dy != 0) {
                    btHidMouse.sendMove(dx, dy)
                }
            }
            TrackpadMode.SWIPE_DPAD -> Unit
        }
    }

    fun recenterTrackpadPointer() {
        _cursorState.update { it.copy(x = 0.5f, y = 0.5f, lastDirectionLabel = "Centered") }
        if (_trackpadMode.value == TrackpadMode.CAST_POINTER) {
            TvPointerBridge.updateCursor(resolveTargetPointerDisplayId(), 0.5f, 0.5f)
        }
    }

    fun focusScreenPointer(slotIndex: Int) {
        val count = SecondScreenSession.state.value.splitCount.coerceIn(1, 3)
        val clamped = slotIndex.coerceIn(0, count - 1)
        val targetX = (clamped + 0.5f) / count.toFloat()
        _cursorState.update {
            it.copy(x = targetX, y = 0.5f, lastDirectionLabel = "Screen ${clamped + 1}")
        }
        if (_trackpadMode.value == TrackpadMode.CAST_POINTER) {
            TvPointerBridge.updateCursor(resolveTargetPointerDisplayId(), targetX, 0.5f)
        }
    }

    fun trackpadPrimaryClick() {
        val cur = _cursorState.value
        _cursorState.update { it.copy(clickPulse = it.clickPulse + 1) }

        when (_trackpadMode.value) {
            TrackpadMode.CAST_POINTER -> {
                val ok = TvPointerBridge.clickAt(resolveTargetPointerDisplayId(), cur.x, cur.y, longPress = false)
                if (!ok) {
                    _launchFeedback.value = "Enable 'Tv secondscreen TV Mouse Pointer' in Accessibility to click directly inside cast apps."
                }
            }
            TrackpadMode.BLUETOOTH_HID -> {
                if (!btHidMouse.sendClick(rightClick = false)) {
                    _launchFeedback.value = "Connect a paired Bluetooth TV/host in BT Mouse mode first."
                }
            }
            TrackpadMode.SWIPE_DPAD -> {
                viewModelScope.launch(Dispatchers.IO) { remote.sendKey(SamsungRemoteKey.ENTER) }
            }
        }
    }

    fun trackpadSecondaryClickOrBack() {
        val cur = _cursorState.value
        when (_trackpadMode.value) {
            TrackpadMode.CAST_POINTER -> {
                if (!TvPointerBridge.performBack()) {
                    TvPointerBridge.clickAt(resolveTargetPointerDisplayId(), cur.x, cur.y, longPress = true)
                }
            }
            TrackpadMode.BLUETOOTH_HID -> {
                btHidMouse.sendClick(rightClick = true)
            }
            TrackpadMode.SWIPE_DPAD -> {
                viewModelScope.launch(Dispatchers.IO) { remote.sendKey(SamsungRemoteKey.RETURN) }
            }
        }
    }

    fun trackpadHomeAction() {
        when (_trackpadMode.value) {
            TrackpadMode.CAST_POINTER -> {
                if (!TvPointerBridge.performHome()) {
                    viewModelScope.launch(Dispatchers.IO) { remote.sendKey(SamsungRemoteKey.HOME) }
                }
            }
            TrackpadMode.BLUETOOTH_HID, TrackpadMode.SWIPE_DPAD -> {
                viewModelScope.launch(Dispatchers.IO) { remote.sendKey(SamsungRemoteKey.HOME) }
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
        val label = if (deltaY > 0f) "Scroll Down" else "Scroll Up"

        when (_trackpadMode.value) {
            TrackpadMode.CAST_POINTER -> {
                if (now - lastScrollDispatchMs < 240L) return
                lastScrollDispatchMs = now
                val cur = _cursorState.value
                _cursorState.update { it.copy(lastDirectionLabel = label) }
                TvPointerBridge.scrollAt(resolveTargetPointerDisplayId(), cur.x, cur.y, deltaY)
            }
            TrackpadMode.BLUETOOTH_HID -> {
                if (now - lastScrollDispatchMs < 45L) return
                lastScrollDispatchMs = now
                val wheel = if (deltaY > 0f) -2 else 2
                _cursorState.update { it.copy(lastDirectionLabel = label) }
                btHidMouse.sendScroll(wheel)
            }
            TrackpadMode.SWIPE_DPAD -> {
                if (now - lastScrollDispatchMs < 110L) return
                lastScrollDispatchMs = now
                val key = if (deltaY > 0f) SamsungRemoteKey.DOWN else SamsungRemoteKey.UP
                _cursorState.update { it.copy(lastDirectionLabel = label) }
                viewModelScope.launch(Dispatchers.IO) { remote.sendKey(key) }
            }
        }
    }

    fun sendTvKeyboardText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val sent = remote.sendInputText(text)
            if (!sent) {
                _launchFeedback.value = "Pair your Samsung 7 TV in Cast tab to send Wi-Fi keyboard text."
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
        btHidMouse.close()
        remote.close()
        super.onCleared()
    }
}
