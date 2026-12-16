package com.example.audio

import com.example.model.EqBand
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class BiquadType {
    PEAKING,
    LOW_SHELF,
    HIGH_SHELF,
    LOW_PASS,
    HIGH_PASS,
    BAND_PASS
}

/**
 * 64-bit Direct Form II Transposed RBJ biquad filter supporting arbitrary channel counts.
 * Double precision prevents quantization noise and drift for sub-bass filters at high sample rates.
 */
class BiquadFilter(maxChannels: Int = 8) {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var isIdentity = true

    private val z1 = DoubleArray(maxChannels)
    private val z2 = DoubleArray(maxChannels)

    fun reset() {
        z1.fill(0.0)
        z2.fill(0.0)
    }

    fun configure(
        type: BiquadType,
        freqHz: Double,
        sampleRate: Double,
        gainDb: Double,
        q: Double = 1.41
    ) {
        if (sampleRate <= 0.0) {
            setIdentity()
            return
        }
        val safeFreq = freqHz.coerceIn(10.0, sampleRate * 0.45)
        val safeQ = q.coerceIn(0.2, 12.0)

        if ((type == BiquadType.PEAKING || type == BiquadType.LOW_SHELF || type == BiquadType.HIGH_SHELF) &&
            abs(gainDb) < 0.01
        ) {
            setIdentity()
            return
        }

        val w0 = 2.0 * PI * safeFreq / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * safeQ)
        val a = 10.0.pow(gainDb / 40.0)

        var rb0: Double
        var rb1: Double
        var rb2: Double
        var ra0: Double
        var ra1: Double
        var ra2: Double

        when (type) {
            BiquadType.PEAKING -> {
                rb0 = 1.0 + alpha * a
                rb1 = -2.0 * cosW0
                rb2 = 1.0 - alpha * a
                ra0 = 1.0 + alpha / a
                ra1 = -2.0 * cosW0
                ra2 = 1.0 - alpha / a
            }
            BiquadType.LOW_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                rb0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                rb1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                rb2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                ra0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                ra1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                ra2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            BiquadType.HIGH_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                rb0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                rb1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                rb2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                ra0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                ra1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                ra2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            BiquadType.LOW_PASS -> {
                rb0 = (1.0 - cosW0) / 2.0
                rb1 = 1.0 - cosW0
                rb2 = (1.0 - cosW0) / 2.0
                ra0 = 1.0 + alpha
                ra1 = -2.0 * cosW0
                ra2 = 1.0 - alpha
            }
            BiquadType.HIGH_PASS -> {
                rb0 = (1.0 + cosW0) / 2.0
                rb1 = -(1.0 + cosW0)
                rb2 = (1.0 + cosW0) / 2.0
                ra0 = 1.0 + alpha
                ra1 = -2.0 * cosW0
                ra2 = 1.0 - alpha
            }
            BiquadType.BAND_PASS -> {
                rb0 = alpha
                rb1 = 0.0
                rb2 = -alpha
                ra0 = 1.0 + alpha
                ra1 = -2.0 * cosW0
                ra2 = 1.0 - alpha
            }
        }

        if (abs(ra0) < 1e-12) {
            setIdentity()
            return
        }
        b0 = rb0 / ra0
        b1 = rb1 / ra0
        b2 = rb2 / ra0
        a1 = ra1 / ra0
        a2 = ra2 / ra0
        isIdentity = false
    }

    private fun setIdentity() {
        b0 = 1.0
        b1 = 0.0
        b2 = 0.0
        a1 = 0.0
        a2 = 0.0
        isIdentity = true
    }

    fun isBypassed(): Boolean = isIdentity

    fun process(sample: Double, channel: Int): Double {
        if (isIdentity || channel >= z1.size) return sample
        val out = b0 * sample + z1[channel]
        z1[channel] = b1 * sample - a1 * out + z2[channel]
        z2[channel] = b2 * sample - a2 * out
        return out
    }

    fun magnitudeDbAt(freqHz: Double, sampleRate: Double): Double {
        if (isIdentity || sampleRate <= 0.0) return 0.0
        val w = 2.0 * PI * freqHz.coerceIn(5.0, sampleRate * 0.49) / sampleRate
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cosW * cosW - sinW * sinW
        val sin2W = 2.0 * sinW * cosW

        val numRe = b0 + b1 * cosW + b2 * cos2W
        val numIm = -(b1 * sinW + b2 * sin2W)
        val denRe = 1.0 + a1 * cosW + a2 * cos2W
        val denIm = -(a1 * sinW + a2 * sin2W)

        val numMag2 = numRe * numRe + numIm * numIm
        val denMag2 = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-24)
        return 10.0 * log10((numMag2 / denMag2).coerceAtLeast(1e-12))
    }
}

object FrequencyResponseCalculator {
    /**
     * Evaluates the true cascaded magnitude response in dB across logarithmically spaced frequencies.
     */
    fun computeCurve(
        bands: List<EqBand>,
        sampleRate: Double = 48_000.0,
        pointCount: Int = 96,
        minFreqHz: Double = 20.0,
        maxFreqHz: Double = 20_000.0
    ): FloatArray {
        val result = FloatArray(pointCount)
        if (bands.isEmpty() || pointCount <= 0) return result
        val filters = bands.mapIndexed { idx, band ->
            BiquadFilter(1).apply {
                val type = when {
                    bands.size >= 3 && idx == 0 -> BiquadType.LOW_SHELF
                    bands.size >= 3 && idx == bands.lastIndex -> BiquadType.HIGH_SHELF
                    else -> BiquadType.PEAKING
                }
                val q = if (type == BiquadType.PEAKING) band.q.toDouble() else 0.707
                configure(type, band.frequencyHz.toDouble(), sampleRate, band.gainDb.toDouble(), q)
            }
        }
        val logMin = kotlin.math.ln(minFreqHz)
        val logMax = kotlin.math.ln(maxFreqHz)
        for (i in 0 until pointCount) {
            val t = if (pointCount == 1) 0.0 else i.toDouble() / (pointCount - 1)
            val freq = kotlin.math.exp(logMin + (logMax - logMin) * t)
            var sumDb = 0.0
            for (f in filters) {
                sumDb += f.magnitudeDbAt(freq, sampleRate)
            }
            result[i] = sumDb.toFloat()
        }
        return result
    }
}

/**
 * Zero-allocation-after-init lightweight 256-point Radix-2 Cooley-Tukey FFT for visualizers.
 */
class CompactFft(val size: Int = 256) {
    private val real = FloatArray(size)
    private val imag = FloatArray(size)
    private val window = FloatArray(size) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (size - 1)))).toFloat()
    }

    fun computeSpectrumBins(input: FloatArray, outBins: FloatArray) {
        val n = size
        val copyLen = minOf(input.size, n)
        for (i in 0 until copyLen) {
            real[i] = input[i] * window[i]
            imag[i] = 0f
        }
        for (i in copyLen until n) {
            real[i] = 0f
            imag[i] = 0f
        }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uRe = real[i + k]
                    val uIm = imag[i + k]
                    val vRe = real[i + k + half] * wRe - imag[i + k + half] * wIm
                    val vIm = real[i + k + half] * wIm + imag[i + k + half] * wRe
                    real[i + k] = uRe + vRe
                    imag[i + k] = uIm + vIm
                    real[i + k + half] = uRe - vRe
                    imag[i + k + half] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }

        val halfBins = n / 2
        val binCount = outBins.size
        for (b in 0 until binCount) {
            val t0 = b.toDouble() / binCount
            val t1 = (b + 1).toDouble() / binCount
            val start = (halfBins.toDouble().pow(t0)).toInt().coerceIn(1, halfBins - 1)
            val end = (halfBins.toDouble().pow(t1)).toInt().coerceIn(start, halfBins - 1)
            var peak = 0f
            for (k in start..end) {
                val mag = sqrt((real[k] * real[k] + imag[k] * imag[k]).toDouble()).toFloat() / (n * 0.25f)
                if (mag > peak) peak = mag
            }
            val dbNorm = ((20.0 * log10(peak.coerceAtLeast(1e-4f).toDouble()) + 54.0) / 54.0)
                .toFloat().coerceIn(0f, 1f)
            // Smooth rise/decay
            outBins[b] = if (dbNorm > outBins[b]) {
                outBins[b] * 0.35f + dbNorm * 0.65f
            } else {
                outBins[b] * 0.78f + dbNorm * 0.22f
            }
        }
    }
}

/**
 * Lightweight stereo Schroeder reverb (4 parallel damped comb filters + 2 series allpass per side).
 * Designed to stay fast and low-memory on 2 GB RAM devices.
 */
class LightweightStereoReverb {
    private class Comb(size: Int) {
        private val buf = FloatArray(size.coerceAtLeast(16))
        private var idx = 0
        private var filterStore = 0f
        fun reset() { buf.fill(0f); idx = 0; filterStore = 0f }
        fun process(input: Float, feedback: Float, damp: Float): Float {
            val out = buf[idx]
            filterStore = out * (1f - damp) + filterStore * damp
            buf[idx] = input + filterStore * feedback
            if (++idx >= buf.size) idx = 0
            return out
        }
    }

    private class Allpass(size: Int) {
        private val buf = FloatArray(size.coerceAtLeast(16))
        private var idx = 0
        fun reset() { buf.fill(0f); idx = 0 }
        fun process(input: Float): Float {
            val bufOut = buf[idx]
            val out = -input + bufOut
            buf[idx] = input + bufOut * 0.5f
            if (++idx >= buf.size) idx = 0
            return out
        }
    }

    private var currentSampleRate = 44100
    private var combsL = buildCombs(44100, 0)
    private var combsR = buildCombs(44100, 23)
    private var allL = buildAllpass(44100, 0)
    private var allR = buildAllpass(44100, 23)

    private fun buildCombs(sr: Int, spread: Int): Array<Comb> {
        val scale = sr / 44100.0
        val bases = intArrayOf(1116, 1277, 1422, 1617)
        return Array(bases.size) { i -> Comb(((bases[i] + spread) * scale).toInt()) }
    }

    private fun buildAllpass(sr: Int, spread: Int): Array<Allpass> {
        val scale = sr / 44100.0
        val bases = intArrayOf(556, 341)
        return Array(bases.size) { i -> Allpass(((bases[i] + spread) * scale).toInt()) }
    }

    fun prepare(sampleRate: Int) {
        if (sampleRate != currentSampleRate && sampleRate in 8000..192000) {
            currentSampleRate = sampleRate
            combsL = buildCombs(sampleRate, 0)
            combsR = buildCombs(sampleRate, 23)
            allL = buildAllpass(sampleRate, 0)
            allR = buildAllpass(sampleRate, 23)
        }
    }

    fun reset() {
        combsL.forEach { it.reset() }
        combsR.forEach { it.reset() }
        allL.forEach { it.reset() }
        allR.forEach { it.reset() }
    }

    fun processStereo(
        inL: Float,
        inR: Float,
        roomSize: Float,
        damping: Float,
        mix: Float,
        outPair: FloatArray
    ) {
        val mono = (inL + inR) * 0.015f
        val fb = (0.55f + roomSize * 0.34f).coerceIn(0.4f, 0.90f)
        val damp = (damping * 0.6f).coerceIn(0.05f, 0.7f)
        var accL = 0f
        var accR = 0f
        for (i in combsL.indices) {
            accL += combsL[i].process(mono, fb, damp)
            accR += combsR[i].process(mono, fb, damp)
        }
        for (i in allL.indices) {
            accL = allL[i].process(accL)
            accR = allR[i].process(accR)
        }
        val wet = mix.coerceIn(0f, 0.6f)
        val dry = 1f - wet * 0.45f
        outPair[0] = inL * dry + accL * wet
        outPair[1] = inR * dry + accR * wet
    }
}

fun dbToLinear(db: Float): Float = 10.0.pow(db / 20.0).toFloat()
fun linearToDb(linear: Float): Float = (20.0 * log10(linear.coerceAtLeast(1e-6f).toDouble())).toFloat()
