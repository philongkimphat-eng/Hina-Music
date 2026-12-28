package com.localmusic.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class EnrichOutcome(
    val updated: Boolean,
    val gotCover: Boolean,
    val gotLyrics: Boolean,
    val gotText: Boolean
)

private data class ItunesMatch(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val durationMs: Long
)

object MetadataFetcher {
    private const val USER_AGENT = "LocalMusicAndroid/0.2 (https://github.com/localmusic)"
    private const val UNKNOWN_ARTIST = "Không rõ nghệ sĩ"
    private const val MAX_COVER_BYTES = 4 * 1024 * 1024

    private val junkBracketRegex = Regex(
        """\s*[\(\[](?:official|lyric|lyrics|mv|m/v|music video|audio|video|hd|hq|4k|320\s?kbps|128\s?kbps|flac|vietsub|engsub)[^\)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val junkPrefixRegex = Regex(
        """^\s*(?:y2mate\.com\s*[-_]\s*|ytmp3[^\s]*\s*[-_]\s*)""",
        RegexOption.IGNORE_CASE
    )
    private val trackNumberPrefixRegex = Regex("""^\s*\d{1,3}\s*[\.\-_]\s*""")
    private val multiSpaceRegex = Regex("""\s{2,}""")
    private val artworkSizeRegex = Regex("""\d+x\d+bb""")
    private val lrcTimestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[\.:](\d{1,3}))?]""")

    fun parseLrc(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val lines = mutableListOf<LyricLine>()
        for (rawLine in raw.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val matches = lrcTimestampRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = line.substring(matches.last().range.last + 1).trim()
            if (text.isEmpty()) continue

            for (match in matches) {
                val min = match.groupValues[1].toLongOrNull() ?: continue
                val sec = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> fracRaw.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val timeMs = min * 60_000L + sec * 1_000L + fracMs
                lines.add(LyricLine(timeMs = timeMs, text = text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    suspend fun enrichTrack(
        vault: MusicVault,
        track: Track,
        forceRefresh: Boolean = false
    ): EnrichOutcome = withContext(Dispatchers.IO) {
        val artistMissing = track.artist.isBlank() ||
            track.artist.equals(UNKNOWN_ARTIST, ignoreCase = true)
        val coverMissing = vault.coverFile(track)?.exists() != true
        val lyricsMissing = vault.lyricsFile(track)?.exists() != true

        if (!forceRefresh && !artistMissing && !coverMissing && !lyricsMissing) {
            return@withContext EnrichOutcome(false, false, false, false)
        }

        val (queryTitle, queryArtist) = extractSearchPair(track.title, track.artist, artistMissing)
        val needMeta = forceRefresh || artistMissing || coverMissing
        val match = if (needMeta) {
            searchItunes(queryTitle, queryArtist, track.durationMs)
        } else {
            null
        }

        var newTitle: String? = null
        var newArtist: String? = null
        var coverBytes: ByteArray? = null

        if (match != null) {
            if (forceRefresh || artistMissing) {
                newTitle = match.title.takeIf { it.isNotBlank() }
                newArtist = match.artist.takeIf { it.isNotBlank() }
            }
            if ((forceRefresh || coverMissing) && !match.artworkUrl.isNullOrBlank()) {
                coverBytes = httpGetBytes(match.artworkUrl, MAX_COVER_BYTES)
            }
        }

        val lyricsTitle = newTitle ?: queryTitle
        val lyricsArtist = newArtist ?: queryArtist
        val lyrics = if (forceRefresh || lyricsMissing) {
            fetchLyrics(lyricsTitle, lyricsArtist, track.durationMs)
        } else {
            null
        }

        val gotText = (newTitle != null && newTitle != track.title) ||
            (newArtist != null && newArtist != track.artist)
        val gotCover = coverBytes != null && coverBytes.isNotEmpty()
        val gotLyrics = !lyrics.isNullOrBlank()

        if (gotText || gotCover || gotLyrics) {
            vault.updateTrackMetadata(
                trackId = track.id,
                newTitle = newTitle,
                newArtist = newArtist,
                coverBytes = coverBytes,
                lyricsContent = lyrics
            )
            EnrichOutcome(updated = true, gotCover = gotCover, gotLyrics = gotLyrics, gotText = gotText)
        } else {
            EnrichOutcome(updated = false, gotCover = false, gotLyrics = false, gotText = false)
        }
    }

    private fun extractSearchPair(rawTitle: String, rawArtist: String, artistMissing: Boolean): Pair<String, String> {
        val cleanedTitle = cleanText(rawTitle)
        if (!artistMissing) {
            return cleanedTitle to cleanText(rawArtist)
        }
        val dashParts = cleanedTitle.split(" - ", limit = 2)
        return if (dashParts.size == 2 && dashParts[0].isNotBlank() && dashParts[1].isNotBlank()) {
            dashParts[1].trim() to dashParts[0].trim()
        } else {
            cleanedTitle to ""
        }
    }

    private fun cleanText(input: String): String {
        return input
            .replace('_', ' ')
            .let { junkPrefixRegex.replace(it, "") }
            .let { junkBracketRegex.replace(it, "") }
            .let { trackNumberPrefixRegex.replace(it, "") }
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
    }

    private fun searchItunes(title: String, artist: String, targetDurationMs: Long): ItunesMatch? {
        val term = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        if (term.isBlank()) return null

        val encoded = encode(term)
        val url = "https://itunes.apple.com/search?term=$encoded&entity=song&limit=6"
        val body = httpGetText(url) ?: return null

        return runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return null
            if (results.length() == 0) return null

            val candidates = mutableListOf<ItunesMatch>()
            for (i in 0 until results.length()) {
                val obj = results.getJSONObject(i)
                val trackName = obj.optString("trackName").trim()
                val artistName = obj.optString("artistName").trim()
                if (trackName.isEmpty()) continue
                val art100 = obj.optString("artworkUrl100").trim()
                val artHd = art100
                    .takeIf { it.startsWith("https://") }
                    ?.replace(artworkSizeRegex, "600x600bb")
                val dur = obj.optLong("trackTimeMillis", 0L)
                candidates.add(ItunesMatch(trackName, artistName, artHd, dur))
            }
            if (candidates.isEmpty()) return null

            if (targetDurationMs > 0L) {
                candidates.minByOrNull { item ->
                    if (item.durationMs > 0L) abs(item.durationMs - targetDurationMs) else Long.MAX_VALUE / 2
                }
            } else {
                candidates.first()
            }
        }.getOrNull()
    }

    private fun fetchLyrics(title: String, artist: String, durationMs: Long): String? {
        if (title.isBlank()) return null

        // 1. Thử khớp chính xác qua /api/get
        val directParams = buildString {
            append("track_name=").append(encode(title))
            if (artist.isNotBlank()) {
                append("&artist_name=").append(encode(artist))
            }
            if (durationMs > 0L) {
                append("&duration=").append((durationMs / 1000L).toInt())
            }
        }
        httpGetText("https://lrclib.net/api/get?$directParams")?.let { body ->
            runCatching {
                val obj = JSONObject(body)
                val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                synced ?: plain
            }.getOrNull()?.let { return it }
        }

        // 2. Fallback qua /api/search nếu tag hơi lệch
        val query = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        val searchBody = httpGetText("https://lrclib.net/api/search?q=${encode(query)}") ?: return null
        return runCatching {
            val array = JSONArray(searchBody)
            if (array.length() == 0) return null

            var bestSynced: String? = null
            var bestSyncedDiff = Long.MAX_VALUE
            var bestPlain: String? = null
            var bestPlainDiff = Long.MAX_VALUE

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val itemDurMs = (obj.optDouble("duration", 0.0) * 1000.0).toLong()
                val diff = if (durationMs > 0L && itemDurMs > 0L) {
                    abs(itemDurMs - durationMs)
                } else {
                    0L
                }

                val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                if (synced != null && diff < bestSyncedDiff) {
                    bestSyncedDiff = diff
                    bestSynced = synced
                }

                val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                if (plain != null && diff < bestPlainDiff) {
                    bestPlainDiff = diff
                    bestPlain = plain
                }
            }
            bestSynced ?: bestPlain
        }.getOrNull()
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun httpGetText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpGetBytes(urlStr: String, maxBytes: Int): ByteArray? {
        if (!urlStr.startsWith("https://")) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
