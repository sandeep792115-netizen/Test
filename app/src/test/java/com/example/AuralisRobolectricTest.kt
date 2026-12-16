package com.example

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AuralisAudioProcessor
import com.example.audio.DspController
import com.example.data.db.AudioProfileEntity
import com.example.data.db.AuralisDatabase
import com.example.data.db.CustomThemeEntity
import com.example.data.db.EqTemplateEntity
import com.example.data.db.LyricsEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.TrackStatsEntity
import com.example.data.db.VideoProgressEntity
import com.example.data.library.AudioUtils
import com.example.data.library.BackupCodec
import com.example.model.AppSettings
import com.example.model.AppThemeId
import com.example.model.ArtworkStyle
import com.example.model.AudioEffectsState
import com.example.model.CustomPlayerLayoutConfig
import com.example.model.DspConfig
import com.example.model.EnhancementMode
import com.example.model.EqBandCount
import com.example.model.EqPreset
import com.example.model.EqPresets
import com.example.model.EqRangeOption
import com.example.model.FontChoice
import com.example.model.NavLayoutStyle
import com.example.model.PlayerLayout
import com.example.model.ReverbRoomPreset
import com.example.model.SavedThemeProfile
import com.example.model.ThemeConfig
import com.example.model.VisualizerStyle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuralisRobolectricTest {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `app name matches Auralis`() {
        assertEquals("Auralis", context().getString(R.string.app_name))
    }

    @Test
    fun `backup codec round trips full backup eq templates themes and rejects invalid json`() {
        val theme = ThemeConfig(
            themeId = AppThemeId.MIDNIGHT_BLUE,
            customAccentArgb = 0xFF34D399L,
            customBackgroundArgb = 0xFF060B14L,
            customGradientEndArgb = 0xFF0E1A2BL,
            fontChoice = FontChoice.SPACE_GROTESK,
            cornerRadiusDp = 22f,
            artworkStyle = ArtworkStyle.VINYL,
            playerLayout = PlayerLayout.CUSTOM,
            visualizerStyle = VisualizerStyle.SPECTRUM_BARS,
            navLayoutStyle = NavLayoutStyle.FLOATING_PILL,
            animationsEnabled = false,
            customPlayerLayout = CustomPlayerLayoutConfig(
                showAlbumName = false,
                showTechBadge = true,
                showSignalPathChip = true,
                showAbCompare = false,
                showExtraActionRow = true,
                showVisualizer = true
            )
        )
        val dsp = DspConfig(
            mode = EnhancementMode.CUSTOM,
            eqEnabled = true,
            bandCount = EqBandCount.FIFTEEN,
            eqRange = EqRangeOption.FIFTEEN,
            bands = EqPresets.defaultBands(EqBandCount.FIFTEEN).mapIndexed { i, b ->
                if (i == 0) b.copy(gainDb = 4.5f) else b
            },
            activePresetId = "eq_warm",
            activePresetName = "Warm Studio",
            effects = AudioEffectsState(
                bassBoostEnabled = true,
                bassBoost = 0.6f,
                reverbPreset = ReverbRoomPreset.MEDIUM_HALL,
                reverbMix = 0.25f,
                preampDb = -2.5f,
                channelBalance = -0.15f,
                limiterEnabled = true
            ),
            autoRevertOnDegradation = true
        )
        val eqTemplate = EqPreset(
            id = "tpl_1",
            name = "Late Night",
            isBuiltIn = false,
            bandCount = EqBandCount.FIVE,
            frequenciesHz = EqPresets.freq5,
            gainsDb = listOf(2f, 0f, 1f, -1f, -2f),
            preampDb = -1f
        )
        val savedTheme = SavedThemeProfile("th_1", "Deep Sea", theme)
        val backup = BackupCodec.FullBackup(
            settings = AppSettings(crossfadeSec = 4, playbackSpeed = 1.25f, showFormatBadges = true),
            theme = theme,
            dsp = dsp,
            eqTemplates = listOf(eqTemplate),
            savedThemes = listOf(savedTheme),
            playlists = listOf(BackupCodec.PlaylistBackup("Favorites Mix", "Relaxing", listOf("t1", "t2"))),
            favoriteTrackIds = listOf("t1", "t3"),
            deviceProfiles = mapOf("bluetooth" to dsp)
        )

        val eqJson = BackupCodec.exportEqTemplates(listOf(eqTemplate))
        val eqRestored = BackupCodec.importEqTemplates(eqJson)
        assertEquals(listOf(eqTemplate), eqRestored)

        val themeJson = BackupCodec.exportThemes(listOf(savedTheme))
        val themesRestored = BackupCodec.importThemes(themeJson)
        assertEquals(listOf(savedTheme), themesRestored)

        val fullJson = BackupCodec.exportFullBackup(backup)
        val fullRestored = BackupCodec.importFullBackup(fullJson)
        assertNotNull(fullRestored)
        assertEquals(backup, fullRestored)

        assertNull(BackupCodec.importFullBackup("{not valid json"))
        assertNull(BackupCodec.importFullBackup("""{"app":"OtherPlayer"}"""))
        assertTrue(BackupCodec.importEqTemplates("broken").isEmpty())
        assertTrue(BackupCodec.importThemes("{}").isEmpty())
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `audio processor passes bit identical bytes in original mode for 16 24 and float pcm`() {
        val controller = DspController()
        controller.setConfig(DspConfig(mode = EnhancementMode.ORIGINAL, visualizerActive = false))
        val processor = AuralisAudioProcessor(controller)
        val rng = Random(42)

        val formats = listOf(
            AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT),
            AudioFormat(96_000, 2, C.ENCODING_PCM_24BIT),
            AudioFormat(96_000, 2, C.ENCODING_PCM_FLOAT)
        )

        for (fmt in formats) {
            val outFmt = processor.configure(fmt)
            assertEquals(fmt.sampleRate, outFmt.sampleRate)
            assertEquals(fmt.channelCount, outFmt.channelCount)
            assertEquals(fmt.encoding, outFmt.encoding)
            processor.flush()

            val bytes = rng.nextBytes(fmt.bytesPerFrame * 256)
            val input = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
            input.put(bytes).flip()

            processor.queueInput(input)
            val output = processor.getOutput()
            val outBytes = ByteArray(output.remaining())
            output.get(outBytes)
            assertArrayEquals("Mismatch for encoding ${fmt.encoding}", bytes, outBytes)
        }
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `audio processor limiter guards against clipping and instant ab bypass restores original`() {
        val controller = DspController()
        val extreme = DspConfig(
            mode = EnhancementMode.CUSTOM,
            instantBypassToOriginal = false,
            effects = AudioEffectsState(
                preampDb = 12f,
                bassBoostEnabled = true,
                bassBoost = 1f,
                deepBassEnabled = true,
                deepBass = 1f,
                limiterEnabled = true
            ),
            visualizerActive = false
        )
        controller.setConfig(extreme)

        val processor = AuralisAudioProcessor(controller)
        val fmt = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        processor.configure(fmt)
        processor.flush()

        val frames = 1024
        val rawBuf = ByteBuffer.allocateDirect(frames * fmt.bytesPerFrame).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 60.0 * i / 48_000.0) * 0.85).toFloat()
            rawBuf.putFloat(s)
            rawBuf.putFloat(s)
        }
        val rawBytes = ByteArray(rawBuf.capacity())
        rawBuf.flip()
        rawBuf.get(rawBytes)

        // Processed with extreme gain + safety limiter
        val inProcessed = ByteBuffer.allocateDirect(rawBytes.size).order(ByteOrder.nativeOrder())
        inProcessed.put(rawBytes).flip()
        processor.queueInput(inProcessed)
        val outProcessed = processor.getOutput().order(ByteOrder.nativeOrder())
        var differed = false
        var idx = 0
        while (outProcessed.remaining() >= 4) {
            val v = outProcessed.float
            assertFalse("Output sample must not be NaN", v.isNaN())
            assertTrue("Limiter must keep sample inside [-0.97, 0.97], got $v", abs(v) <= 0.97f)
            val orig = ByteBuffer.wrap(rawBytes, idx * 4, 4).order(ByteOrder.nativeOrder()).float
            if (abs(v - orig) > 0.01f) differed = true
            idx++
        }
        assertTrue("Expected processed output to differ from dry signal", differed)

        // Instant A/B bypass without flush or reconfigure -> exact bit-identical bytes
        controller.setConfig(extreme.copy(instantBypassToOriginal = true))
        val inBypass = ByteBuffer.allocateDirect(rawBytes.size).order(ByteOrder.nativeOrder())
        inBypass.put(rawBytes).flip()
        processor.queueInput(inBypass)
        val outBypass = processor.getOutput()
        val bypassBytes = ByteArray(outBypass.remaining())
        outBypass.get(bypassBytes)
        assertArrayEquals(rawBytes, bypassBytes)
    }

    @Test
    fun `room database persists playlists track stats templates themes lyrics videos and profiles`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context(), AuralisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()

            val plId = dao.insertPlaylist(PlaylistEntity(name = "Studio Session", description = "Ref"))
            dao.replacePlaylistTracks(plId, listOf("t1", "t2", "t3"))
            assertEquals(listOf("t1", "t2", "t3"), dao.getPlaylistTracksOnce(plId).map { it.trackId })
            dao.replacePlaylistTracks(plId, listOf("t3", "t1"))
            assertEquals(listOf("t3", "t1"), dao.getPlaylistTracksOnce(plId).map { it.trackId })
            dao.clearPlaylistTracks(plId)
            dao.deletePlaylist(plId)
            assertTrue(dao.getPlaylistsOnce().isEmpty())

            dao.upsertTrackStats(
                TrackStatsEntity(
                    trackId = "t1",
                    playCount = 7,
                    isFavorite = true,
                    isHidden = false,
                    customTitle = "Edited Title"
                )
            )
            val stats = dao.getTrackStats("t1")
            assertEquals(7, stats?.playCount)
            assertEquals(true, stats?.isFavorite)
            assertEquals("Edited Title", stats?.customTitle)

            dao.upsertEqTemplate(EqTemplateEntity("eq1", "Warm", "TEN", "31,62", "2,1", -1f))
            assertEquals(1, dao.getEqTemplatesOnce().size)
            dao.deleteEqTemplate("eq1")
            assertTrue(dao.getEqTemplatesOnce().isEmpty())

            dao.upsertCustomTheme(CustomThemeEntity("th1", "Obsidian", "{}"))
            assertEquals(1, dao.getCustomThemesOnce().size)
            dao.deleteCustomTheme("th1")

            dao.upsertLyrics(LyricsEntity("t1", "[00:01.00]Hello"))
            assertEquals("[00:01.00]Hello", dao.getLyrics("t1")?.rawText)
            dao.deleteLyrics("t1")
            assertNull(dao.getLyrics("t1"))

            dao.upsertVideo(VideoProgressEntity("v1", "content://v/1", "Clip", "clip.mp4", durationMs = 60_000L, lastPositionMs = 15_000L))
            assertEquals(15_000L, dao.getVideo("v1")?.lastPositionMs)
            dao.deleteVideo("v1")
            assertNull(dao.getVideo("v1"))

            dao.upsertAudioProfile(AudioProfileEntity("usb_dac", "{}"))
            assertNotNull(dao.getAudioProfile("usb_dac"))
            dao.deleteAudioProfile("usb_dac")
            assertNull(dao.getAudioProfile("usb_dac"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `generate calibration wav writes valid 48khz 16bit stereo pcm header`() = runTest {
        val result = AudioUtils.generateCalibrationWav(context())
        assertTrue(result.isSuccess)
        val file = result.getOrThrow()
        try {
            val expectedDataBytes = 48_000 * 12 * 2 * 2
            assertTrue(file.exists())
            assertEquals(44L + expectedDataBytes, file.length())

            val header = file.inputStream().use { it.readNBytes(44) }
            val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("RIFF", String(header, 0, 4))
            assertEquals(36 + expectedDataBytes, bb.getInt(4))
            assertEquals("WAVE", String(header, 8, 4))
            assertEquals("fmt ", String(header, 12, 4))
            assertEquals(1.toShort(), bb.getShort(20)) // PCM
            assertEquals(2.toShort(), bb.getShort(22)) // Stereo
            assertEquals(48_000, bb.getInt(24))
            assertEquals(16.toShort(), bb.getShort(34))
            assertEquals("data", String(header, 36, 4))
            assertEquals(expectedDataBytes, bb.getInt(40))
        } finally {
            file.delete()
        }
    }
}
