package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.model.AudioDeviceInfoState
import com.example.model.OutputDeviceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors active Android audio output routes so the app can report accurate signal paths
 * and automatically load per-device EQ/effect profiles.
 */
class AudioDeviceMonitor(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _currentDevice = MutableStateFlow(AudioDeviceInfoState())
    val currentDevice: StateFlow<AudioDeviceInfoState> = _currentDevice.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
    }

    init {
        refresh()
        try {
            audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) {
            // Safe fallback on restricted test environments
        }
    }

    fun refresh() {
        val outputs = try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        } catch (_: Throwable) {
            emptyList()
        }

        val chosen = pickPrimaryOutput(outputs)
        val type = classify(chosen)
        val name = chosen?.productName?.toString()?.takeIf { it.isNotBlank() } ?: type.label
        val rates = chosen?.sampleRates?.toList()?.sorted() ?: emptyList()

        var spatialSupported = false
        var spatialAvailable = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            try {
                val sp = audioManager.spatializer
                spatialSupported = sp.immersiveAudioLevel != android.media.Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
                spatialAvailable = sp.isAvailable && sp.isEnabled
            } catch (_: Throwable) {
            }
        }

        _currentDevice.value = AudioDeviceInfoState(
            type = type,
            name = name,
            supportedSampleRates = rates,
            spatialAudioSupported = spatialSupported,
            spatialAudioAvailable = spatialAvailable
        )
    }

    private fun pickPrimaryOutput(devices: List<AudioDeviceInfo>): AudioDeviceInfo? {
        if (devices.isEmpty()) return null
        val priority = listOf(
            OutputDeviceType.USB_DAC,
            OutputDeviceType.WIRED_HEADPHONES,
            OutputDeviceType.BLUETOOTH,
            OutputDeviceType.OTHER,
            OutputDeviceType.SPEAKER
        )
        for (p in priority) {
            val match = devices.firstOrNull { classify(it) == p }
            if (match != null) return match
        }
        return devices.firstOrNull()
    }

    private fun classify(device: AudioDeviceInfo?): OutputDeviceType {
        if (device == null) return OutputDeviceType.SPEAKER
        return when (device.type) {
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_LINE_ANALOG -> OutputDeviceType.WIRED_HEADPHONES

            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> OutputDeviceType.BLUETOOTH

            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_USB_HEADSET -> OutputDeviceType.USB_DAC

            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> OutputDeviceType.SPEAKER

            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                ) {
                    OutputDeviceType.BLUETOOTH
                } else {
                    OutputDeviceType.OTHER
                }
            }
        }
    }
}
