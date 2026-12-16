package com.example.audio

import com.example.model.AudioAnalysisTelemetry
import com.example.model.AudioDeviceInfoState
import com.example.model.AudioSignalPathInfo
import com.example.model.DspConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Lock-free bridge between the UI/ViewModel thread and the real-time Media3 AudioProcessor thread.
 */
class DspController {
    private val configRef = AtomicReference(DspConfig())
    private val configVersion = AtomicInteger(0)
    private val trackResetFlag = AtomicBoolean(false)
    private val screenInteractive = AtomicBoolean(true)

    private val _config = MutableStateFlow(DspConfig())
    val config: StateFlow<DspConfig> = _config.asStateFlow()

    private val _telemetry = MutableStateFlow(AudioAnalysisTelemetry())
    val telemetry: StateFlow<AudioAnalysisTelemetry> = _telemetry.asStateFlow()

    private val _signalPath = MutableStateFlow(AudioSignalPathInfo())
    val signalPath: StateFlow<AudioSignalPathInfo> = _signalPath.asStateFlow()

    @Volatile
    private var lastTelemetryEmitMs = 0L

    fun updateConfig(transform: (DspConfig) -> DspConfig) {
        val next = transform(configRef.get())
        setConfig(next)
    }

    fun setConfig(next: DspConfig) {
        configRef.set(next)
        configVersion.incrementAndGet()
        _config.value = next
    }

    fun snapshot(): DspConfig = configRef.get()
    fun version(): Int = configVersion.get()

    fun notifyNewTrack() {
        trackResetFlag.set(true)
    }

    fun consumeTrackReset(): Boolean = trackResetFlag.getAndSet(false)

    fun setScreenInteractive(interactive: Boolean) {
        screenInteractive.set(interactive)
    }

    fun isScreenInteractive(): Boolean = screenInteractive.get()

    fun publishTelemetry(telemetry: AudioAnalysisTelemetry, visualizerActive: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        val minInterval = if (visualizerActive && screenInteractive.get()) 55L else 280L
        if (now - lastTelemetryEmitMs >= minInterval || telemetry.revertedToNeutral != _telemetry.value.revertedToNeutral) {
            lastTelemetryEmitMs = now
            _telemetry.value = telemetry
        }
    }

    fun updateSignalPath(transform: (AudioSignalPathInfo) -> AudioSignalPathInfo) {
        _signalPath.value = transform(_signalPath.value)
    }

    fun updateDeviceInSignalPath(device: AudioDeviceInfoState) {
        _signalPath.value = _signalPath.value.copy(
            outputDeviceName = device.name,
            outputDeviceType = device.type,
            outputStatus = when (device.type) {
                com.example.model.OutputDeviceType.BLUETOOTH ->
                    "Bluetooth audio path (codec & mixer controlled by Android/device)"
                com.example.model.OutputDeviceType.USB_DAC ->
                    "USB audio output via Android AudioTrack (OS mixer/DAC routing applies)"
                com.example.model.OutputDeviceType.WIRED_HEADPHONES ->
                    "Wired headphone DAC via Android audio mixer"
                else -> "Standard Android audio mixer & device speaker"
            }
        )
    }
}
