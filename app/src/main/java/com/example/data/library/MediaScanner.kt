package com.example.data.library

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.example.data.db.ScannedSourceEntity
import com.example.model.AudioTrack
import com.example.model.FormatClassifier
import com.example.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Fast, offline-first media scanner combining:
 * 1. MediaStore.Audio.Media (when READ_MEDIA_AUDIO is granted on Android 13+)
 * 2. Persisted Storage Access Framework (SAF) folders and picked files (works across all Android versions
 *    with zero broad storage permissions, and handles all videos via Photo Picker / SAF).
 * 3. App-generated studio calibration WAVs stored in filesDir/test_tones/.
 */
class MediaScanner(private val context: Context) {

    fun hasAudioPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            // Below Android 13 we rely on zero-permission SAF folder/file picking for Play compliance
            false
        }
    }

    suspend fun scanAudio(sources: List<ScannedSourceEntity>): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            val found = LinkedHashMap<String, AudioTrack>()

            if (hasAudioPermission()) {
                scanMediaStoreAudio().forEach { found[it.id] = it }
            }

            // Persisted SAF audio folders & individual picked audio files
            for (src in sources.filter { it.mediaKind == "audio" }) {
                val uri = runCatching { Uri.parse(src.uri) }.getOrNull() ?: continue
                if (src.isTree) {
                    val root = DocumentFile.fromTreeUri(context, uri)
                    if (root != null && root.exists()) {
                        scanSafAudioTree(root, root.name ?: src.displayName, found, depth = 0)
                    }
                } else {
                    readSingleAudioUri(uri, src.displayName)?.let { found[it.id] = it }
                }
            }

            // Include user-created calibration tones / trimmed clips in app-private storage if present
            listOf("test_tones", "trimmed").forEach { sub ->
                val dir = File(context.filesDir, sub)
                if (dir.exists()) {
                    dir.listFiles()?.forEach { file ->
                        val ext = file.extension.lowercase()
                        if (ext in FormatClassifier.supportedAudioExtensions) {
                            val uri = Uri.fromFile(file)
                            readLocalFileAudio(file, uri, if (sub == "test_tones") "Studio Reference" else "Trimmed Clips")
                                ?.let { found[it.id] = it }
                        }
                    }
                }
            }

            found.values.toList()
        }

    private fun scanMediaStoreAudio(): List<AudioTrack> {
        val result = mutableListOf<AudioTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Audio.Media.GENRE)
            projection.add(MediaStore.Audio.Media.BITRATE)
        }

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 15000"
        runCatching {
            context.contentResolver.query(
                collection,
                projection.toTypedArray(),
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val yearCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val trackCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) c.getColumnIndex(MediaStore.Audio.Media.GENRE) else -1
                val brCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) c.getColumnIndex(MediaStore.Audio.Media.BITRATE) else -1

                val artBase = Uri.parse("content://media/external/audio/albumart")
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val fileName = c.getString(nameCol) ?: "audio_$id"
                    val mime = c.getString(mimeCol) ?: ""
                    val albumId = c.getLong(albumIdCol)
                    val relPath = if (relCol >= 0) c.getString(relCol)?.trimEnd('/') ?: "Music" else "Music"
                    val folderName = relPath.substringAfterLast('/').ifBlank { "Music" }
                    val genre = if (genreCol >= 0) c.getString(genreCol)?.takeIf { it.isNotBlank() } ?: "Unknown Genre" else "Unknown Genre"
                    val bitrateKbps = if (brCol >= 0) (c.getInt(brCol) / 1000).coerceAtLeast(0) else 0
                    val rawTitle = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.')
                    val rawArtist = c.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                    val rawAlbum = c.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: folderName

                    result.add(
                        AudioTrack(
                            id = "ms_$id",
                            uri = contentUri.toString(),
                            title = rawTitle,
                            artist = rawArtist,
                            album = rawAlbum,
                            albumId = albumId,
                            genre = genre,
                            year = c.getInt(yearCol),
                            trackNumber = c.getInt(trackCol) % 1000,
                            durationMs = c.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = c.getLong(sizeCol).coerceAtLeast(0L),
                            mimeType = mime,
                            formatLabel = FormatClassifier.formatLabel(mime, fileName),
                            isLosslessFormat = FormatClassifier.isLossless(mime, fileName),
                            bitrateKbps = bitrateKbps,
                            folderName = folderName,
                            folderPath = relPath,
                            fileName = fileName,
                            artworkUri = if (albumId > 0L) ContentUris.withAppendedId(artBase, albumId).toString() else null,
                            dateAddedSec = c.getLong(addedCol)
                        )
                    )
                }
            }
        }
        return result
    }

    private fun scanSafAudioTree(
        dir: DocumentFile,
        folderPath: String,
        out: MutableMap<String, AudioTrack>,
        depth: Int
    ) {
        if (depth > 6) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        val lrcByStem = HashMap<String, String>()
        var folderCoverUri: String? = null
        for (child in children) {
            if (!child.isFile) continue
            val name = child.name ?: continue
            val lower = name.lowercase()
            if (lower.endsWith(".lrc")) {
                lrcByStem[lower.removeSuffix(".lrc")] = child.uri.toString()
            } else if (lower in setOf("cover.jpg", "cover.png", "folder.jpg", "folder.png", "album.jpg", "front.jpg")) {
                folderCoverUri = child.uri.toString()
            }
        }

        val folderName = dir.name ?: folderPath.substringAfterLast('/')
        for (child in children) {
            if (child.isDirectory) {
                val sub = child.name ?: "Folder"
                scanSafAudioTree(child, "$folderPath/$sub", out, depth + 1)
            } else if (child.isFile) {
                val name = child.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase()
                val mime = child.type ?: ""
                if (ext in FormatClassifier.supportedAudioExtensions || mime.startsWith("audio/")) {
                    val stem = name.substringBeforeLast('.').lowercase()
                    val track = extractMetadataForUri(
                        uri = child.uri,
                        fileName = name,
                        mime = mime,
                        sizeBytes = child.length(),
                        folderName = folderName,
                        folderPath = folderPath,
                        fallbackArt = folderCoverUri,
                        sidecarLrc = lrcByStem[stem],
                        lastModifiedSec = child.lastModified() / 1000L
                    )
                    out[track.id] = track
                }
            }
        }
    }

    suspend fun scanSingleAudioUri(uri: Uri): AudioTrack? = withContext(Dispatchers.IO) {
        readSingleAudioUri(uri, queryDisplayName(uri) ?: "Audio Track")
    }

    private fun readSingleAudioUri(uri: Uri, fallbackName: String): AudioTrack? = runCatching {
        val name = queryDisplayName(uri) ?: fallbackName
        val size = querySize(uri)
        val mime = context.contentResolver.getType(uri) ?: ""
        extractMetadataForUri(
            uri = uri,
            fileName = name,
            mime = mime,
            sizeBytes = size,
            folderName = "Imported",
            folderPath = "Imported",
            fallbackArt = null,
            sidecarLrc = null,
            lastModifiedSec = System.currentTimeMillis() / 1000L
        )
    }.getOrNull()

    private fun readLocalFileAudio(file: File, uri: Uri, folderName: String): AudioTrack? = runCatching {
        val isCal = file.name.contains("Calibration", ignoreCase = true)
        extractMetadataForUri(
            uri = uri,
            fileName = file.name,
            mime = if (file.extension.equals("wav", true)) "audio/wav" else "audio/mp4",
            sizeBytes = file.length(),
            folderName = folderName,
            folderPath = folderName,
            fallbackArt = null,
            sidecarLrc = null,
            lastModifiedSec = file.lastModified() / 1000L,
            overrideTitle = if (isCal) "Acoustic Calibration Signal (48 kHz)" else null,
            overrideArtist = if (isCal) "Auralis Reference Generator" else null,
            overrideAlbum = if (isCal) "Studio Diagnostics" else null
        )
    }.getOrNull()

    private fun extractMetadataForUri(
        uri: Uri,
        fileName: String,
        mime: String,
        sizeBytes: Long,
        folderName: String,
        folderPath: String,
        fallbackArt: String?,
        sidecarLrc: String?,
        lastModifiedSec: Long,
        overrideTitle: String? = null,
        overrideArtist: String? = null,
        overrideAlbum: String? = null
    ): AudioTrack {
        var title = overrideTitle ?: fileName.substringBeforeLast('.')
        var artist = overrideArtist ?: "Unknown Artist"
        var album = overrideAlbum ?: folderName
        var genre = "Unknown Genre"
        var year = 0
        var trackNum = 0
        var duration = 0L
        var sampleRate = 0
        var bitrateKbps = 0
        var bitDepth = 0
        var detectedMime = mime

        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            if (overrideTitle == null) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
            }
            if (overrideArtist == null) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
            }
            if (overrideAlbum == null) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
            }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.takeIf { it.isNotBlank() }?.let { genre = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull()?.let { year = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.substringBefore('/')?.toIntOrNull()?.let { trackNum = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { duration = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.let { bitrateKbps = it / 1000 }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.takeIf { it.isNotBlank() }?.let { detectedMime = it }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.let { sampleRate = it }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()?.let { bitDepth = it }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { mmr.release() }
        }

        val id = "uri_${uri.toString().hashCode().toUInt()}"
        return AudioTrack(
            id = id,
            uri = uri.toString(),
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            year = year,
            trackNumber = trackNum,
            durationMs = duration.coerceAtLeast(0L),
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            mimeType = detectedMime,
            formatLabel = FormatClassifier.formatLabel(detectedMime, fileName),
            isLosslessFormat = FormatClassifier.isLossless(detectedMime, fileName),
            sampleRateHz = sampleRate,
            bitrateKbps = bitrateKbps,
            bitDepth = bitDepth,
            folderName = folderName,
            folderPath = folderPath,
            fileName = fileName,
            artworkUri = fallbackArt,
            dateAddedSec = lastModifiedSec,
            sidecarLrcUri = sidecarLrc
        )
    }

    suspend fun inspectVideoUri(uri: Uri, folderName: String = "Videos"): VideoItem? =
        withContext(Dispatchers.IO) {
            runCatching {
                val name = queryDisplayName(uri) ?: "Video"
                val size = querySize(uri)
                val mime = context.contentResolver.getType(uri) ?: "video/*"
                var duration = 0L
                var width = 0
                var height = 0
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, uri)
                    duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    width = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                } catch (_: Throwable) {
                } finally {
                    runCatching { mmr.release() }
                }
                val ext = name.substringAfterLast('.', "VIDEO").uppercase()
                VideoItem(
                    id = "vid_${uri.toString().hashCode().toUInt()}",
                    uri = uri.toString(),
                    title = name.substringBeforeLast('.'),
                    fileName = name,
                    mimeType = mime,
                    formatLabel = ext.take(5),
                    durationMs = duration,
                    sizeBytes = size,
                    width = width,
                    height = height,
                    folderName = folderName
                )
            }.getOrNull()
        }

    suspend fun scanSafVideoTree(treeUri: Uri): List<VideoItem> = withContext(Dispatchers.IO) {
        val out = mutableListOf<VideoItem>()
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext out
        val folder = root.name ?: "Videos"
        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 5) return
            dir.listFiles().forEach { child ->
                if (child.isDirectory) walk(child, depth + 1)
                else if (child.isFile) {
                    val name = child.name ?: return@forEach
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val mime = child.type ?: ""
                    if (ext in FormatClassifier.supportedVideoExtensions || mime.startsWith("video/")) {
                        out.add(
                            VideoItem(
                                id = "vid_${child.uri.toString().hashCode().toUInt()}",
                                uri = child.uri.toString(),
                                title = name.substringBeforeLast('.'),
                                fileName = name,
                                mimeType = mime.ifBlank { "video/*" },
                                formatLabel = ext.uppercase().take(5).ifBlank { "VIDEO" },
                                sizeBytes = child.length(),
                                folderName = dir.name ?: folder
                            )
                        )
                    }
                }
            }
        }
        runCatching { walk(root, 0) }
        out
    }

    fun queryDisplayName(uri: Uri): String? = runCatching {
        if (uri.scheme == "file") return@runCatching uri.lastPathSegment
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun querySize(uri: Uri): Long = runCatching {
        if (uri.scheme == "file") return@runCatching File(uri.path ?: "").length()
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)
}
