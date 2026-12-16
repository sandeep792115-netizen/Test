package com.example.model

enum class EnhancementMode(val label: String, val shortLabel: String, val description: String) {
    ORIGINAL(
        label = "Original",
        shortLabel = "Original",
        description = "Pure untouched neutral reference. DSP is bypassed so decoded PCM passes without modification."
    ),
    SMART_ENHANCE(
        label = "Smart Enhance",
        shortLabel = "Smart",
        description = "Analyzes the untouched signal and applies conservative, justified adjustments only. Automatically reverts if quality drops."
    ),
    CUSTOM(
        label = "Custom",
        shortLabel = "Custom",
        description = "Full user-defined parametric EQ, bass sculpting, stereo, dynamics, and safety limiter."
    )
}

enum class EqBandCount(val count: Int, val label: String) {
    FIVE(5, "5-Band"),
    TEN(10, "10-Band"),
    FIFTEEN(15, "15-Band"),
    CUSTOM(10, "Custom")
}

enum class EqRangeOption(val maxDb: Float, val label: String) {
    SIX(6f, "±6 dB"),
    TWELVE(12f, "±12 dB"),
    FIFTEEN(15f, "±15 dB")
}

data class EqBand(
    val frequencyHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 1.41f
) {
    val shortFreqLabel: String
        get() = when {
            frequencyHz >= 1000f -> {
                val khz = frequencyHz / 1000f
                if (khz % 1f == 0f) "${khz.toInt()}k" else String.format("%.1fk", khz)
            }
            else -> "${frequencyHz.toInt()}"
        }
}

enum class ReverbRoomPreset(val label: String, val roomSize: Float, val damping: Float) {
    NONE("Off", 0f, 0.5f),
    SMALL_ROOM("Small Room", 0.35f, 0.65f),
    STUDIO_BOOTH("Studio", 0.48f, 0.55f),
    MEDIUM_HALL("Hall", 0.68f, 0.45f),
    LARGE_HALL("Concert", 0.82f, 0.35f),
    PLATE("Plate", 0.62f, 0.25f)
}

data class AudioEffectsState(
    val bassBoostEnabled: Boolean = false,
    val bassBoost: Float = 0f,          // 0..1
    val deepBassEnabled: Boolean = false,
    val deepBass: Float = 0f,           // 0..1 (70 Hz shelf)
    val subBassEnabled: Boolean = false,
    val subBass: Float = 0f,            // 0..1 (42 Hz peak)
    val midBassEnabled: Boolean = false,
    val midBass: Float = 0f,            // -1..1 (140 Hz peak)
    val trebleEnabled: Boolean = false,
    val treble: Float = 0f,             // 0..1 (10 kHz shelf)
    val vocalEnabled: Boolean = false,
    val vocal: Float = 0f,              // 0..1 (2.4 kHz presence)
    val stereoWideningEnabled: Boolean = false,
    val stereoWidening: Float = 0.5f,   // 0..1 (0.5 = neutral, 0 = mono, 1 = wide)
    val virtualizerEnabled: Boolean = false,
    val virtualizer: Float = 0f,        // 0..1 subtle crossfeed / spatial cue
    val spatialAudioEnabled: Boolean = false,
    val reverbPreset: ReverbRoomPreset = ReverbRoomPreset.NONE,
    val reverbMix: Float = 0f,          // 0..0.6
    val compressorEnabled: Boolean = false,
    val compressorAmount: Float = 0f,   // 0..1
    val loudnessEnabled: Boolean = false,
    val loudnessGainDb: Float = 0f,     // 0..8 dB (protected by limiter)
    val channelBalance: Float = 0f,     // -1 (L) .. +1 (R)
    val preampDb: Float = 0f,           // -12 .. +12 dB
    val replayGainEnabled: Boolean = false,
    val replayGainPreampDb: Float = 0f, // -6 .. +6 dB
    val volumeNormalizationEnabled: Boolean = false,
    val limiterEnabled: Boolean = true
) {
    fun hasAnyActiveModification(): Boolean {
        return (bassBoostEnabled && bassBoost > 0.01f) ||
            (deepBassEnabled && deepBass > 0.01f) ||
            (subBassEnabled && subBass > 0.01f) ||
            (midBassEnabled && kotlin.math.abs(midBass) > 0.01f) ||
            (trebleEnabled && treble > 0.01f) ||
            (vocalEnabled && vocal > 0.01f) ||
            (stereoWideningEnabled && kotlin.math.abs(stereoWidening - 0.5f) > 0.02f) ||
            (virtualizerEnabled && virtualizer > 0.01f) ||
            (reverbPreset != ReverbRoomPreset.NONE && reverbMix > 0.01f) ||
            (compressorEnabled && compressorAmount > 0.01f) ||
            (loudnessEnabled && loudnessGainDb > 0.05f) ||
            kotlin.math.abs(channelBalance) > 0.01f ||
            kotlin.math.abs(preampDb) > 0.05f ||
            replayGainEnabled ||
            volumeNormalizationEnabled
    }
}

data class EqPreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean,
    val bandCount: EqBandCount,
    val frequenciesHz: List<Float>,
    val gainsDb: List<Float>,
    val preampDb: Float = 0f
)

data class DspConfig(
    val mode: EnhancementMode = EnhancementMode.ORIGINAL,
    val instantBypassToOriginal: Boolean = false,
    val eqEnabled: Boolean = true,
    val bandCount: EqBandCount = EqBandCount.TEN,
    val eqRange: EqRangeOption = EqRangeOption.TWELVE,
    val bands: List<EqBand> = EqPresets.defaultBands(EqBandCount.TEN),
    val activePresetId: String = "flat",
    val activePresetName: String = "Flat",
    val effects: AudioEffectsState = AudioEffectsState(),
    val trackReplayGainDb: Float = 0f,
    val autoRevertOnDegradation: Boolean = true,
    val visualizerActive: Boolean = false
)

data class SmartAdjustmentNote(
    val stage: String,
    val deltaLabel: String,
    val reason: String
)

data class AudioAnalysisTelemetry(
    val hasSignal: Boolean = false,
    val rmsDb: Float = -60f,
    val peakDb: Float = -60f,
    val crestFactorDb: Float = 0f,
    val dynamicRangeDb: Float = 0f,
    val lowEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val highEnergy: Float = 0f,
    val stereoBalanceDb: Float = 0f,
    val harshnessIndex: Float = 0f,
    val clippingEvents: Int = 0,
    val distortionRisk: Float = 0f,
    val limiterGainReductionDb: Float = 0f,
    val masteredOptimal: Boolean = true,
    val smartActive: Boolean = false,
    val revertedToNeutral: Boolean = false,
    val revertReason: String = "",
    val activeAdjustments: List<SmartAdjustmentNote> = emptyList(),
    val smartPreampDb: Float = 0f,
    val smartBandGainsDb: List<Float> = emptyList(),
    val smartBandFreqsHz: List<Float> = emptyList(),
    val statusHeadline: String = "Waiting for audio signal",
    val fftMagnitudes: FloatArray = FloatArray(32),
    val waveformSamples: FloatArray = FloatArray(64)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioAnalysisTelemetry) return false
        return hasSignal == other.hasSignal &&
            rmsDb == other.rmsDb &&
            peakDb == other.peakDb &&
            limiterGainReductionDb == other.limiterGainReductionDb &&
            smartActive == other.smartActive &&
            revertedToNeutral == other.revertedToNeutral &&
            statusHeadline == other.statusHeadline &&
            fftMagnitudes.contentEquals(other.fftMagnitudes) &&
            waveformSamples.contentEquals(other.waveformSamples)
    }

    override fun hashCode(): Int {
        var result = hasSignal.hashCode()
        result = 31 * result + rmsDb.hashCode()
        result = 31 * result + peakDb.hashCode()
        result = 31 * result + smartActive.hashCode()
        result = 31 * result + revertedToNeutral.hashCode()
        result = 31 * result + fftMagnitudes.contentHashCode()
        return result
    }
}

object EqPresets {
    val freq5 = listOf(60f, 230f, 910f, 3600f, 14000f)
    val freq10 = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
    val freq15 = listOf(
        25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f,
        1000f, 1600f, 2500f, 4000f, 6300f, 10000f, 16000f
    )

    fun frequenciesFor(count: EqBandCount): List<Float> = when (count) {
        EqBandCount.FIVE -> freq5
        EqBandCount.TEN -> freq10
        EqBandCount.FIFTEEN -> freq15
        EqBandCount.CUSTOM -> freq10
    }

    fun defaultBands(count: EqBandCount): List<EqBand> =
        frequenciesFor(count).map { EqBand(it, 0f, if (count == EqBandCount.FIFTEEN) 1.8f else 1.41f) }

    fun resampleGains(
        srcFreqs: List<Float>,
        srcGains: List<Float>,
        dstFreqs: List<Float>
    ): List<Float> {
        if (srcFreqs.isEmpty() || srcGains.isEmpty()) return List(dstFreqs.size) { 0f }
        return dstFreqs.map { f ->
            val logF = kotlin.math.ln(f.coerceAtLeast(10f))
            val firstLog = kotlin.math.ln(srcFreqs.first().coerceAtLeast(10f))
            val lastLog = kotlin.math.ln(srcFreqs.last().coerceAtLeast(10f))
            when {
                logF <= firstLog -> srcGains.first()
                logF >= lastLog -> srcGains.last()
                else -> {
                    var idx = 0
                    while (idx < srcFreqs.lastIndex - 1 && srcFreqs[idx + 1] < f) idx++
                    val l0 = kotlin.math.ln(srcFreqs[idx].coerceAtLeast(10f))
                    val l1 = kotlin.math.ln(srcFreqs[idx + 1].coerceAtLeast(10f))
                    val t = if (l1 > l0) (logF - l0) / (l1 - l0) else 0f
                    srcGains[idx] + (srcGains[idx + 1] - srcGains[idx]) * t
                }
            }
        }
    }

    private fun p10(id: String, name: String, gains: List<Float>, preamp: Float = 0f): EqPreset {
        val autoPreamp = if (preamp == 0f) {
            val maxPos = gains.maxOrNull()?.coerceAtLeast(0f) ?: 0f
            if (maxPos > 3f) -(maxPos - 2f) else 0f
        } else preamp
        return EqPreset(id, name, true, EqBandCount.TEN, freq10, gains, autoPreamp)
    }

    val builtIn: List<EqPreset> = listOf(
        p10("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        p10("normal", "Normal", listOf(0.5f, 1.0f, 0.5f, 0f, 0f, 0f, 0.5f, 1.0f, 0.8f, 0.4f)),
        p10("bass_boost", "Bass Boost", listOf(4.5f, 5.0f, 3.8f, 1.8f, 0.5f, 0f, 0f, 0.3f, 0.5f, 0.4f)),
        p10("deep_bass", "Deep Bass", listOf(6.0f, 5.5f, 3.0f, 1.0f, 0f, 0f, 0f, 0.5f, 1.0f, 0.8f)),
        p10("heavy_bass", "Heavy Bass", listOf(7.5f, 7.0f, 5.2f, 2.5f, 0f, -0.5f, 0f, 0.8f, 1.2f, 1.0f)),
        p10("extra_bass", "Extra Bass", listOf(8.5f, 8.0f, 6.0f, 3.0f, 0.5f, -0.5f, 0.5f, 1.2f, 1.6f, 1.2f)),
        p10("rock", "Rock", listOf(3.5f, 3.0f, 2.0f, 0.5f, -1.0f, -0.5f, 1.5f, 3.2f, 4.0f, 3.5f)),
        p10("pop", "Pop", listOf(-0.8f, 1.2f, 2.8f, 2.5f, 1.0f, -0.4f, -0.8f, 1.2f, 2.2f, 2.6f)),
        p10("classical", "Classical", listOf(2.5f, 2.0f, 1.2f, 0.5f, -0.5f, -0.5f, 0f, 1.8f, 2.8f, 3.2f)),
        p10("jazz", "Jazz", listOf(2.2f, 1.8f, 1.0f, 1.5f, -0.8f, -0.8f, 0.5f, 1.6f, 2.4f, 2.0f)),
        p10("hip_hop", "Hip-Hop", listOf(5.0f, 4.5f, 2.0f, 2.2f, -0.8f, -0.5f, 1.2f, 0.5f, 2.0f, 2.5f)),
        p10("edm", "EDM", listOf(5.5f, 4.8f, 2.5f, 0f, -1.5f, 0.5f, 2.0f, 3.2f, 4.2f, 4.0f)),
        p10("dance", "Dance", listOf(4.2f, 5.0f, 3.2f, 0f, 1.2f, 2.2f, 2.8f, 2.0f, 1.5f, 1.0f)),
        p10("acoustic", "Acoustic", listOf(2.5f, 2.0f, 1.5f, 0.8f, 1.2f, 1.0f, 1.8f, 2.4f, 2.2f, 1.5f)),
        p10("vocal", "Vocal", listOf(-2.0f, -1.5f, -0.5f, 1.0f, 2.8f, 3.6f, 3.0f, 1.6f, 0.4f, -0.5f)),
        p10("podcast", "Podcast", listOf(-4.5f, -3.5f, -1.5f, 0.8f, 2.5f, 3.8f, 3.4f, 2.0f, -0.5f, -2.0f)),
        p10("treble_boost", "Treble Boost", listOf(0f, 0f, 0f, 0f, 0.2f, 1.0f, 2.4f, 4.0f, 5.0f, 5.5f)),
        p10("loudness", "Loudness", listOf(4.5f, 3.5f, 1.2f, 0f, -1.2f, 0f, -0.5f, 2.2f, 3.8f, 3.2f)),
        p10("cinema", "Cinema", listOf(4.0f, 3.2f, 1.5f, 0.5f, 0.8f, 2.0f, 2.4f, 1.8f, 2.6f, 3.0f)),
        p10("gaming", "Gaming", listOf(3.0f, 2.0f, 0.5f, -1.0f, 0.5f, 1.8f, 3.2f, 4.0f, 3.0f, 1.8f))
    )

    fun bandsForPreset(preset: EqPreset, targetCount: EqBandCount, customFreqs: List<Float>? = null): List<EqBand> {
        val dstFreqs = if (targetCount == EqBandCount.CUSTOM && !customFreqs.isNullOrEmpty()) {
            customFreqs
        } else {
            frequenciesFor(targetCount)
        }
        val resampled = resampleGains(preset.frequenciesHz, preset.gainsDb, dstFreqs)
        val q = if (dstFreqs.size >= 15) 1.8f else 1.41f
        return dstFreqs.zip(resampled) { f, g -> EqBand(f, g, q) }
    }
}
