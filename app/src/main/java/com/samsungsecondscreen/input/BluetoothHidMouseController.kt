package com.samsungsecondscreen.input

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

data class PairedBtHost(
    val name: String,
    val address: String
)

data class BluetoothHidState(
    val isSupported: Boolean = true,
    val isRegistered: Boolean = false,
    val connectedHostName: String? = null,
    val connectedHostAddress: String? = null,
    val pairedHosts: List<PairedBtHost> = emptyList(),
    val statusMessage: String = "Pair phone with Samsung TV over Bluetooth for hardware mouse & scroll"
) {
    val isConnected: Boolean get() = connectedHostAddress != null
}

/**
 * Official Android SDK [BluetoothHidDevice] (API 28+) wireless Bluetooth HID Mouse + Scroll Wheel.
 * Works natively across ALL Samsung TV screens (Home, YouTube, Netflix, Smart Hub, HDMI, DeX)
 * with ZERO web browser dependency!
 */
class BluetoothHidMouseController(private val context: Context) {

    companion object {
        const val BUTTON_LEFT = 0x01
        const val BUTTON_RIGHT = 0x02
        const val BUTTON_MIDDLE = 0x04

        /**
         * Standard USB/Bluetooth HID 3-Button Mouse + Relative X/Y + Vertical Scroll Wheel Descriptor.
         * Report layout (4 bytes): [buttons(1), dx(1), dy(1), wheel(1)]
         */
        val MOUSE_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
            0x05, 0x01, // Usage Page (Generic Desktop)
            0x09, 0x02, // Usage (Mouse)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x09, 0x01, //   Usage (Pointer)
            0xA1.toByte(), 0x00, //   Collection (Physical)
            0x05, 0x09, //     Usage Page (Button)
            0x19, 0x01, //     Usage Minimum (Button 1)
            0x29, 0x03, //     Usage Maximum (Button 3)
            0x15, 0x00, //     Logical Minimum (0)
            0x25, 0x01, //     Logical Maximum (1)
            0x95.toByte(), 0x03, // Report Count (3)
            0x75, 0x01, //     Report Size (1)
            0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01, // Report Count (1)
            0x75, 0x05, //     Report Size (5) padding
            0x81.toByte(), 0x01, // Input (Constant)
            0x05, 0x01, //     Usage Page (Generic Desktop)
            0x09, 0x30, //     Usage (X)
            0x09, 0x31, //     Usage (Y)
            0x09, 0x38, //     Usage (Wheel)
            0x15, 0x81.toByte(), // Logical Minimum (-127)
            0x25, 0x7F, //     Logical Maximum (127)
            0x75, 0x08, //     Report Size (8)
            0x95.toByte(), 0x03, // Report Count (3)
            0x81.toByte(), 0x06, // Input (Data, Variable, Relative)
            0xC0.toByte(), //   End Collection
            0xC0.toByte()  // End Collection
        )

        /**
         * Builds a standard 4-byte HID mouse report: `[buttons, dx, dy, wheel]`, clamping signed 8-bit deltas.
         */
        fun buildMouseReport(
            buttons: Int = 0,
            dx: Int = 0,
            dy: Int = 0,
            wheel: Int = 0
        ): ByteArray {
            return byteArrayOf(
                (buttons and 0x07).toByte(),
                dx.coerceIn(-127, 127).toByte(),
                dy.coerceIn(-127, 127).toByte(),
                wheel.coerceIn(-127, 127).toByte()
            )
        }
    }

    private val _state = MutableStateFlow(
        BluetoothHidState(isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
    )
    val state: StateFlow<BluetoothHidState> = _state.asStateFlow()

    private val executor = Executors.newSingleThreadExecutor()
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val btAdapter: BluetoothAdapter? get() = btManager?.adapter

    @Volatile
    private var hidDevice: BluetoothHidDevice? = null

    @Volatile
    private var connectedHost: BluetoothDevice? = null

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedHosts() {
        if (!hasBluetoothPermission()) {
            _state.update { it.copy(statusMessage = "Grant Bluetooth permission to use BT Mouse") }
            return
        }
        val adapter = btAdapter
        if (adapter == null || !adapter.isEnabled) {
            _state.update {
                it.copy(
                    pairedHosts = emptyList(),
                    statusMessage = "Enable Bluetooth to connect as a wireless mouse"
                )
            }
            return
        }
        val bonded = runCatching {
            adapter.bondedDevices.orEmpty()
                .map { PairedBtHost(name = it.name ?: it.address, address = it.address) }
                .sortedByDescending { it.name.contains("samsung", ignoreCase = true) || it.name.contains("tv", ignoreCase = true) }
        }.getOrDefault(emptyList())
        _state.update { it.copy(pairedHosts = bonded) }
    }

    @SuppressLint("MissingPermission")
    fun register() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.update { it.copy(isSupported = false, statusMessage = "Bluetooth HID requires Android 9+") }
            return
        }
        if (!hasBluetoothPermission()) {
            _state.update { it.copy(statusMessage = "Bluetooth permission required for HID Mouse") }
            return
        }
        val adapter = btAdapter
        if (adapter == null || !adapter.isEnabled) {
            _state.update { it.copy(statusMessage = "Turn on Bluetooth first") }
            return
        }
        refreshPairedHosts()
        if (hidDevice != null) return

        adapter.getProfileProxy(context.applicationContext, serviceListener, BluetoothProfile.HID_DEVICE)
    }

    @SuppressLint("MissingPermission")
    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
            val hid = proxy as BluetoothHidDevice
            hidDevice = hid
            val sdp = BluetoothHidDeviceAppSdpSettings(
                "Tv secondscreen Mouse",
                "Wireless Bluetooth Mouse & Scroll Wheel",
                "Tv secondscreen",
                BluetoothHidDevice.SUBCLASS1_MOUSE,
                MOUSE_REPORT_DESCRIPTOR
            )
            val qos = BluetoothHidDeviceAppQosSettings(
                BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
                800, 9, 0, 11250, BluetoothHidDeviceAppQosSettings.MAX
            )
            runCatching {
                hid.registerApp(sdp, null, qos, executor, createHidCallback())
            }.onFailure { err ->
                _state.update { it.copy(statusMessage = "BT HID init error: ${err.message}") }
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedHost = null
                _state.update {
                    it.copy(
                        isRegistered = false,
                        connectedHostName = null,
                        connectedHostAddress = null
                    )
                }
            }
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun createHidCallback(): BluetoothHidDevice.Callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            _state.update {
                it.copy(
                    isRegistered = registered,
                    statusMessage = if (registered) {
                        "BT Mouse ready — tap your Samsung TV below to connect"
                    } else {
                        "BT Mouse unregistered"
                    }
                )
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    _state.update {
                        it.copy(
                            connectedHostName = device?.name ?: device?.address ?: "Bluetooth Host",
                            connectedHostAddress = device?.address,
                            statusMessage = "BT Mouse connected to ${device?.name ?: "TV"}"
                        )
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedHost?.address == device?.address) {
                        connectedHost = null
                    }
                    _state.update {
                        it.copy(
                            connectedHostName = null,
                            connectedHostAddress = null,
                            statusMessage = "BT Mouse disconnected — tap host to reconnect"
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectHost(address: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasBluetoothPermission()) return false
        val hid = hidDevice ?: run {
            register()
            return false
        }
        val device = btAdapter?.bondedDevices?.firstOrNull { it.address == address } ?: return false
        _state.update { it.copy(statusMessage = "Connecting BT Mouse to ${device.name ?: address}...") }
        return runCatching { hid.connect(device) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun disconnectHost() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasBluetoothPermission()) return
        val host = connectedHost ?: return
        runCatching { hidDevice?.disconnect(host) }
    }

    @SuppressLint("MissingPermission")
    fun sendMove(dx: Int, dy: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasBluetoothPermission()) return false
        val hid = hidDevice ?: return false
        val host = connectedHost ?: return false
        return runCatching {
            hid.sendReport(host, 0, buildMouseReport(buttons = 0, dx = dx, dy = dy, wheel = 0))
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun sendClick(rightClick: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasBluetoothPermission()) return false
        val hid = hidDevice ?: return false
        val host = connectedHost ?: return false
        val mask = if (rightClick) BUTTON_RIGHT else BUTTON_LEFT
        return runCatching {
            val down = hid.sendReport(host, 0, buildMouseReport(buttons = mask))
            val up = hid.sendReport(host, 0, buildMouseReport(buttons = 0))
            down && up
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun sendScroll(wheelDelta: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasBluetoothPermission()) return false
        val hid = hidDevice ?: return false
        val host = connectedHost ?: return false
        return runCatching {
            hid.sendReport(host, 0, buildMouseReport(wheel = wheelDelta))
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun close() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                disconnectHost()
                if (hasBluetoothPermission()) {
                    hidDevice?.unregisterApp()
                }
                hidDevice?.let { btAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
            }
        }
        hidDevice = null
        connectedHost = null
        executor.shutdownNow()
    }
}
