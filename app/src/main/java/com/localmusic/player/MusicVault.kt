package com.localmusic.player

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

const val UNKNOWN_ARTIST = "Không rõ nghệ sĩ"

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val fileName: String,
    val coverFileName: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val addedAt: Long,
    val lyricsFileName: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val metadataSource: String? = null,
    val manualLocked: Boolean = false
) {
    fun toMediaItem(vault: MusicVault): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)

        album?.trim()?.takeIf { it.isNotEmpty() }?.let {
            metadataBuilder.setAlbumTitle(it)
        }

        vault.coverFile(this)?.takeIf { it.exists() }?.let { cover ->
            metadataBuilder.setArtworkUri(Uri.fromFile(cover))
        }

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.fromFile(vault.audioFile(this)))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }
}

class MusicVault(context: Context) {
    private val appContext = context.applicationContext
    private val vaultDir = File(appContext.filesDir, "vault").apply { mkdirs() }
    private val coversDir = File(appContext.filesDir, "covers").apply { mkdirs() }
    private val lyricsDir = File(appContext.filesDir, "lyrics").apply { mkdirs() }
    private val indexFile = File(appContext.filesDir, "tracks.json")
    private val lock = Any()

    fun audioFile(track: Track): File = File(vaultDir, track.fileName)

    fun coverFile(track: Track): File? =
        track.coverFileName?.let { File(coversDir, it) }

    fun lyricsFile(track: Track): File? =
        track.lyricsFileName?.let { File(lyricsDir, it) }

    fun loadLyrics(track: Track): String? = synchronized(lock) {
        val file = lyricsFile(track) ?: return null
        if (!file.exists()) return null
        runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun loadTracks(): List<Track> = synchronized(lock) {
        if (!indexFile.exists()) return emptyList()
        runCatching {
            val array = JSONArray(indexFile.readText(Charsets.UTF_8))
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                Track(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    artist = obj.optString("artist", UNKNOWN_ARTIST)
                        .takeIf { it.isNotBlank() } ?: UNKNOWN_ARTIST,
                    fileName = obj.getString("fileName"),
                    coverFileName = optNullableString(obj, "coverFileName"),
                    durationMs = obj.optLong("durationMs", 0L),
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    addedAt = obj.optLong("addedAt", 0L),
                    lyricsFileName = optNullableString(obj, "lyricsFileName"),
                    album = optNullableString(obj, "album"),
                    genre = optNullableString(obj, "genre"),
                    metadataSource = optNullableString(obj, "metadataSource"),
                    manualLocked = obj.optBoolean("manualLocked", false)
                )
            }.filter { File(vaultDir, it.fileName).exists() }
        }.getOrElse { emptyList() }
    }

    fun importUris(uris: List<Uri>): Pair<Int, List<Track>> {
        val imported = uris.mapNotNull { uri ->
            runCatching { importSingleUri(uri) }.getOrNull()
        }

        return synchronized(lock) {
            val current = loadTracks().toMutableList()
            if (imported.isNotEmpty()) {
                for (track in imported.asReversed()) {
                    current.add(0, track)
                }
                saveTracks(current)
            }
            imported.size to current
        }
    }

    fun updateTrackMetadata(
        trackId: String,
        newTitle: String? = null,
        newArtist: String? = null,
        coverBytes: ByteArray? = null,
        lyricsContent: String? = null,
        newAlbum: String? = null,
        newGenre: String? = null,
        clearGenre: Boolean = false,
        clearAlbum: Boolean = false,
        metadataSource: String? = null,
        manualLocked: Boolean? = null
    ): List<Track> = synchronized(lock) {
        val current = loadTracks()
        val idx = current.indexOfFirst { it.id == trackId }
        if (idx < 0) return current
        val old = current[idx]

        var updatedCoverName = old.coverFileName
        if (coverBytes != null && coverBytes.isNotEmpty()) {
            val coverFile = File(coversDir, "$trackId.img")
            writeBytesAtomic(coverFile, coverBytes)
            updatedCoverName = coverFile.name
        }

        var updatedLyricsName = old.lyricsFileName
        if (!lyricsContent.isNullOrBlank()) {
            val lrcFile = File(lyricsDir, "$trackId.lrc")
            writeTextAtomic(lrcFile, lyricsContent)
            updatedLyricsName = lrcFile.name
        }

        val updatedAlbum = when {
            clearAlbum -> null
            newAlbum != null -> newAlbum.trim().takeIf { it.isNotEmpty() }
            else -> old.album
        }

        val updatedGenre = when {
            clearGenre -> null
            newGenre != null -> newGenre.trim().takeIf { it.isNotEmpty() }
            else -> old.genre
        }

        val updatedTrack = old.copy(
            title = newTitle?.trim()?.takeIf { it.isNotEmpty() } ?: old.title,
            artist = newArtist?.trim()?.takeIf { it.isNotEmpty() } ?: old.artist,
            coverFileName = updatedCoverName,
            lyricsFileName = updatedLyricsName,
            album = updatedAlbum,
            genre = updatedGenre,
            metadataSource = metadataSource?.trim()?.takeIf { it.isNotEmpty() } ?: old.metadataSource,
            manualLocked = manualLocked ?: old.manualLocked
        )

        val mutable = current.toMutableList()
        mutable[idx] = updatedTrack
        saveTracks(mutable)
        mutable
    }

    fun deleteTrack(trackId: String): List<Track> = synchronized(lock) {
        val current = loadTracks()
        val target = current.firstOrNull { it.id == trackId } ?: return current
        audioFile(target).delete()
        coverFile(target)?.delete()
        lyricsFile(target)?.delete()
        val updated = current.filterNot { it.id == trackId }
        saveTracks(updated)
        updated
    }

    private fun importSingleUri(uri: Uri): Track? {
        val displayName = queryDisplayName(uri)
        val ext = resolveExtension(uri, displayName)
        val id = UUID.randomUUID().toString()
        val targetFile = File(vaultDir, "$id.$ext")

        val stream = appContext.contentResolver.openInputStream(uri) ?: return null
        stream.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        if (!targetFile.exists() || targetFile.length() == 0L) {
            targetFile.delete()
            return null
        }

        val fallbackTitle = displayName
            ?.substringBeforeLast('.')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Bản nhạc mới"

        var title = fallbackTitle
        var artist = UNKNOWN_ARTIST
        var album: String? = null
        var genre: String? = null
        var durationMs = 0L
        var coverName: String? = null
        var hasEmbeddedTags = false

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(targetFile.absolutePath)

            sanitizeTagValue(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE))
                ?.let {
                    title = it
                    hasEmbeddedTags = true
                }

            val rawArtist = sanitizeTagValue(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST))
                ?: sanitizeTagValue(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))
            if (rawArtist != null && !isGenericUnknownArtist(rawArtist)) {
                artist = rawArtist
                hasEmbeddedTags = true
            }

            sanitizeTagValue(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM))
                ?.let {
                    album = it
                    hasEmbeddedTags = true
                }

            val rawGenre = sanitizeTagValue(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE))
            val normalizedGenre = MetadataFetcher.normalizeGenre(rawGenre)
            if (normalizedGenre != null) {
                genre = normalizedGenre
                hasEmbeddedTags = true
            }

            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            val pic = retriever.embeddedPicture
            if (pic != null && pic.isNotEmpty()) {
                val coverFile = File(coversDir, "$id.img")
                writeBytesAtomic(coverFile, pic)
                coverName = coverFile.name
            }
        } catch (_: Exception) {
            // File thiếu hoặc lỗi tag vẫn giữ nguyên để phát bằng tên gốc
        } finally {
            retriever.release()
        }

        return Track(
            id = id,
            title = title,
            artist = artist,
            fileName = targetFile.name,
            coverFileName = coverName,
            durationMs = durationMs,
            sizeBytes = targetFile.length(),
            addedAt = System.currentTimeMillis(),
            album = album,
            genre = genre,
            metadataSource = if (hasEmbeddedTags) "embedded" else null,
            manualLocked = false
        )
    }

    private fun saveTracks(tracks: List<Track>) = synchronized(lock) {
        val array = JSONArray()
        for (track in tracks) {
            val obj = JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("fileName", track.fileName)
                put("coverFileName", track.coverFileName ?: JSONObject.NULL)
                put("durationMs", track.durationMs)
                put("sizeBytes", track.sizeBytes)
                put("addedAt", track.addedAt)
                put("lyricsFileName", track.lyricsFileName ?: JSONObject.NULL)
                put("album", track.album ?: JSONObject.NULL)
                put("genre", track.genre ?: JSONObject.NULL)
                put("metadataSource", track.metadataSource ?: JSONObject.NULL)
                put("manualLocked", track.manualLocked)
            }
            array.put(obj)
        }
        writeTextAtomic(indexFile, array.toString())
    }

    private fun writeTextAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun writeBytesAtomic(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }

    private fun optNullableString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optString(key).trim().takeIf { it.isNotEmpty() }
    }

    private fun sanitizeTagValue(raw: String?): String? =
        raw?.replace('\u0000', ' ')?.trim()?.takeIf { it.isNotEmpty() }

    private fun isGenericUnknownArtist(value: String): Boolean {
        val low = value.trim().lowercase()
        return low == "<unknown>" ||
            low == "unknown" ||
            low == "unknown artist" ||
            low == UNKNOWN_ARTIST.lowercase()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun resolveExtension(uri: Uri, displayName: String?): String {
        val fromName = displayName
            ?.substringAfterLast('.', "")
            ?.lowercase()
            ?.takeIf { it.matches(Regex("^[a-z0-9]{2,5}$")) }
        if (fromName != null) return fromName

        val mime = appContext.contentResolver.getType(uri).orEmpty().lowercase()
        return when {
            mime.contains("flac") -> "flac"
            mime.contains("mp4") || mime.contains("m4a") || mime.contains("aac") -> "m4a"
            mime.contains("ogg") || mime.contains("opus") -> "ogg"
            mime.contains("wav") -> "wav"
            else -> "mp3"
        }
    }
}
