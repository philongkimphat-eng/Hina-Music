package com.localmusic.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val createdAt: Long
)

class PlaylistStore(context: Context) {
    private val appContext = context.applicationContext
    private val playlistsFile = File(appContext.filesDir, "playlists.json")
    private val lock = Any()

    fun loadPlaylists(): List<Playlist> = synchronized(lock) {
        if (!playlistsFile.exists()) return emptyList()
        runCatching {
            val array = JSONArray(playlistsFile.readText(Charsets.UTF_8))
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                val idsJson = obj.optJSONArray("trackIds") ?: JSONArray()
                val ids = buildList {
                    for (i in 0 until idsJson.length()) {
                        val id = idsJson.optString(i).trim()
                        if (id.isNotEmpty() && id !in this) add(id)
                    }
                }
                Playlist(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Danh sách phát").ifBlank { "Danh sách phát" },
                    trackIds = ids,
                    createdAt = obj.optLong("createdAt", 0L)
                )
            }
        }.getOrElse { emptyList() }
    }

    fun createPlaylist(
        name: String,
        initialTrackIds: List<String> = emptyList()
    ): List<Playlist> = synchronized(lock) {
        val cleanName = name.trim().ifBlank { "Danh sách mới" }
        val cleanIds = initialTrackIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val current = loadPlaylists().toMutableList()
        current.add(
            0,
            Playlist(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                trackIds = cleanIds,
                createdAt = System.currentTimeMillis()
            )
        )
        savePlaylists(current)
        current
    }

    fun renamePlaylist(playlistId: String, newName: String): List<Playlist> = synchronized(lock) {
        val cleanName = newName.trim().takeIf { it.isNotEmpty() } ?: return loadPlaylists()
        val updated = loadPlaylists().map { pl ->
            if (pl.id == playlistId) pl.copy(name = cleanName) else pl
        }
        savePlaylists(updated)
        updated
    }

    fun deletePlaylist(playlistId: String): List<Playlist> = synchronized(lock) {
        val updated = loadPlaylists().filterNot { it.id == playlistId }
        savePlaylists(updated)
        updated
    }

    fun addTrack(playlistId: String, trackId: String): List<Playlist> = synchronized(lock) {
        val updated = loadPlaylists().map { pl ->
            if (pl.id == playlistId && trackId !in pl.trackIds) {
                pl.copy(trackIds = pl.trackIds + trackId)
            } else {
                pl
            }
        }
        savePlaylists(updated)
        updated
    }

    fun toggleTrack(playlistId: String, trackId: String): Pair<Boolean, List<Playlist>> =
        synchronized(lock) {
            var added = false
            val updated = loadPlaylists().map { pl ->
                if (pl.id != playlistId) {
                    pl
                } else if (trackId in pl.trackIds) {
                    added = false
                    pl.copy(trackIds = pl.trackIds.filterNot { it == trackId })
                } else {
                    added = true
                    pl.copy(trackIds = pl.trackIds + trackId)
                }
            }
            savePlaylists(updated)
            added to updated
        }

    fun removeTrack(playlistId: String, trackId: String): List<Playlist> = synchronized(lock) {
        val updated = loadPlaylists().map { pl ->
            if (pl.id == playlistId) {
                pl.copy(trackIds = pl.trackIds.filterNot { it == trackId })
            } else {
                pl
            }
        }
        savePlaylists(updated)
        updated
    }

    fun removeTrackFromAll(trackId: String): List<Playlist> = synchronized(lock) {
        val current = loadPlaylists()
        val updated = current.map { pl ->
            if (trackId in pl.trackIds) {
                pl.copy(trackIds = pl.trackIds.filterNot { it == trackId })
            } else {
                pl
            }
        }
        if (updated != current) {
            savePlaylists(updated)
        }
        updated
    }

    fun moveTrack(playlistId: String, fromIndex: Int, toIndex: Int): List<Playlist> =
        synchronized(lock) {
            val updated = loadPlaylists().map { pl ->
                if (pl.id != playlistId) return@map pl
                if (fromIndex !in pl.trackIds.indices ||
                    toIndex !in pl.trackIds.indices ||
                    fromIndex == toIndex
                ) {
                    return@map pl
                }
                val mutable = pl.trackIds.toMutableList()
                val item = mutable.removeAt(fromIndex)
                mutable.add(toIndex, item)
                pl.copy(trackIds = mutable)
            }
            savePlaylists(updated)
            updated
        }

    private fun savePlaylists(playlists: List<Playlist>) {
        val array = JSONArray()
        for (pl in playlists) {
            val ids = JSONArray()
            pl.trackIds.forEach { ids.put(it) }
            val obj = JSONObject().apply {
                put("id", pl.id)
                put("name", pl.name)
                put("trackIds", ids)
                put("createdAt", pl.createdAt)
            }
            array.put(obj)
        }
        val tmpFile = File(appContext.filesDir, "playlists.json.tmp")
        tmpFile.writeText(array.toString(), Charsets.UTF_8)
        if (!tmpFile.renameTo(playlistsFile)) {
            playlistsFile.writeText(array.toString(), Charsets.UTF_8)
            tmpFile.delete()
        }
    }
}
