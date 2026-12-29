package com.samsungsecondscreen.tv

import androidx.compose.runtime.Immutable

/**
 * Represents a discovered or manually added Samsung Smart TV on the local Wi-Fi network.
 */
@Immutable
data class SamsungTvDevice(
    val id: String,
    val name: String,
    val ipAddress: String,
    val modelName: String = "",
    val os: String = "Tizen",
    val wifiMac: String? = null,
    val resolution: String = "1920x1080",
    val tokenAuthSupport: Boolean = true,
    val isSeries7: Boolean = false,
    val powerState: String = "on",
    val avTransportControlUrl: String? = null,
    val isManual: Boolean = false
) {
    val displayTitle: String
        get() = name.removePrefix("[TV] ").ifBlank { "Samsung Smart TV ($ipAddress)" }

    val subtitle: String
        get() = buildList {
            if (modelName.isNotBlank()) add(modelName)
            if (isSeries7) add("Series 7")
            add(ipAddress)
        }.joinToString(" • ")

    companion object {
        private val SERIES_7_REGEX = Regex(
            pattern = """(7\s*series|\b[a-z]{1,2}\d{2}(mu|nu|ru|tu|au|bu|cu|du|q|s)7\d{2,3}|\b(mu|nu|ru|tu|au|bu|cu|du)7\d{3})""",
            option = RegexOption.IGNORE_CASE
        )

        fun detectSeries7(name: String, modelName: String): Boolean {
            return SERIES_7_REGEX.containsMatchIn(name) || SERIES_7_REGEX.containsMatchIn(modelName)
        }
    }
}

enum class TvConnectionState {
    DISCONNECTED,
    CONNECTING,
    AWAITING_TV_APPROVAL,
    CONNECTED,
    ERROR
}

enum class SamsungRemoteKey(val code: String, val label: String) {
    POWER("KEY_POWER", "Power"),
    UP("KEY_UP", "Up"),
    DOWN("KEY_DOWN", "Down"),
    LEFT("KEY_LEFT", "Left"),
    RIGHT("KEY_RIGHT", "Right"),
    ENTER("KEY_ENTER", "OK"),
    RETURN("KEY_RETURN", "Back"),
    HOME("KEY_HOME", "Home"),
    SOURCE("KEY_SOURCE", "Source"),
    VOL_UP("KEY_VOLUP", "Vol +"),
    VOL_DOWN("KEY_VOLDOWN", "Vol -"),
    MUTE("KEY_MUTE", "Mute"),
    PLAY("KEY_PLAY", "Play"),
    PAUSE("KEY_PAUSE", "Pause"),
    STOP("KEY_STOP", "Stop")
}
