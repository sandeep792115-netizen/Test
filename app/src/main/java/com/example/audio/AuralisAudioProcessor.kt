package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.DspConfig
import com.example.model.EnhancementMode
import com.example.model.ReverbRoomPreset
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Lossless-first real-time Media3 AudioProcessor.
 *
 * - Preserves exact original sample rate, channel count, and PCM bit depth (16/24/32-bit int & float).
 * - In Original mode (or instant A/B bypass), copies input bytes verbatim with zero math modification
 *   while avoiding AudioTrack flush/reconfiguration glitches.
 * - When active (Smart Enhance or Custom), processes internally in 64-bit double-precision filters
 *   with an automatic soft-knee brickwall limiter (-0.3 dBFS ceiling) to prevent clipping/distortion.
 */
@OptIn(UnstableApi::class)
class AuralisAudioProcessor(
    private val controller: DspController
) : BaseAudioProcessor() {

    private val analyzer = SmartEnhancementAnalyzer()
    private val reverb = LightweightStereoReverb()

    private val maxEqBands = 20
    private val eqFilters = Array(maxEqBands) { BiquadFilter(8) }
    private var activeEqCount = 0

    // Effect tone-shaping filters
    private val subBassFilter = BiquadFilter(8)
    private val deepBassFilter = BiquadFilter(8)
    private val midBassFilter = BiquadFilter(8)
    private val bassBoostFilter = BiquadFilter(8)
    private val vocalFilter = BiquadFilter(8)
    private val trebleFilter = BiquadFilter(8)

    // Smart Enhance 5-band conservative filters
    private val smartFilters = Array(5) { BiquadFilter(8) }
    private var lastAppliedSmartGains = List(5) { 0f }

    // Dynamics & soft-clip limiter state
    private var compEnv = 0f
    private var normEnv = 0.16f
    private var limiterGain = 1f

    // Subtle Haas delay line for virtualizer (~0.6 ms)
    private val haasDelay = FloatArray(128)
    private var haasIdx = 0

    private var appliedConfigVersion = -1
    private var cachedConfig = DspConfig()
    private var bytesPerSample = 2
    private val reverbOut = FloatArray(2)
    private val frameRef = FloatArray(8)
    private val framePost = FloatArray(8)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val supported = when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> { bytesPerSample = 2; true }
            C.ENCODING_PCM_24BIT -> { bytesPerSample = 3; true }
            C.ENCODING_PCM_32BIT -> { bytesPerSample = 4; true }
            C.ENCODING_PCM_FLOAT -> { bytesPerSample = 4; true }
            else -> false
        }
        if (!supported || inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            return AudioFormat.NOT_SET
        }
        analyzer.prepare(inputAudioFormat.sampleRate)
        reverb.prepare(inputAudioFormat.sampleRate)
        appliedConfigVersion = -1
        return inputAudioFormat
    }

    override fun onFlush() {
        eqFilters.forEach { it.reset() }
        smartFilters.forEach { it.reset() }
        subBassFilter.reset()
        deepBassFilter.reset()
        midBassFilter.reset()
        bassBoostFilter.reset()
        vocalFilter.reset()
        trebleFilter.reset()
        reverb.reset()
        haasDelay.fill(0f)
        compEnv = 0f
        limiterGain = 1f
        if (controller.consumeTrackReset()) {
            analyzer.resetForNewTrack()
            lastAppliedSmartGains = List(5) { 0f }
        }
    }

    override fun onReset() {
        onFlush()
        analyzer.resetForNewTrack()
        appliedConfigVersion = -1
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        if (controller.consumeTrackReset()) {
            analyzer.resetForNewTrack()
            lastAppliedSmartGains = List(5) { 0f }
        }

        val ver = controller.version()
        if (ver != appliedConfigVersion) {
            cachedConfig = controller.snapshot()
            reconfigureCustomFilters(cachedConfig, inputAudioFormat.sampleRate.toDouble())
            appliedConfigVersion = ver
        }

        val cfg = cachedConfig
        val channels = inputAudioFormat.channelCount
        val encoding = inputAudioFormat.encoding
        val sr = inputAudioFormat.sampleRate.toFloat()
        val frameSize = bytesPerSample * channels
        val frameCount = remaining / frameSize
        if (frameCount <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }

        val captureVis = cfg.visualizerActive && controller.isScreenInteractive()
        val isPureBypass = cfg.mode == EnhancementMode.ORIGINAL || cfg.instantBypassToOriginal
        val needsAnalysis = captureVis || cfg.mode == EnhancementMode.SMART_ENHANCE

        // Fast bit-identical copy path when Original / A-B bypass and no live telemetry needed
        if (isPureBypass && !needsAnalysis) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(frameCount * frameSize)
        val smartProfile = analyzer.getCurrentProfile()
        val runSmart = cfg.mode == EnhancementMode.SMART_ENHANCE && !cfg.instantBypassToOriginal &&
            smartProfile.isActive && !smartProfile.revertedToNeutral
        val runCustom = cfg.mode == EnhancementMode.CUSTOM && !cfg.instantBypassToOriginal

        val fx = cfg.effects
        val effectivePreampLinear = when {
            runCustom -> {
                var db = fx.preampDb
                if (fx.replayGainEnabled) db += cfg.trackReplayGainDb + fx.replayGainPreampDb
                if (fx.loudnessEnabled) db += fx.loudnessGainDb
                dbToLinear(db.coerceIn(-18f, 14f))
            }
            runSmart -> dbToLinear(smartProfile.preampDb)
            else -> 1f
        }

        val balance = when {
            runCustom -> fx.channelBalance.coerceIn(-1f, 1f)
            runSmart -> smartProfile.stereoBalanceTrim.coerceIn(-0.3f, 0.3f)
            else -> 0f
        }
        val panAngle = ((balance + 1f) * 0.25f) * Math.PI.toFloat()
        val balGainL = if (abs(balance) < 0.005f) 1f else (cos(panAngle) * 1.4142135f).coerceAtMost(1f)
        val balGainR = if (abs(balance) < 0.005f) 1f else (sin(panAngle) * 1.4142135f).coerceAtMost(1f)

        val width = if (runCustom && fx.stereoWideningEnabled) {
            (fx.stereoWidening * 2f).coerceIn(0f, 1.8f)
        } else 1f
        val useVirt = runCustom && fx.virtualizerEnabled && fx.virtualizer > 0.01f
        val virtDelaySamples = ((sr * 0.00055f).toInt()).coerceIn(8, haasDelay.size - 1)
        val useReverb = runCustom && fx.reverbPreset != ReverbRoomPreset.NONE && fx.reverbMix > 0.01f
        val useComp = runCustom && fx.compressorEnabled && fx.compressorAmount > 0.01f
        val useNorm = runCustom && fx.volumeNormalizationEnabled
        val useLimiter = (runCustom && fx.limiterEnabled) || runSmart

        val limAttack = 1f - kotlin.math.exp(-1.0 / (sr * 0.0004)).toFloat()
        val limRelease = 1f - kotlin.math.exp(-1.0 / (sr * 0.085)).toFloat()
        val compAttack = 1f - kotlin.math.exp(-1.0 / (sr * 0.008)).toFloat()
        val compRelease = 1f - kotlin.math.exp(-1.0 / (sr * 0.14)).toFloat()
        val normCoeff = 1f - kotlin.math.exp(-1.0 / (sr * 0.8)).toFloat()
        val ceiling = 0.966f // -0.3 dBFS safety ceiling

        val startPos = inputBuffer.position()
        for (f in 0 until frameCount) {
            val base = startPos + f * frameSize
            val safeCh = minOf(channels, 8)
            for (ch in 0 until safeCh) {
                val s = readSample(inputBuffer, base + ch * bytesPerSample, encoding)
                frameRef[ch] = s
                framePost[ch] = s
            }

            var sampleLimGrDb = 0f

            if (!isPureBypass && (runCustom || runSmart)) {
                // 1. Preamp + optional slow volume normalization
                var normGain = 1f
                if (useNorm) {
                    val monoAbs = abs((framePost[0] + framePost[minOf(1, safeCh - 1)]) * 0.5f)
                    if (monoAbs > 0.002f) {
                        normEnv += (monoAbs - normEnv) * normCoeff
                        normGain = (0.18f / normEnv.coerceAtLeast(0.03f)).coerceIn(0.45f, 2.2f)
                    }
                }
                val pre = effectivePreampLinear * normGain
                for (ch in 0 until safeCh) {
                    var d = (framePost[ch] * pre).toDouble()
                    if (runCustom) {
                        if (cfg.eqEnabled) {
                            for (b in 0 until activeEqCount) {
                                d = eqFilters[b].process(d, ch)
                            }
                        }
                        if (!subBassFilter.isBypassed()) d = subBassFilter.process(d, ch)
                        if (!deepBassFilter.isBypassed()) d = deepBassFilter.process(d, ch)
                        if (!midBassFilter.isBypassed()) d = midBassFilter.process(d, ch)
                        if (!bassBoostFilter.isBypassed()) d = bassBoostFilter.process(d, ch)
                        if (!vocalFilter.isBypassed()) d = vocalFilter.process(d, ch)
                        if (!trebleFilter.isBypassed()) d = trebleFilter.process(d, ch)
                    } else if (runSmart) {
                        for (b in 0 until 5) {
                            d = smartFilters[b].process(d, ch)
                        }
                    }
                    framePost[ch] = d.toFloat()
                }

                // 2. Stereo field (Mid/Side width, subtle virtualizer crossfeed, reverb, balance)
                if (safeCh >= 2) {
                    var l = framePost[0]
                    var r = framePost[1]
                    if (abs(width - 1f) > 0.02f) {
                        val mid = (l + r) * 0.5f
                        val side = (l - r) * 0.5f * width
                        l = mid + side
                        r = mid - side
                    }
                    if (useVirt) {
                        val delayed = haasDelay[(haasIdx - virtDelaySamples + haasDelay.size) % haasDelay.size]
                        haasDelay[haasIdx] = (l - r) * 0.5f
                        if (++haasIdx >= haasDelay.size) haasIdx = 0
                        val amt = fx.virtualizer * 0.22f
                        l += delayed * amt
                        r -= delayed * amt
                    }
                    if (useReverb) {
                        reverb.processStereo(
                            l, r,
                            fx.reverbPreset.roomSize,
                            fx.reverbPreset.damping,
                            fx.reverbMix,
                            reverbOut
                        )
                        l = reverbOut[0]
                        r = reverbOut[1]
                    }
                    framePost[0] = l * balGainL
                    framePost[1] = r * balGainR
                }

                // 3. Soft-knee dynamic range compressor
                if (useComp) {
                    var peak = 0f
                    for (ch in 0 until safeCh) {
                        val a = abs(framePost[ch])
                        if (a > peak) peak = a
                    }
                    val coeff = if (peak > compEnv) compAttack else compRelease
                    compEnv += (peak - compEnv) * coeff
                    val threshold = dbToLinear(-10f - fx.compressorAmount * 14f)
                    if (compEnv > threshold) {
                        val ratio = 1f + fx.compressorAmount * 3.5f
                        val overDb = linearToDb(compEnv / threshold)
                        val reductionDb = overDb * (1f - 1f / ratio)
                        val makeupDb = (fx.compressorAmount * 2.5f).coerceAtMost(reductionDb * 0.5f + 1.5f)
                        val g = dbToLinear(-reductionDb + makeupDb)
                        for (ch in 0 until safeCh) framePost[ch] *= g
                    }
                }

                // 4. Transparent safety limiter (-0.3 dBFS ceiling + soft tanh safety guard)
                if (useLimiter) {
                    var peak = 0f
                    for (ch in 0 until safeCh) {
                        val a = abs(framePost[ch])
                        if (a > peak) peak = a
                    }
                    val targetGain = if (peak > ceiling) ceiling / peak else 1f
                    val coeff = if (targetGain < limiterGain) limAttack else limRelease
                    limiterGain += (targetGain - limiterGain) * coeff
                    if (limiterGain < 0.999f) {
                        sampleLimGrDb = -linearToDb(limiterGain)
                    }
                    for (ch in 0 until safeCh) {
                        val scaled = framePost[ch] * limiterGain
                        framePost[ch] = if (abs(scaled) > ceiling) {
                            (tanh((scaled / ceiling).toDouble()) * ceiling).toFloat()
                        } else scaled
                    }
                }
            }

            // Write output — verbatim reference if pure bypass
            for (ch in 0 until channels) {
                if (isPureBypass || ch >= safeCh) {
                    val srcIdx = base + ch * bytesPerSample
                    for (b in 0 until bytesPerSample) out.put(inputBuffer.get(srcIdx + b))
                } else {
                    writeSample(out, framePost[ch].coerceIn(-1f, 1f), encoding)
                }
            }

            if (needsAnalysis) {
                val rL = frameRef[0]
                val rR = if (safeCh >= 2) frameRef[1] else rL
                val pL = if (isPureBypass) rL else framePost[0]
                val pR = if (isPureBypass) rR else if (safeCh >= 2) framePost[1] else pL
                val ready = analyzer.recordFrame(rL, rR, pL, pR, sampleLimGrDb, captureVis)
                if (ready) {
                    val (profile, telemetry) = analyzer.finalizeWindow(
                        smartModeEnabled = cfg.mode == EnhancementMode.SMART_ENHANCE,
                        autoRevertEnabled = cfg.autoRevertOnDegradation,
                        captureVisualizer = captureVis
                    )
                    if (profile.bandGainsDb != lastAppliedSmartGains) {
                        reconfigureSmartFilters(profile, sr.toDouble())
                        lastAppliedSmartGains = profile.bandGainsDb
                    }
                    controller.publishTelemetry(telemetry, captureVis)
                }
            }
        }

        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }

    private fun reconfigureCustomFilters(cfg: DspConfig, sr: Double) {
        val bands = cfg.bands
        activeEqCount = minOf(bands.size, maxEqBands)
        for (i in 0 until activeEqCount) {
            val band = bands[i]
            val type = when {
                activeEqCount >= 3 && i == 0 -> BiquadType.LOW_SHELF
                activeEqCount >= 3 && i == activeEqCount - 1 -> BiquadType.HIGH_SHELF
                else -> BiquadType.PEAKING
            }
            val q = if (type == BiquadType.PEAKING) band.q.toDouble() else 0.707
            val clampedGain = band.gainDb.coerceIn(-cfg.eqRange.maxDb, cfg.eqRange.maxDb)
            eqFilters[i].configure(type, band.frequencyHz.toDouble(), sr, clampedGain.toDouble(), q)
        }
        val fx = cfg.effects
        subBassFilter.configure(BiquadType.PEAKING, 42.0, sr, if (fx.subBassEnabled) fx.subBass * 6.5 else 0.0, 1.1)
        deepBassFilter.configure(BiquadType.LOW_SHELF, 70.0, sr, if (fx.deepBassEnabled) fx.deepBass * 6.0 else 0.0, 0.75)
        bassBoostFilter.configure(BiquadType.LOW_SHELF, 95.0, sr, if (fx.bassBoostEnabled) fx.bassBoost * 7.5 else 0.0, 0.7)
        midBassFilter.configure(BiquadType.PEAKING, 145.0, sr, if (fx.midBassEnabled) fx.midBass * 5.0 else 0.0, 1.2)
        vocalFilter.configure(BiquadType.PEAKING, 2400.0, sr, if (fx.vocalEnabled) fx.vocal * 5.5 else 0.0, 1.1)
        trebleFilter.configure(BiquadType.HIGH_SHELF, 10000.0, sr, if (fx.trebleEnabled) fx.treble * 6.5 else 0.0, 0.7)
    }

    private fun reconfigureSmartFilters(profile: SmartEnhancementProfile, sr: Double) {
        val freqs = profile.bandFreqsHz
        val gains = profile.bandGainsDb
        for (i in 0 until 5) {
            val f = freqs.getOrElse(i) { 1000f }.toDouble()
            val g = if (profile.revertedToNeutral) 0.0 else gains.getOrElse(i) { 0f }.toDouble()
            val type = when (i) {
                0 -> BiquadType.LOW_SHELF
                4 -> BiquadType.HIGH_SHELF
                else -> BiquadType.PEAKING
            }
            smartFilters[i].configure(type, f, sr, g, if (type == BiquadType.PEAKING) 1.2 else 0.707)
        }
    }

    private fun readSample(buf: ByteBuffer, offset: Int, encoding: Int): Float = when (encoding) {
        C.ENCODING_PCM_16BIT -> buf.getShort(offset) / 32768f
        C.ENCODING_PCM_24BIT -> {
            val b0 = buf.get(offset).toInt() and 0xFF
            val b1 = buf.get(offset + 1).toInt() and 0xFF
            val b2 = buf.get(offset + 2).toInt() // sign-extended
            ((b2 shl 16) or (b1 shl 8) or b0) / 8388608f
        }
        C.ENCODING_PCM_32BIT -> buf.getInt(offset) / 2147483648f
        C.ENCODING_PCM_FLOAT -> buf.getFloat(offset)
        else -> 0f
    }

    private fun writeSample(buf: ByteBuffer, sample: Float, encoding: Int) {
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val v = (sample * 32767f).toInt().coerceIn(-32768, 32767)
                buf.putShort(v.toShort())
            }
            C.ENCODING_PCM_24BIT -> {
                val v = (sample * 8388607f).toInt().coerceIn(-8388608, 8388607)
                buf.put((v and 0xFF).toByte())
                buf.put(((v shr 8) and 0xFF).toByte())
                buf.put(((v shr 16) and 0xFF).toByte())
            }
            C.ENCODING_PCM_32BIT -> {
                val v = (sample.toDouble() * 2147483647.0).toLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
                buf.putInt(v)
            }
            C.ENCODING_PCM_FLOAT -> buf.putFloat(sample)
        }
    }
}
