package com.samsungsecondscreen.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.Immutable

@Immutable
data class AudioControlState(
    val activeSoundSlotIndex: Int = 0, // 0, 1, 2 or -1 for muted
    val volumePercent: Float = 0.6f,
    val isMuted: Boolean = false,
    val hasActivePlayback: Boolean = false,
    val activeOutputName: String = "TV / System Audio"
)

/**
 * Multi-Screen Audio Focus & Volume Controller.
 *
 * Allows the user to pick which of the 1, 2, or 3 side-by-side TV apps produces sound:
 * 1. Briefly claims `AUDIOFOCUS_GAIN` + sends `KEYCODE_MEDIA_PAUSE` to silence/pause other screens.
 * 2. Abandons transient focus and focuses the chosen screen's app window so its audio plays cleanly.
 * 3. Provides live media volume, mute, and active playback stream detection via official `AudioManager`.
 */
class ScreenAudioController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val transientFocusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
            )
            .setOnAudioFocusChangeListener { }
            .build()

    fun readSnapshot(currentSlot: Int): AudioControlState {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        val muted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || curVol == 0
        val playing = runCatching { audioManager.activePlaybackConfigurations.isNotEmpty() }.getOrDefault(false)
        val outName = resolveAudioOutputLabel()
        return AudioControlState(
            activeSoundSlotIndex = if (muted) -1 else currentSlot,
            volumePercent = curVol.toFloat() / maxVol.toFloat(),
            isMuted = muted,
            hasActivePlayback = playing,
            activeOutputName = outName
        )
    }

    /**
     * Silences all other playing apps via official Android AudioFocus handoff + Media Pause.
     */
    fun pauseOtherScreensAudio() {
        runCatching {
            audioManager.requestAudioFocus(transientFocusRequest)
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            audioManager.abandonAudioFocusRequest(transientFocusRequest)
        }
    }

    fun resumeFocusedScreenAudio() {
        runCatching {
            if (audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            }
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        }
    }

    fun togglePlayPause() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun setVolumePercent(fraction: Float) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * maxVol).toInt().coerceIn(0, maxVol)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun setMuted(muted: Boolean) {
        runCatching {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                0
            )
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    private fun resolveAudioOutputLabel(): String {
        return runCatching {
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val external = devices.firstOrNull { dev ->
                dev.type == android.media.AudioDeviceInfo.TYPE_HDMI ||
                    dev.type == android.media.AudioDeviceInfo.TYPE_HDMI_ARC ||
                    dev.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                        (dev.type == android.media.AudioDeviceInfo.TYPE_HDMI_EARC ||
                            dev.type == android.media.AudioDeviceInfo.TYPE_REMOTE_SUBMIX ||
                            dev.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET))
            }
            when {
                external != null && !external.productName.isNullOrBlank() -> external.productName.toString()
                external != null -> "TV / External Audio"
                else -> "Phone Speaker"
            }
        }.getOrDefault("TV / System Audio")
    }
}
