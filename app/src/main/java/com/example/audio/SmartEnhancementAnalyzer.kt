package com.example.audio

import com.example.model.AudioAnalysisTelemetry
import com.example.model.SmartAdjustmentNote
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class AcousticWindowMetrics(
    val refRmsDb: Float,
    val refPeakDb: Float,
    val refCrestDb: Float,
    val postRmsDb: Float,
    val postPeakDb: Float,
    val postCrestDb: Float,
    val subRatio: Float,
    val bassRatio: Float,
    val midRatio: Float,
    val harshRatio: Float,
    val trebleRatio: Float,
    val stereoBalanceDb: Float,
    val refClipCount: Int,
    val postClipCount: Int,
    val maxLimiterGrDb: Float,
    val dynamicRangeDb: Float
)

data class SmartEnhancementProfile(
    val bandFreqsHz: List<Float> = listOf(55f, 160f, 1000f, 3200f, 10000f),
    val bandGainsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val preampDb: Float = 0f,
    val stereoBalanceTrim: Float = 0f,
    val stereoWidthFactor: Float = 1f,
    val masteredOptimal: Boolean = true,
    val isActive: Boolean = false,
    val notes: List<SmartAdjustmentNote> = emptyList(),
    val revertedToNeutral: Boolean = false,
    val revertReason: String = "",
    val headline: String = "Neutral reference"
) {
    companion object {
        val NEUTRAL = SmartEnhancementProfile()
    }
}

/**
 * Conservative automatic audio analysis & closed-loop quality watchdog.
 *
 * Enforces all core fidelity rules:
 * - Always analyzes the untouched pre-DSP reference signal.
 * - Starts neutral; only adjusts when technically justified.
 * - Leaves well-mastered tracks untouched.
 * - Applies automatic negative preamp headroom to prevent boost clipping.
 * - Compares post-DSP output against the untouched reference and reverts to
 *   neutral if processing degrades quality (clipping, crest collapse, heavy limiting).
 */
class SmartEnhancementAnalyzer {
    private val subFilter = BiquadFilter(1)
    private val bassFilter = BiquadFilter(1)
    private val midFilter = BiquadFilter(1)
    private val harshFilter = BiquadFilter(1)
    private val trebleFilter = BiquadFilter(1)

    private var sampleRate = 48_000.0
    private var windowFrames = 0
    private val targetWindowFrames = 4096

    private var refSumSq = 0.0
    private var refPeak = 0f
    private var refSumSqL = 0.0
    private var refSumSqR = 0.0
    private var refClipCount = 0

    private var postSumSq = 0.0
    private var postPeak = 0f
    private var postClipCount = 0
    private var maxLimiterGrDb = 0f

    private var eSub = 0.0
    private var eBass = 0.0
    private var eMid = 0.0
    private var eHarsh = 0.0
    private var eTreble = 0.0

    // Long-term EMA smoothed ratios so Smart Enhance reacts musically, never pumping
    private var emaInitialized = false
    private var emaSub = 0.2f
    private var emaBass = 0.2f
    private var emaMid = 0.3f
    private var emaHarsh = 0.15f
    private var emaTreble = 0.15f
    private var emaBalance = 0f
    private var emaRmsDb = -18f
    private var emaCrestDb = 10f
    private var minObservedRmsDb = -10f
    private var maxObservedRmsDb = -40f
    private var warmupWindows = 0

    private var degradationStrikes = 0
    private var permanentlyRevertedForTrack = false
    private var revertReason = ""
    private var disabledBoostStage = false
    private var disabledWidthStage = false

    private val fft = CompactFft(256)
    private val fftRing = FloatArray(256)
    private var fftWriteIdx = 0
    private val fftBins = FloatArray(32)
    private val waveform = FloatArray(64)
    private var waveWriteIdx = 0
    private var waveStride = 0

    private var currentProfile = SmartEnhancementProfile.NEUTRAL

    init {
        configureFilters(48_000.0)
    }

    fun prepare(newSampleRate: Int) {
        if (newSampleRate > 0 && newSampleRate.toDouble() != sampleRate) {
            sampleRate = newSampleRate.toDouble()
            configureFilters(sampleRate)
        }
    }

    private fun configureFilters(sr: Double) {
        // Filter bank is evaluated every 2nd frame in recordFrame, so effective rate is sr / 2.
        val effSr = (sr * 0.5).coerceAtLeast(8_000.0)
        subFilter.configure(BiquadType.LOW_PASS, 90.0, effSr, 0.0, 0.707)
        bassFilter.configure(BiquadType.BAND_PASS, 165.0, effSr, 0.0, 1.0)
        midFilter.configure(BiquadType.BAND_PASS, 900.0, effSr, 0.0, 0.8)
        harshFilter.configure(BiquadType.BAND_PASS, 3500.0, effSr, 0.0, 1.4)
        trebleFilter.configure(BiquadType.HIGH_PASS, 6500.0, effSr, 0.0, 0.707)
    }

    fun resetForNewTrack() {
        subFilter.reset()
        bassFilter.reset()
        midFilter.reset()
        harshFilter.reset()
        trebleFilter.reset()
        resetWindowCounters()
        emaInitialized = false
        warmupWindows = 0
        minObservedRmsDb = -10f
        maxObservedRmsDb = -40f
        degradationStrikes = 0
        permanentlyRevertedForTrack = false
        revertReason = ""
        disabledBoostStage = false
        disabledWidthStage = false
        currentProfile = SmartEnhancementProfile.NEUTRAL
    }

    private fun resetWindowCounters() {
        windowFrames = 0
        refSumSq = 0.0
        refPeak = 0f
        refSumSqL = 0.0
        refSumSqR = 0.0
        refClipCount = 0
        postSumSq = 0.0
        postPeak = 0f
        postClipCount = 0
        maxLimiterGrDb = 0f
        eSub = 0.0
        eBass = 0.0
        eMid = 0.0
        eHarsh = 0.0
        eTreble = 0.0
    }

    fun recordFrame(
        refL: Float,
        refR: Float,
        postL: Float,
        postR: Float,
        limiterGrDb: Float,
        captureVisualizer: Boolean
    ): Boolean {
        val refMono = (refL + refR) * 0.5f
        val postMono = (postL + postR) * 0.5f

        refSumSq += refMono * refMono
        refSumSqL += refL * refL
        refSumSqR += refR * refR
        val rp = maxOf(abs(refL), abs(refR))
        if (rp > refPeak) refPeak = rp
        if (rp >= 0.992f) refClipCount++

        postSumSq += postMono * postMono
        val pp = maxOf(abs(postL), abs(postR))
        if (pp > postPeak) postPeak = pp
        if (pp >= 0.992f) postClipCount++
        if (limiterGrDb > maxLimiterGrDb) maxLimiterGrDb = limiterGrDb

        // Subsample filter bank every 2nd frame for low CPU on 2 GB devices
        if ((windowFrames and 1) == 0) {
            val d = refMono.toDouble()
            val s = subFilter.process(d, 0); eSub += s * s
            val b = bassFilter.process(d, 0); eBass += b * b
            val m = midFilter.process(d, 0); eMid += m * m
            val h = harshFilter.process(d, 0); eHarsh += h * h
            val t = trebleFilter.process(d, 0); eTreble += t * t
        }

        if (captureVisualizer) {
            fftRing[fftWriteIdx] = postMono
            if (++fftWriteIdx >= fftRing.size) fftWriteIdx = 0
            if (++waveStride >= 16) {
                waveStride = 0
                waveform[waveWriteIdx] = postMono.coerceIn(-1f, 1f)
                if (++waveWriteIdx >= waveform.size) waveWriteIdx = 0
            }
        }

        windowFrames++
        return windowFrames >= targetWindowFrames
    }

    fun finalizeWindow(
        smartModeEnabled: Boolean,
        autoRevertEnabled: Boolean,
        captureVisualizer: Boolean
    ): Pair<SmartEnhancementProfile, AudioAnalysisTelemetry> {
        val n = windowFrames.coerceAtLeast(1)
        val refRms = sqrt((refSumSq / n)).toFloat()
        val postRms = sqrt((postSumSq / n)).toFloat()
        val refRmsDb = linearToDb(refRms)
        val refPeakDb = linearToDb(refPeak)
        val postRmsDb = linearToDb(postRms)
        val postPeakDb = linearToDb(postPeak)
        val refCrest = (refPeakDb - refRmsDb).coerceIn(0f, 36f)
        val postCrest = (postPeakDb - postRmsDb).coerceIn(0f, 36f)

        val rmsL = sqrt(refSumSqL / n).toFloat()
        val rmsR = sqrt(refSumSqR / n).toFloat()
        val balDb = (20.0 * log10((rmsR.coerceAtLeast(1e-5f) / rmsL.coerceAtLeast(1e-5f)).toDouble()))
            .toFloat().coerceIn(-12f, 12f)

        val totalBand = (eSub + eBass + eMid + eHarsh + eTreble).coerceAtLeast(1e-12)
        val subR = (eSub / totalBand).toFloat()
        val bassR = (eBass / totalBand).toFloat()
        val midR = (eMid / totalBand).toFloat()
        val harshR = (eHarsh / totalBand).toFloat()
        val trebleR = (eTreble / totalBand).toFloat()

        val hasAudibleSignal = refRmsDb > -54f
        if (hasAudibleSignal) {
            if (refRmsDb < minObservedRmsDb) minObservedRmsDb = refRmsDb
            if (refRmsDb > maxObservedRmsDb) maxObservedRmsDb = refRmsDb
            warmupWindows++
            if (!emaInitialized) {
                emaSub = subR; emaBass = bassR; emaMid = midR
                emaHarsh = harshR; emaTreble = trebleR
                emaBalance = balDb; emaRmsDb = refRmsDb; emaCrestDb = refCrest
                emaInitialized = true
            } else {
                val a = 0.14f
                emaSub += (subR - emaSub) * a
                emaBass += (bassR - emaBass) * a
                emaMid += (midR - emaMid) * a
                emaHarsh += (harshR - emaHarsh) * a
                emaTreble += (trebleR - emaTreble) * a
                emaBalance += (balDb - emaBalance) * a
                emaRmsDb += (refRmsDb - emaRmsDb) * a
                emaCrestDb += (refCrest - emaCrestDb) * a
            }
        }

        val drDb = if (maxObservedRmsDb > minObservedRmsDb) {
            (maxObservedRmsDb - minObservedRmsDb).coerceIn(0f, 40f)
        } else 0f

        val metrics = AcousticWindowMetrics(
            refRmsDb = refRmsDb,
            refPeakDb = refPeakDb,
            refCrestDb = refCrest,
            postRmsDb = postRmsDb,
            postPeakDb = postPeakDb,
            postCrestDb = postCrest,
            subRatio = emaSub,
            bassRatio = emaBass,
            midRatio = emaMid,
            harshRatio = emaHarsh,
            trebleRatio = emaTreble,
            stereoBalanceDb = emaBalance,
            refClipCount = refClipCount,
            postClipCount = postClipCount,
            maxLimiterGrDb = maxLimiterGrDb,
            dynamicRangeDb = drDb
        )

        if (!smartModeEnabled) {
            currentProfile = SmartEnhancementProfile.NEUTRAL.copy(
                headline = if (hasAudibleSignal) "Analyzing neutral reference" else "Waiting for audio signal"
            )
        } else if (!hasAudibleSignal || warmupWindows < 4) {
            currentProfile = SmartEnhancementProfile.NEUTRAL.copy(
                headline = if (hasAudibleSignal) "Measuring track baseline…" else "Waiting for audio signal"
            )
        } else {
            // Closed-loop watchdog verifies processed output against untouched reference
            if (autoRevertEnabled && currentProfile.isActive && !permanentlyRevertedForTrack) {
                val clippingWorse = metrics.postClipCount > metrics.refClipCount + 4
                val crestCollapsed = metrics.refCrestDb >= 6.5f && (metrics.refCrestDb - metrics.postCrestDb) > 3.5f
                val heavyLimiting = metrics.maxLimiterGrDb > 3.2f
                if (clippingWorse || crestCollapsed || heavyLimiting) {
                    degradationStrikes++
                    val cause = when {
                        clippingWorse -> "increased clipping vs. original (${metrics.postClipCount} vs ${metrics.refClipCount} samples)"
                        crestCollapsed -> "reduced dynamic crest factor by ${String.format("%.1f", metrics.refCrestDb - metrics.postCrestDb)} dB"
                        else -> "heavy limiter engagement (${String.format("%.1f", metrics.maxLimiterGrDb)} dB GR)"
                    }
                    when (degradationStrikes) {
                        1 -> disabledBoostStage = true
                        2 -> disabledWidthStage = true
                        else -> {
                            permanentlyRevertedForTrack = true
                            revertReason = "Auto-reverted due to $cause"
                        }
                    }
                } else if (degradationStrikes > 0) {
                    degradationStrikes--
                }
            }

            currentProfile = if (permanentlyRevertedForTrack) {
                SmartEnhancementProfile.NEUTRAL.copy(
                    revertedToNeutral = true,
                    revertReason = revertReason,
                    headline = "Restored original neutral output"
                )
            } else {
                evaluateDecision(
                    subRatio = emaSub,
                    bassRatio = emaBass,
                    midRatio = emaMid,
                    harshRatio = emaHarsh,
                    trebleRatio = emaTreble,
                    stereoBalanceDb = emaBalance,
                    rmsDb = emaRmsDb,
                    crestDb = emaCrestDb,
                    refClipCount = metrics.refClipCount,
                    allowBoosts = !disabledBoostStage,
                    allowWidening = !disabledWidthStage
                )
            }
        }

        if (captureVisualizer && hasAudibleSignal) {
            fft.computeSpectrumBins(fftRing, fftBins)
        } else if (!hasAudibleSignal) {
            for (i in fftBins.indices) fftBins[i] *= 0.6f
        }

        val lowNorm = ((emaSub + emaBass) * 1.6f).coerceIn(0f, 1f)
        val midNorm = ((emaMid + emaHarsh * 0.5f) * 1.8f).coerceIn(0f, 1f)
        val highNorm = ((emaTreble + emaHarsh * 0.5f) * 2.2f).coerceIn(0f, 1f)
        val harshIdx = (emaHarsh / emaMid.coerceAtLeast(0.05f)).coerceIn(0f, 2f) / 2f
        val distRisk = ((metrics.postClipCount / 16f) + (metrics.maxLimiterGrDb / 8f)).coerceIn(0f, 1f)

        val telemetry = AudioAnalysisTelemetry(
            hasSignal = hasAudibleSignal,
            rmsDb = refRmsDb,
            peakDb = refPeakDb,
            crestFactorDb = refCrest,
            dynamicRangeDb = drDb,
            lowEnergy = lowNorm,
            midEnergy = midNorm,
            highEnergy = highNorm,
            stereoBalanceDb = emaBalance,
            harshnessIndex = harshIdx,
            clippingEvents = metrics.refClipCount,
            distortionRisk = distRisk,
            limiterGainReductionDb = maxLimiterGrDb,
            masteredOptimal = currentProfile.masteredOptimal,
            smartActive = currentProfile.isActive,
            revertedToNeutral = currentProfile.revertedToNeutral,
            revertReason = currentProfile.revertReason,
            activeAdjustments = currentProfile.notes,
            smartPreampDb = currentProfile.preampDb,
            smartBandGainsDb = currentProfile.bandGainsDb,
            smartBandFreqsHz = currentProfile.bandFreqsHz,
            statusHeadline = currentProfile.headline,
            fftMagnitudes = if (captureVisualizer) fftBins.copyOf() else FloatArray(32),
            waveformSamples = if (captureVisualizer) orderedWaveformCopy() else FloatArray(64)
        )

        resetWindowCounters()
        return currentProfile to telemetry
    }

    private fun orderedWaveformCopy(): FloatArray {
        val out = FloatArray(waveform.size)
        val split = waveform.size - waveWriteIdx
        waveform.copyInto(out, 0, waveWriteIdx, waveform.size)
        waveform.copyInto(out, split, 0, waveWriteIdx)
        return out
    }

    fun getCurrentProfile(): SmartEnhancementProfile = currentProfile

    companion object {
        /**
         * Pure, deterministic decision function for conservative Smart Enhancement.
         * Bands: [55 Hz sub-shelf, 160 Hz warmth/mud, 1000 Hz vocal body, 3200 Hz presence/harsh, 10000 Hz air].
         */
        fun evaluateDecision(
            subRatio: Float,
            bassRatio: Float,
            midRatio: Float,
            harshRatio: Float,
            trebleRatio: Float,
            stereoBalanceDb: Float,
            rmsDb: Float,
            crestDb: Float,
            refClipCount: Int,
            allowBoosts: Boolean = true,
            allowWidening: Boolean = true
        ): SmartEnhancementProfile {
            var g55 = 0f
            var g160 = 0f
            var g1000 = 0f
            var g3200 = 0f
            var g10000 = 0f
            var balanceTrim = 0f
            var widthFactor = 1f
            val notes = mutableListOf<SmartAdjustmentNote>()

            val alreadyClippedOrHot = refClipCount > 8 || crestDb < 5.5f

            // 1. Sub/bass deficiency (thin/older master)
            val lowTotal = subRatio + bassRatio
            if (allowBoosts && !alreadyClippedOrHot && lowTotal < 0.16f) {
                g55 = ((0.16f - lowTotal) * 14f).coerceIn(0.6f, 2.2f)
                notes += SmartAdjustmentNote("Low End", "+${fmt(g55)} dB @ 55 Hz", "Sub-bass energy is recessed")
            } else if (bassRatio > 0.42f) {
                g160 = -((bassRatio - 0.42f) * 9f).coerceIn(0.6f, 2.0f)
                notes += SmartAdjustmentNote("Mud Control", "${fmt(g160)} dB @ 160 Hz", "Upper-bass buildup detected")
            }

            // 2. Harsh upper-midrange (2–5.5 kHz) — cuts are always safe even on hot masters
            val harshRatioVsMid = harshRatio / midRatio.coerceAtLeast(0.08f)
            if (harshRatio > 0.24f && harshRatioVsMid > 0.85f) {
                g3200 = -((harshRatioVsMid - 0.85f) * 2.4f).coerceIn(0.6f, 2.5f)
                notes += SmartAdjustmentNote("De-Harsh", "${fmt(g3200)} dB @ 3.2 kHz", "Elevated sibilance / presence energy")
            } else if (allowBoosts && !alreadyClippedOrHot && midRatio < 0.20f) {
                g1000 = ((0.20f - midRatio) * 12f).coerceIn(0.5f, 1.5f)
                notes += SmartAdjustmentNote("Vocal Clarity", "+${fmt(g1000)} dB @ 1 kHz", "Midrange vocals sit recessed")
            }

            // 3. Treble air refinement (dull/muffled recordings)
            if (allowBoosts && !alreadyClippedOrHot && trebleRatio < 0.05f && harshRatio < 0.22f) {
                g10000 = ((0.05f - trebleRatio) * 36f).coerceIn(0.5f, 1.8f)
                notes += SmartAdjustmentNote("Treble Air", "+${fmt(g10000)} dB @ 10 kHz", "High-frequency roll-off detected")
            } else if (trebleRatio > 0.28f) {
                g10000 = -((trebleRatio - 0.28f) * 8f).coerceIn(0.5f, 1.8f)
                notes += SmartAdjustmentNote("Treble Trim", "${fmt(g10000)} dB @ 10 kHz", "Bright top-end smoothed")
            }

            // 4. Stereo L/R imbalance
            if (abs(stereoBalanceDb) > 1.8f) {
                val correctionDb = (-stereoBalanceDb * 0.5f).coerceIn(-2.5f, 2.5f)
                balanceTrim = (correctionDb / 12f).coerceIn(-0.22f, 0.22f)
                notes += SmartAdjustmentNote(
                    "Stereo Center",
                    "${if (correctionDb >= 0) "+" else ""}${fmt(correctionDb)} dB R",
                    "Compensating ${fmt(abs(stereoBalanceDb))} dB channel drift"
                )
            }

            // 5. Intelligent preamp headroom (always compensates positive boosts + hot clipping source)
            val gains = listOf(g55, g160, g1000, g3200, g10000)
            val maxPositive = gains.maxOrNull()?.coerceAtLeast(0f) ?: 0f
            var preamp = if (maxPositive > 0f) -(maxPositive + 0.4f) else 0f
            if (alreadyClippedOrHot) {
                val pad = -1.5f
                if (pad < preamp) preamp = pad
                if (notes.isEmpty()) {
                    notes += SmartAdjustmentNote("Headroom Pad", "${fmt(preamp)} dB", "Protecting loud / clipped master from inter-sample peaks")
                }
            } else if (allowWidening && crestDb >= 14f && rmsDb < -24f && notes.isEmpty()) {
                // Quiet, very dynamic classic recording: leave curve flat, very gentle +1.5 dB transparent gain
                preamp = 1.5f
                widthFactor = 1.0f
                notes += SmartAdjustmentNote("Level Lift", "+1.5 dB", "Quiet high-dynamic-range master")
            }

            val isActive = notes.isNotEmpty()
            val optimal = !isActive && !alreadyClippedOrHot
            val headline = when {
                optimal -> "Already well-balanced — untouched"
                isActive -> "${notes.size} conservative refinement${if (notes.size == 1) "" else "s"} active"
                else -> "Neutral reference preserved"
            }

            return SmartEnhancementProfile(
                bandGainsDb = gains,
                preampDb = preamp.coerceIn(-6f, 3f),
                stereoBalanceTrim = balanceTrim,
                stereoWidthFactor = widthFactor,
                masteredOptimal = optimal,
                isActive = isActive,
                notes = notes,
                headline = headline
            )
        }

        private fun fmt(v: Float): String = String.format("%.1f", v)
    }
}
