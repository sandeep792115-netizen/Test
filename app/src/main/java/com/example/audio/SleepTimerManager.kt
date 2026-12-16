package com.example.audio

import com.example.model.SleepTimerMode
import com.example.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages countdown, end-of-song, and end-of-playlist sleep timers with gradual fade-out.
 */
class SleepTimerManager(
    private val scope: CoroutineScope,
    private val onSetVolume: (Float) -> Unit,
    private val onTimerElapsed: () -> Unit
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var tickerJob: Job? = null

    fun startDuration(minutes: Int, fadeDurationSec: Int) {
        val totalMs = (minutes.coerceIn(1, 720)) * 60_000L
        val fadeSec = fadeDurationSec.coerceIn(0, 120)
        tickerJob?.cancel()
        onSetVolume(1f)
        _state.value = SleepTimerState(
            isActive = true,
            mode = SleepTimerMode.DURATION,
            totalDurationMs = totalMs,
            remainingMs = totalMs,
            fadeDurationSec = fadeSec,
            isFading = false
        )
        tickerJob = scope.launch {
            var remaining = totalMs
            val stepMs = 250L
            while (remaining > 0L) {
                delay(stepMs)
                remaining = (remaining - stepMs).coerceAtLeast(0L)
                val fadeMs = fadeSec * 1000L
                val fading = fadeMs > 0L && remaining <= fadeMs
                if (fading) {
                    val fraction = (remaining.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
                    // Smooth equal-power-like curve
                    onSetVolume(fraction * fraction)
                }
                _state.value = _state.value.copy(remainingMs = remaining, isFading = fading)
            }
            onTimerElapsed()
            delay(200L)
            onSetVolume(1f)
            _state.value = SleepTimerState(fadeDurationSec = fadeSec)
        }
    }

    fun startEndOfTrack(fadeDurationSec: Int) {
        tickerJob?.cancel()
        onSetVolume(1f)
        _state.value = SleepTimerState(
            isActive = true,
            mode = SleepTimerMode.END_OF_TRACK,
            fadeDurationSec = fadeDurationSec.coerceIn(0, 120)
        )
    }

    fun startEndOfPlaylist(fadeDurationSec: Int) {
        tickerJob?.cancel()
        onSetVolume(1f)
        _state.value = SleepTimerState(
            isActive = true,
            mode = SleepTimerMode.END_OF_PLAYLIST,
            fadeDurationSec = fadeDurationSec.coerceIn(0, 120)
        )
    }

    fun extend(extraMinutes: Int) {
        val current = _state.value
        if (!current.isActive || current.mode != SleepTimerMode.DURATION) return
        val newTotalMin = ((current.remainingMs + extraMinutes * 60_000L) / 60_000L).toInt().coerceAtLeast(1)
        startDuration(newTotalMin, current.fadeDurationSec)
    }

    fun onTrackTransition(isEndOfQueue: Boolean) {
        val current = _state.value
        if (!current.isActive) return
        when (current.mode) {
            SleepTimerMode.END_OF_TRACK -> {
                onTimerElapsed()
                cancel()
            }
            SleepTimerMode.END_OF_PLAYLIST -> {
                if (isEndOfQueue) {
                    onTimerElapsed()
                    cancel()
                }
            }
            SleepTimerMode.DURATION -> Unit
        }
    }

    fun cancel() {
        tickerJob?.cancel()
        tickerJob = null
        onSetVolume(1f)
        _state.value = SleepTimerState(fadeDurationSec = _state.value.fadeDurationSec)
    }
}
