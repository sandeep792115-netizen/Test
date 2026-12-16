package com.example

import com.example.audio.BiquadFilter
import com.example.audio.BiquadType
import com.example.audio.CompactFft
import com.example.audio.FrequencyResponseCalculator
import com.example.audio.SleepTimerManager
import com.example.audio.SmartEnhancementAnalyzer
import com.example.data.library.LrcParser
import com.example.data.library.M3uCodec
import com.example.data.library.SubtitleParser
import com.example.data.repository.AuralisRepository
import com.example.model.AudioTrack
import com.example.model.EqBandCount
import com.example.model.EqPresets
import com.example.model.FormatClassifier
import com.example.model.SmartPlaylistType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DspAndCodecUnitTest {

    @Test
    fun `biquad is identity when gain is zero`() {
        val filter = BiquadFilter(maxChannels = 2)
        filter.configure(BiquadType.PEAKING, 1000.0, 48_000.0, 0.0, 1.41)
        assertTrue(filter.isBypassed())
        assertEquals(0.42, filter.process(0.42, 0), 1e-12)
        assertEquals(0.0, filter.magnitudeDbAt(1000.0, 48_000.0), 1e-9)
    }

    @Test
    fun `biquad peaking boost cut and shelves match expected response`() {
        val peak = BiquadFilter(1)
        peak.configure(BiquadType.PEAKING, 1000.0, 48_000.0, 6.0, 1.41)
        assertEquals(6.0, peak.magnitudeDbAt(1000.0, 48_000.0), 0.05)
        assertTrue(abs(peak.magnitudeDbAt(100.0, 48_000.0)) < 0.8)

        peak.configure(BiquadType.PEAKING, 2500.0, 48_000.0, -9.0, 2.0)
        assertEquals(-9.0, peak.magnitudeDbAt(2500.0, 48_000.0), 0.05)

        val lowShelf = BiquadFilter(1)
        lowShelf.configure(BiquadType.LOW_SHELF, 120.0, 48_000.0, 6.0, 0.707)
        assertEquals(6.0, lowShelf.magnitudeDbAt(20.0, 48_000.0), 0.25)
        assertTrue(abs(lowShelf.magnitudeDbAt(12_000.0, 48_000.0)) < 0.1)

        val highShelf = BiquadFilter(1)
        highShelf.configure(BiquadType.HIGH_SHELF, 6_000.0, 48_000.0, -6.0, 0.707)
        assertTrue(highShelf.magnitudeDbAt(18_000.0, 48_000.0) < -5.2)
        assertTrue(abs(highShelf.magnitudeDbAt(100.0, 48_000.0)) < 0.1)
    }

    @Test
    fun `frequency response calculator computes flat and peaked curves`() {
        val flat = EqPresets.defaultBands(EqBandCount.TEN)
        val flatCurve = FrequencyResponseCalculator.computeCurve(flat, pointCount = 96)
        assertEquals(96, flatCurve.size)
        assertTrue(flatCurve.all { abs(it) < 0.001f })

        val boosted = flat.map { if (it.frequencyHz == 1000f) it.copy(gainDb = 8f) else it }
        val curve = FrequencyResponseCalculator.computeCurve(boosted, pointCount = 96)
        val maxDb = curve.maxOrNull() ?: 0f
        assertEquals(8.0f, maxDb, 0.25f)
        val peakIdx = curve.indices.maxByOrNull { curve[it] } ?: -1
        assertTrue("Expected 1 kHz peak near log center, got $peakIdx", peakIdx in 48..58)
    }

    @Test
    fun `compact fft locates dominant sine frequency bin`() {
        val n = 256
        val targetBin = 16
        val signal = FloatArray(n) { i -> sin(2.0 * PI * targetBin * i / n).toFloat() }
        val fft = CompactFft(n)
        val bins = FloatArray(32)
        repeat(4) { fft.computeSpectrumBins(signal, bins) }
        val peakIdx = bins.indices.maxByOrNull { bins[it] } ?: -1
        assertTrue("Expected peak near bin 18, got $peakIdx", peakIdx in 16..20)
        assertTrue("Expected strong peak magnitude, got ${bins[peakIdx]}", bins[peakIdx] > 0.7f)
        assertTrue("Expected low distant bin energy, got ${bins[2]}", bins[2] < 0.25f)
    }

    @Test
    fun `eq presets provide 20 built ins and log resample accurately`() {
        assertEquals(20, EqPresets.builtIn.size)
        assertEquals(20, EqPresets.builtIn.map { it.id }.toSet().size)
        assertTrue(EqPresets.builtIn.all { it.gainsDb.size == 10 && it.frequenciesHz.size == 10 })

        val extraBass = EqPresets.builtIn.first { it.id == "extra_bass" }
        assertTrue("Strong boost preset should apply negative auto-preamp", extraBass.preampDb < 0f)
        assertEquals(5, EqPresets.bandsForPreset(extraBass, EqBandCount.FIVE).size)
        assertEquals(15, EqPresets.bandsForPreset(extraBass, EqBandCount.FIFTEEN).size)
        val customFreqs = listOf(40f, 120f, 350f, 1000f, 3000f, 8000f, 15000f)
        assertEquals(7, EqPresets.bandsForPreset(extraBass, EqBandCount.CUSTOM, customFreqs).size)

        val resampled = EqPresets.resampleGains(
            srcFreqs = listOf(100f, 10_000f),
            srcGains = listOf(0f, 10f),
            dstFreqs = listOf(50f, 100f, 1_000f, 10_000f, 20_000f)
        )
        assertEquals(0f, resampled[0], 0.01f)
        assertEquals(0f, resampled[1], 0.01f)
        assertEquals(5f, resampled[2], 0.05f)
        assertEquals(10f, resampled[3], 0.01f)
        assertEquals(10f, resampled[4], 0.01f)
    }

    @Test
    fun `smart enhancement leaves well mastered balanced track untouched`() {
        val profile = SmartEnhancementAnalyzer.evaluateDecision(
            subRatio = 0.14f,
            bassRatio = 0.20f,
            midRatio = 0.34f,
            harshRatio = 0.16f,
            trebleRatio = 0.16f,
            stereoBalanceDb = 0.2f,
            rmsDb = -14f,
            crestDb = 10f,
            refClipCount = 0
        )
        assertTrue(profile.masteredOptimal)
        assertFalse(profile.isActive)
        assertTrue(profile.notes.isEmpty())
        assertTrue(profile.bandGainsDb.all { it == 0f })
        assertEquals(0f, profile.preampDb, 0.001f)
    }

    @Test
    fun `smart enhancement handles recessed bass harsh mids imbalance and hot masters`() {
        // Bass-deficient track
        val thin = SmartEnhancementAnalyzer.evaluateDecision(
            subRatio = 0.02f, bassRatio = 0.06f, midRatio = 0.42f,
            harshRatio = 0.18f, trebleRatio = 0.14f, stereoBalanceDb = 0f,
            rmsDb = -16f, crestDb = 10f, refClipCount = 0
        )
        assertTrue(thin.isActive)
        assertFalse(thin.masteredOptimal)
        assertTrue(thin.bandGainsDb[0] in 0.6f..2.2f)
        assertTrue(thin.preampDb < -thin.bandGainsDb[0])

        // Harsh upper midrange
        val harsh = SmartEnhancementAnalyzer.evaluateDecision(
            subRatio = 0.15f, bassRatio = 0.18f, midRatio = 0.22f,
            harshRatio = 0.32f, trebleRatio = 0.13f, stereoBalanceDb = 0f,
            rmsDb = -15f, crestDb = 9f, refClipCount = 0
        )
        assertTrue(harsh.isActive)
        assertTrue(harsh.bandGainsDb[3] in -2.5f..-0.6f)

        // Stereo drift (right louder than left -> negative trim)
        val drifted = SmartEnhancementAnalyzer.evaluateDecision(
            subRatio = 0.14f, bassRatio = 0.20f, midRatio = 0.34f,
            harshRatio = 0.16f, trebleRatio = 0.16f, stereoBalanceDb = 4.0f,
            rmsDb = -14f, crestDb = 10f, refClipCount = 0
        )
        assertTrue(drifted.isActive)
        assertTrue(drifted.stereoBalanceTrim < 0f)

        // Hot / clipped master: must apply headroom pad and refuse positive boosts
        val clipped = SmartEnhancementAnalyzer.evaluateDecision(
            subRatio = 0.01f, bassRatio = 0.02f, midRatio = 0.10f,
            harshRatio = 0.05f, trebleRatio = 0.01f, stereoBalanceDb = 0f,
            rmsDb = -6f, crestDb = 4.0f, refClipCount = 20
        )
        assertTrue(clipped.bandGainsDb.all { it <= 0f })
        assertTrue(clipped.preampDb <= -1.5f)
    }

    @Test
    fun `smart enhancement watchdog reverts to neutral after sustained degradation`() {
        val analyzer = SmartEnhancementAnalyzer()
        analyzer.prepare(48_000)

        fun runWindow(degraded: Boolean) = run {
            var ready = false
            for (i in 0 until 4096) {
                val tone = (sin(2.0 * PI * 440.0 * i / 48_000.0) * 0.45).toFloat()
                val refL = tone * 0.2f // Strong stereo imbalance keeps Stereo Center stage active
                val refR = tone
                val postL = if (degraded) 0.999f else refL
                val postR = if (degraded) 0.999f else refR
                val gr = if (degraded) 5.0f else 0f
                ready = analyzer.recordFrame(refL, refR, postL, postR, gr, captureVisualizer = false)
            }
            assertTrue(ready)
            analyzer.finalizeWindow(
                smartModeEnabled = true,
                autoRevertEnabled = true,
                captureVisualizer = false
            ).first
        }

        // Warmup windows 1..3 remain neutral
        repeat(3) {
            val p = runWindow(degraded = false)
            assertFalse(p.isActive)
            assertFalse(p.revertedToNeutral)
        }

        // Window 4 activates conservative correction
        val active = runWindow(degraded = false)
        assertTrue(active.isActive)
        assertFalse(active.revertedToNeutral)

        // Three consecutive degrading windows trigger strike 1 (boost off), strike 2 (width off), strike 3 (full revert)
        runWindow(degraded = true)
        runWindow(degraded = true)
        val reverted = runWindow(degraded = true)
        assertTrue(reverted.revertedToNeutral)
        assertFalse(reverted.isActive)
        assertTrue(reverted.bandGainsDb.all { it == 0f })
        assertTrue(reverted.revertReason.isNotBlank())

        // Remains reverted for the rest of the track until resetForNewTrack()
        assertTrue(runWindow(degraded = false).revertedToNeutral)
        analyzer.resetForNewTrack()
        assertFalse(analyzer.getCurrentProfile().revertedToNeutral)
    }

    @Test
    fun `lrc parser parses offset multi timestamps sorting binary search and export`() {
        val raw = """
            [ar:Test Artist]
            [offset:500]
            [00:10.00]Second line
            [00:02.50][00:20.25]Hook line
        """.trimIndent()
        val parsed = LrcParser.parse("track_1", raw)
        assertTrue(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(3_000L, parsed.lines[0].timeMs)
        assertEquals("Hook line", parsed.lines[0].text)
        assertEquals(10_500L, parsed.lines[1].timeMs)
        assertEquals(20_750L, parsed.lines[2].timeMs)

        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, 1_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 3_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 10_499L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.lines, 10_500L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.lines, 99_000L))

        val exported = LrcParser.exportLrc(parsed.lines)
        assertTrue(exported.startsWith("[00:03.00]Hook line"))

        val plain = LrcParser.parse("track_2", "Line one\n\nLine two")
        assertFalse(plain.isSynced)
        assertEquals(2, plain.lines.size)
    }

    @Test
    fun `subtitle parser parses srt and vtt strips tags and applies sync offset`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,000
            <i>Hello</i> {\an8}World

            2
            00:00:04,500 --> 00:00:06,000
            Second cue
        """.trimIndent()
        val cues = SubtitleParser.parse(srt)
        assertEquals(2, cues.size)
        assertEquals("Hello World", cues[0].text)
        assertTrue(cues[0].text.contains("Hello") && cues[0].text.contains("World"))
        assertFalse(cues[0].text.contains("<i>"))
        assertEquals(cues[0].text, SubtitleParser.activeCueAt(cues, 1_500L, 0L))
        // Positive offset delays subtitle by 1000ms (query = 1500 - 1000 = 500 -> before cue start)
        assertEquals("", SubtitleParser.activeCueAt(cues, 1_500L, 1_000L))
        // Negative offset advances subtitle by 500ms (query = 500 - (-500) = 1000 -> inside cue)
        assertEquals(cues[0].text, SubtitleParser.activeCueAt(cues, 500L, -500L))

        val vtt = """
            WEBVTT

            00:05.000 --> 00:07.500 align:center
            WebVTT line
        """.trimIndent()
        val vttCues = SubtitleParser.parse(vtt)
        assertEquals(1, vttCues.size)
        assertEquals("WebVTT line", SubtitleParser.activeCueAt(vttCues, 6_000L, 0L))
    }

    @Test
    fun `m3u codec exports and imports by uri filename and title stem`() {
        val library = listOf(
            sampleTrack("1", uri = "content://media/1", title = "Nocturne", fileName = "01_nocturne.flac", durationMs = 200_000L),
            sampleTrack("2", uri = "content://media/2", title = "Drift", fileName = "drift_master.wav", durationMs = 180_000L),
            sampleTrack("3", uri = "content://media/3", title = "Solaris", fileName = "other.mp3", durationMs = 240_000L)
        )
        val exported = M3uCodec.export("Late Night", library.take(2))
        assertTrue(exported.contains("#EXTM3U"))
        assertTrue(exported.contains("#PLAYLIST:Late Night"))
        assertTrue(exported.contains("#EXTINF:200,"))

        val incoming = """
            #EXTM3U
            #PLAYLIST:Late Night
            content://media/1
            C:\Music\drift_master.wav
            /storage/emulated/0/Music/Solaris.m4a
            /storage/emulated/0/Music/missing_song.mp3
        """.trimIndent()
        val imported = M3uCodec.import(incoming, "Fallback", library)
        assertEquals("Late Night", imported.suggestedName)
        assertEquals(listOf("1", "2", "3"), imported.matchedTrackIds)
        assertEquals(1, imported.unmatchedCount)
    }

    @Test
    fun `repository computes smart playlists listening stats and format classification`() {
        val now = TimeUnit.DAYS.toMillis(100)
        val twentyDaysAgo = now - TimeUnit.DAYS.toMillis(20)
        val oneDayAgo = now - TimeUnit.DAYS.toMillis(1)
        val tracks = listOf(
            sampleTrack("a", artist = "Nora", genre = "Ambient", isFavorite = true, playCount = 12, lastPlayedAt = oneDayAgo, totalListenMs = 600_000L, isLossless = true, sampleRate = 96_000, bitDepth = 24, dateAdded = 30),
            sampleTrack("b", artist = "Nora", genre = "Ambient", isFavorite = false, playCount = 0, lastPlayedAt = 0L, isLossless = true, sampleRate = 44_100, bitDepth = 16, dateAdded = 20),
            sampleTrack("c", artist = "Kael", genre = "Jazz", isFavorite = true, playCount = 4, lastPlayedAt = twentyDaysAgo, totalListenMs = 200_000L, isLossless = false, dateAdded = 10),
            sampleTrack("d", artist = "Other", genre = "Metal", isFavorite = false, playCount = 0, lastPlayedAt = 0L, isLossless = false, sampleRate = 96_000, dateAdded = 40)
        )

        assertTrue(tracks[0].isHiRes)
        assertFalse(tracks[1].isHiRes)
        assertFalse(tracks[3].isHiRes) // Lossy is never hi-res lossless
        assertTrue(FormatClassifier.isLossless("audio/flac", "song.flac"))
        assertTrue(FormatClassifier.isLossless("", "master.alac"))
        assertFalse(FormatClassifier.isLossless("audio/mpeg", "song.mp3"))

        val smart = AuralisRepository.computeSmartPlaylists(tracks, nowMs = now)
        assertEquals(5, smart.size)
        val forgotten = smart.first { it.smartType == SmartPlaylistType.FORGOTTEN_FAVORITES }
        assertEquals(listOf("c"), forgotten.trackIds)
        val mostPlayed = smart.first { it.smartType == SmartPlaylistType.MOST_PLAYED }
        assertEquals(listOf("a", "c"), mostPlayed.trackIds)

        val stats = AuralisRepository.computeListeningStats(tracks, nowMs = now)
        assertEquals(800_000L, stats.totalListenMs)
        assertEquals(16, stats.totalPlays)
        assertEquals(2, stats.losslessTracks)
        assertEquals(1, stats.hiResTracks)
        assertEquals(2, stats.favoriteTracks)
        assertEquals("Nora" to 12, stats.topArtists.first())
        assertEquals("b", stats.recommendations.first().id)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `sleep timer handles end of track end of queue fade out and cancel`() = runTest {
        val volumes = mutableListOf<Float>()
        var elapsed = 0
        val timer = SleepTimerManager(this, { volumes.add(it) }, { elapsed++ })

        timer.startEndOfTrack(10)
        assertTrue(timer.state.value.isActive)
        timer.onTrackTransition(isEndOfQueue = false)
        assertEquals(1, elapsed)
        assertFalse(timer.state.value.isActive)

        timer.startEndOfPlaylist(10)
        timer.onTrackTransition(isEndOfQueue = false)
        assertTrue(timer.state.value.isActive)
        timer.onTrackTransition(isEndOfQueue = true)
        assertEquals(2, elapsed)
        assertFalse(timer.state.value.isActive)

        timer.startDuration(minutes = 1, fadeDurationSec = 10)
        advanceTimeBy(55_000L)
        runCurrent()
        assertTrue(timer.state.value.isFading)
        assertTrue("Expected attenuated volume during fade, got ${volumes.last()}", volumes.last() < 1f)

        timer.cancel()
        assertFalse(timer.state.value.isActive)
        assertEquals(1f, volumes.last(), 0.001f)
    }

    private fun sampleTrack(
        id: String,
        uri: String = "content://media/$id",
        title: String = "Track $id",
        artist: String = "Artist",
        genre: String = "Indie",
        fileName: String = "track_$id.flac",
        durationMs: Long = 180_000L,
        isFavorite: Boolean = false,
        playCount: Int = 0,
        lastPlayedAt: Long = 0L,
        totalListenMs: Long = 0L,
        isLossless: Boolean = true,
        sampleRate: Int = 44_100,
        bitDepth: Int = 16,
        dateAdded: Long = 0L
    ) = AudioTrack(
        id = id,
        uri = uri,
        title = title,
        artist = artist,
        album = "Album",
        genre = genre,
        fileName = fileName,
        durationMs = durationMs,
        isFavorite = isFavorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        totalListenMs = totalListenMs,
        isLosslessFormat = isLossless,
        sampleRateHz = sampleRate,
        bitDepth = bitDepth,
        dateAddedSec = dateAdded
    )
}
