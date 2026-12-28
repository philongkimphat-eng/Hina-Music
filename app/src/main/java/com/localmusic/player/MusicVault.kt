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

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val fileName: String,
    val coverFileName: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val addedAt: Long,
    val lyricsFileName: String? = null
) {
    fun toMediaItem(vault: MusicVault): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)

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
            val array = JSONArray(indexFile.readText())
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                Track(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    artist = obj.optString("artist", "Không rõ nghệ sĩ"),
                    fileName = obj.getString("fileName"),
                    coverFileName = if (obj.isNull("coverFileName")) {
                        null
                    } else {
                        obj.optString("coverFileName").takeIf { it.isNotBlank() }
                    },
                    durationMs = obj.optLong("durationMs", 0L),
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    addedAt = obj.optLong("addedAt", 0L),
                    lyricsFileName = if (obj.isNull("lyricsFileName")) {
                        null
                    } else {
                        obj.optString("lyricsFileName").takeIf { it.isNotBlank() }
                    }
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
        lyricsContent: String? = null
    ): List<Track> = synchronized(lock) {
        val current = loadTracks()
        val idx = current.indexOfFirst { it.id == trackId }
        if (idx < 0) return current
        val old = current[idx]

        var updatedCoverName = old.coverFileName
        if (coverBytes != null && coverBytes.isNotEmpty()) {
            val coverFile = File(coversDir, "$trackId.img")
            coverFile.writeBytes(coverBytes)
            updatedCoverName = coverFile.name
        }

        var updatedLyricsName = old.lyricsFileName
        if (!lyricsContent.isNullOrBlank()) {
            val lrcFile = File(lyricsDir, "$trackId.lrc")
            lrcFile.writeText(lyricsContent, Charsets.UTF_8)
            updatedLyricsName = lrcFile.name
        }

        val updatedTrack = old.copy(
            title = newTitle?.trim()?.takeIf { it.isNotEmpty() } ?: old.title,
            artist = newArtist?.trim()?.takeIf { it.isNotEmpty() } ?: old.artist,
            coverFileName = updatedCoverName,
            lyricsFileName = updatedLyricsName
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
        var artist = "Không rõ nghệ sĩ"
        var durationMs = 0L
        var coverName: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(targetFile.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { artist = it }
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            val pic = retriever.embeddedPicture
            if (pic != null && pic.isNotEmpty()) {
                val coverFile = File(coversDir, "$id.img")
                coverFile.writeBytes(pic)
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
            addedAt = System.currentTimeMillis()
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
            }
            array.put(obj)
        }
        val tmpFile = File(appContext.filesDir, "tracks.json.tmp")
        tmpFile.writeText(array.toString())
        if (!tmpFile.renameTo(indexFile)) {
            indexFile.writeText(array.toString())
            tmpFile.delete()
        }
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
