package com.example.data.library

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.model.AudioTrack
import com.example.model.DetailedAudioInfo
import com.example.model.FormatClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

object AudioUtils {
    suspend fun inspectTrack(context: Context, track: AudioTrack): DetailedAudioInfo =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(track.uri)
            var codecMime = track.mimeType
            var sr = track.sampleRateHz
            var ch = track.channelCount
            var br = track.bitrateKbps
            var bitDepth = track.bitDepth
            var duration = track.durationMs
            var embeddedLyrics: String? = null

            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        codecMime = mime
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            br = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                            fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ) {
                            val pcmEnc = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            bitDepth = when {
                                pcmEnc == AudioFormat.ENCODING_PCM_8BIT -> 8
                                pcmEnc == AudioFormat.ENCODING_PCM_16BIT -> 16
                                pcmEnc == AudioFormat.ENCODING_PCM_FLOAT -> 32
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    pcmEnc == AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    pcmEnc == AudioFormat.ENCODING_PCM_32BIT -> 32
                                else -> bitDepth
                            }
                        }
                        if (fmt.containsKey(MediaFormat.KEY_DURATION) && duration <= 0L) {
                            duration = fmt.getLong(MediaFormat.KEY_DURATION) / 1000L
                        }
                        break
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { extractor.release() }
            }

            // Read embedded lyrics tag when present in retriever metadata
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, uri)
                if (sr <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    sr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
                }
                if (bitDepth <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bitDepth = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull() ?: 0
                }
                if (br <= 0) {
                    br = (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
                }
                if (duration <= 0L) {
                    duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { mmr.release() }
            }

            // Lightweight ID3v2 USLT scan for MP3 files (first 512 KB header only)
            if (embeddedLyrics == null && track.formatLabel.equals("MP3", true)) {
                embeddedLyrics = readId3UsltLyrics(context, uri)
            }

            DetailedAudioInfo(
                title = track.title,
                fileName = track.fileName,
                uri = track.uri,
                mimeType = track.mimeType.ifBlank { codecMime },
                codecMime = codecMime,
                formatLabel = FormatClassifier.formatLabel(codecMime, track.fileName),
                isLosslessDecode = FormatClassifier.isLossless(codecMime, track.fileName),
                sampleRateHz = sr,
                bitDepth = bitDepth,
                channels = ch.coerceAtLeast(1),
                bitrateKbps = br,
                durationMs = duration,
                sizeBytes = track.sizeBytes,
                embeddedLyrics = embeddedLyrics
            )
        }

    private fun readId3UsltLyrics(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = ByteArray(512 * 1024)
            val read = stream.read(buf)
            if (read < 32 || buf[0] != 'I'.code.toByte() || buf[1] != 'D'.code.toByte() || buf[2] != '3'.code.toByte()) {
                return@use null
            }
            val version = buf[3].toInt() and 0xFF
            if (version < 3) return@use null
            var pos = 10
            val flags = buf[5].toInt() and 0xFF
            if ((flags and 0x40) != 0) {
                pos += 4 + syncSafe(buf, pos)
            }
            while (pos + 10 < read) {
                val frameId = String(buf, pos, 4, Charsets.ISO_8859_1)
                if (frameId.all { it == '\u0000' }) break
                val size = if (version == 4) syncSafe(buf, pos + 4) else bigEndianInt(buf, pos + 4)
                pos += 10
                if (size <= 0 || pos + size > read) break
                if (frameId == "USLT" && size > 5) {
                    val encoding = buf[pos].toInt() and 0xFF
                    var textStart = pos + 4 // skip encoding(1) + lang(3)
                    val isUtf16 = encoding == 1 || encoding == 2
                    if (isUtf16) {
                        while (textStart + 1 < pos + size && !(buf[textStart] == 0.toByte() && buf[textStart + 1] == 0.toByte())) {
                            textStart += 2
                        }
                        textStart += 2
                    } else {
                        while (textStart < pos + size && buf[textStart] != 0.toByte()) textStart++
                        textStart++
                    }
                    if (textStart < pos + size) {
                        val len = pos + size - textStart
                        val charset = when (encoding) {
                            1 -> Charsets.UTF_16
                            2 -> Charsets.UTF_16BE
                            3 -> Charsets.UTF_8
                            else -> Charsets.ISO_8859_1
                        }
                        return@use String(buf, textStart, len, charset).trim('\u0000', ' ', '\n', '\r')
                            .takeIf { it.isNotBlank() }
                    }
                }
                pos += size
            }
            null
        }
    }.getOrNull()

    private fun syncSafe(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0x7F) shl 21) or
            ((b[o + 1].toInt() and 0x7F) shl 14) or
            ((b[o + 2].toInt() and 0x7F) shl 7) or
            (b[o + 3].toInt() and 0x7F)

    private fun bigEndianInt(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 24) or
            ((b[o + 1].toInt() and 0xFF) shl 16) or
            ((b[o + 2].toInt() and 0xFF) shl 8) or
            (b[o + 3].toInt() and 0xFF)

    /**
     * Generates a genuine 16-bit 48 kHz stereo lossless PCM WAV acoustic calibration signal
     * (warm harmonic chord + smooth frequency glide) for verifying headphones, speakers, and DSP.
     */
    suspend fun generateCalibrationWav(context: Context): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "test_tones").apply { mkdirs() }
            val file = File(dir, "Auralis_Calibration_48kHz_16bit.wav")
            val sampleRate = 48_000
            val channels = 2
            val durationSec = 12
            val totalFrames = sampleRate * durationSec
            val dataBytes = totalFrames * channels * 2

            FileOutputStream(file).use { out ->
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                    put("RIFF".toByteArray())
                    putInt(36 + dataBytes)
                    put("WAVE".toByteArray())
                    put("fmt ".toByteArray())
                    putInt(16) // PCM chunk size
                    putShort(1) // PCM format
                    putShort(channels.toShort())
                    putInt(sampleRate)
                    putInt(sampleRate * channels * 2)
                    putShort((channels * 2).toShort())
                    putShort(16) // bits per sample
                    put("data".toByteArray())
                    putInt(dataBytes)
                }
                out.write(header.array())

                val chunkFrames = 4096
                val buf = ByteBuffer.allocate(chunkFrames * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
                var frame = 0
                val chord = doubleArrayOf(110.0, 220.0, 277.18, 329.63, 440.0, 659.25)
                while (frame < totalFrames) {
                    val count = minOf(chunkFrames, totalFrames - frame)
                    buf.clear()
                    for (i in 0 until count) {
                        val fIdx = frame + i
                        val t = fIdx.toDouble() / sampleRate
                        val envIn = (t / 0.4).coerceIn(0.0, 1.0)
                        val envOut = ((durationSec - t) / 0.6).coerceIn(0.0, 1.0)
                        val env = envIn * envOut * (0.78 + 0.22 * sin(2.0 * PI * 0.5 * t))
                        var l = 0.0
                        var r = 0.0
                        for (k in chord.indices) {
                            val freq = chord[k]
                            val amp = 0.14 / (1.0 + k * 0.28)
                            l += sin(2.0 * PI * freq * t) * amp
                            r += sin(2.0 * PI * (freq * (1.0 + if (k % 2 == 0) 0.0012 else -0.0012)) * t) * amp
                        }
                        // Gentle sub-bass pulse & harmonic shimmer across 12s for EQ auditioning
                        val sub = sin(2.0 * PI * 55.0 * t) * 0.18
                        val air = sin(2.0 * PI * (2400.0 + 1600.0 * sin(2.0 * PI * 0.12 * t)) * t) * 0.04
                        val sL = ((l + sub + air) * env * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
                        val sR = ((r + sub + air * 0.9) * env * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
                        buf.putShort(sL)
                        buf.putShort(sR)
                    }
                    out.write(buf.array(), 0, count * channels * 2)
                    frame += count
                }
            }
            file
        }
    }

    /**
     * Lossless container trim using MediaExtractor + MediaMuxer for compatible AAC/M4A/MP4/OPUS/OGG/MP3 containers.
     * Writes to app-private trimmed directory and returns the resulting file.
     */
    suspend fun trimAudioClip(
        context: Context,
        track: AudioTrack,
        startMs: Long,
        endMs: Long
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(endMs > startMs + 500L) { "Clip must be at least 0.5 seconds long." }
            val dir = File(context.filesDir, "trimmed").apply { mkdirs() }
            val safeName = track.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "clip" }
            var outFile: File? = null
            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null
            try {
                extractor.setDataSource(context, Uri.parse(track.uri), null)
                var audioTrackIdx = -1
                var audioFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        audioTrackIdx = i
                        audioFormat = fmt
                        break
                    }
                }
                require(audioTrackIdx >= 0 && audioFormat != null) { "No audio track found." }
                extractor.selectTrack(audioTrackIdx)

                val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: ""
                val isWebm = mime.contains("opus") || mime.contains("vorbis")
                val outputFormat = if (isWebm) {
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
                } else {
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
                }
                val ext = if (isWebm) "webm" else "m4a"
                val targetFile = File(dir, "${safeName}_${startMs / 1000}_${endMs / 1000}.$ext")
                outFile = targetFile
                muxer = MediaMuxer(targetFile.absolutePath, outputFormat)
                val dstTrack = muxer.addTrack(audioFormat)
                muxer.start()

                val startUs = startMs * 1000L
                val endUs = endMs * 1000L
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                val maxBuf = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(128 * 1024)
                } else 256 * 1024
                val buffer = ByteBuffer.allocate(maxBuf)
                val info = MediaCodec.BufferInfo()

                var basePtsUs = -1L
                while (true) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val ptsUs = extractor.sampleTime
                    if (ptsUs > endUs) break
                    if (ptsUs >= startUs - 50_000L) {
                        if (basePtsUs < 0L) basePtsUs = ptsUs
                        info.offset = 0
                        info.size = sampleSize
                        info.presentationTimeUs = (ptsUs - basePtsUs).coerceAtLeast(0L)
                        info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else 0
                        muxer.writeSampleData(dstTrack, buffer, info)
                    }
                    extractor.advance()
                }
            } catch (e: Throwable) {
                runCatching { outFile?.delete() }
                throw IllegalStateException("Lossless container trim is supported for M4A/AAC/OGG/OPUS tracks (${e.message}).")
            } finally {
                runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
                runCatching { extractor.release() }
            }
            requireNotNull(outFile)
        }
    }

    suspend fun saveAndSetRingtone(context: Context, file: File, title: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!Settings.System.canWrite(context)) {
                    throw SecurityException("Grant 'Modify system settings' permission to set a ringtone.")
                }
                val isWebm = file.extension.equals("webm", ignoreCase = true)
                val ext = if (isWebm) "webm" else "m4a"
                val mime = if (isWebm) "audio/webm" else "audio/mp4"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$title.$ext")
                    put(MediaStore.MediaColumns.TITLE, title)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.Audio.Media.IS_RINGTONE, true)
                    put(MediaStore.Audio.Media.IS_MUSIC, false)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES)
                    }
                }
                val resolver = context.contentResolver
                val inserted = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Unable to insert ringtone into MediaStore.")
                resolver.openOutputStream(inserted)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                } ?: error("Unable to write ringtone bytes.")
                RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, inserted)
                "Ringtone set to \"$title\""
            }
        }

    fun buildShareIntent(context: Context, track: AudioTrack): Intent? = runCatching {
        val uri = if (track.uri.startsWith("file://")) {
            val f = File(Uri.parse(track.uri).path ?: return null)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        } else {
            Uri.parse(track.uri)
        }
        Intent(Intent.ACTION_SEND).apply {
            type = track.mimeType.ifBlank { "audio/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${track.artist} - ${track.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }.getOrNull()

    fun shareFileIntent(context: Context, file: File, mime: String = "audio/mp4"): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Fast low-memory dominant vibrant color extraction for the Dynamic Album Artwork theme.
     */
    suspend fun extractAccentArgb(context: Context, artworkUri: String?): Long? =
        withContext(Dispatchers.IO) {
            if (artworkUri.isNullOrBlank()) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                val bmp: Bitmap? = context.contentResolver.openInputStream(Uri.parse(artworkUri))?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                val bitmap = bmp ?: return@withContext null
                val hsv = FloatArray(3)
                var bestScore = -1f
                var bestColor = 0xFFF2A93BL
                val stepX = (bitmap.width / 16).coerceAtLeast(1)
                val stepY = (bitmap.height / 16).coerceAtLeast(1)
                var y = 0
                while (y < bitmap.height) {
                    var x = 0
                    while (x < bitmap.width) {
                        val px = bitmap.getPixel(x, y)
                        Color.colorToHSV(px, hsv)
                        val sat = hsv[1]
                        val v = hsv[2]
                        val score = sat * 1.6f + (1f - kotlin.math.abs(v - 0.65f))
                        if (sat > 0.25f && v in 0.25f..0.95f && score > bestScore) {
                            bestScore = score
                            // Boost lightness slightly for readable dark-theme accent contrast
                            hsv[1] = sat.coerceIn(0.42f, 0.88f)
                            hsv[2] = v.coerceIn(0.62f, 0.94f)
                            bestColor = Color.HSVToColor(hsv).toLong() and 0xFFFFFFFFL
                        }
                        x += stepX
                    }
                    y += stepY
                }
                bitmap.recycle()
                bestColor
            }.getOrNull()
        }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%d:%02d", mins, secs)
        }
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> "—"
        bytes < 1024L * 1024L -> String.format("%.0f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }

    fun formatListenTime(ms: Long): String {
        val mins = (ms / 60_000L).coerceAtLeast(0L)
        val hrs = mins / 60L
        val rem = mins % 60L
        return when {
            hrs > 0 -> "${hrs}h ${rem}m"
            mins > 0 -> "${mins}m"
            else -> "${(ms / 1000L).coerceAtLeast(0L)}s"
        }
    }
}
