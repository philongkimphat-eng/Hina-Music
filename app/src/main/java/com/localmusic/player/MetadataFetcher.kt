package com.localmusic.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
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

data class LinkMetadata(
    val title: String,
    val artist: String,
    val coverBytes: ByteArray?,
    val sourceName: String
)

private data class MetadataMatch(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val durationMs: Long,
    val score: Int
)

object MetadataFetcher {
    private const val USER_AGENT = "LocalMusicAndroid/0.2.0 (https://github.com/localmusic)"
    private const val UNKNOWN_ARTIST = "Không rõ nghệ sĩ"
    private const val MAX_COVER_BYTES = 4 * 1024 * 1024
    private const val MIN_VALID_SCORE = 30
    private const val MIN_YT_MAXRES_BYTES = 5_000

    private val dashNormalizeRegex = Regex("""\s*[–—−]\s*""")
    private val junkBracketRegex = Regex(
        """\s*[\(\[](?:official|lyric|lyrics|mv|m/v|music\s*video|audio|visualizer|video|hd|hq|4k|320\s?kbps|128\s?kbps|flac|mp3|vietsub|engsub|karaoke|out\s+on\s+[^\)\]]*|out\s+now[^\)\]]*|available\s+on\s+[^\)\]]*|stream\s+on\s+[^\)\]]*|free\s+download[^\)\]]*|no\s+copyright[^\)\]]*|copyright\s+free[^\)\]]*|ncs\s+release[^\)\]]*)[^\)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val anyBracketRegex = Regex("""\s*[\(\[][^\)\]]*[\)\]]""")
    private val junkPrefixRegex = Regex(
        """^\s*(?:y2mate\.com\s*[-_]\s*|ytmp3[^\s]*\s*[-_]\s*|snaptik[^\s]*\s*[-_]\s*)""",
        RegexOption.IGNORE_CASE
    )
    private val trackNumberPrefixRegex = Regex("""^\s*\d{1,3}\s*[\.\-_]\s*""")
    private val multiSpaceRegex = Regex("""\s{2,}""")
    private val nonWordRegex = Regex("""[^\p{L}\p{N}\s]+""")
    private val artworkSizeRegex = Regex("""\d+x\d+bb""")
    private val lrcTimestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[\.:](\d{1,3}))?]""")
    private val youtubeIdRegex = Regex(
        """(?:youtube\.com/(?:watch\?(?:.*&)?v=|shorts/|live/|embed/)|youtu\.be/)([A-Za-z0-9_-]{11})""",
        RegexOption.IGNORE_CASE
    )
    private val topicSuffixRegex = Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE)
    private val soundcloudByRegex = Regex("""\s+by\s+(.+)$""", RegexOption.IGNORE_CASE)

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
        val dirtyTitle = titleLooksDirty(track.title, track.artist)

        if (!forceRefresh && !artistMissing && !coverMissing && !lyricsMissing && !dirtyTitle) {
            return@withContext EnrichOutcome(false, false, false, false)
        }

        val (queryTitle, queryArtist) = extractSearchPair(track.title, track.artist, artistMissing)
        val strippedTitle = anyBracketRegex.replace(queryTitle, " ").let { multiSpaceRegex.replace(it, " ").trim() }
            .ifBlank { queryTitle }

        val needMeta = forceRefresh || artistMissing || coverMissing || dirtyTitle
        val match = if (needMeta) {
            findBestMetadata(queryTitle, strippedTitle, queryArtist, track.durationMs)
        } else {
            null
        }

        var newTitle: String? = null
        var newArtist: String? = null
        var coverBytes: ByteArray? = null

        if (match != null) {
            if (forceRefresh || artistMissing || dirtyTitle) {
                newTitle = match.title.takeIf { it.isNotBlank() }
                if (artistMissing || forceRefresh) {
                    newArtist = match.artist.takeIf { it.isNotBlank() }
                }
            }
            if ((forceRefresh || coverMissing) && !match.artworkUrl.isNullOrBlank()) {
                coverBytes = httpGetBytes(match.artworkUrl, MAX_COVER_BYTES)
            }
        } else if (dirtyTitle && queryTitle.isNotBlank()) {
            // Dù không khớp kho mạng vẫn dọn sạch tên file rác (vd: "frad - luv letters (out on spotify)")
            newTitle = queryTitle
        }

        val lyricsTitle = newTitle ?: strippedTitle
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

    /**
     * Lấy tên bài, tên nghệ sĩ/kênh và ảnh bìa HD từ link YouTube / YouTube Music / SoundCloud.
     */
    suspend fun fetchFromLink(rawUrl: String): LinkMetadata? = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return@withContext null

        val ytMatch = youtubeIdRegex.find(trimmed)
        if (ytMatch != null) {
            return@withContext fetchYouTubeOEmbed(ytMatch.groupValues[1])
        }

        val host = runCatching { URI(trimmed).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
        if (host.contains("soundcloud.com")) {
            return@withContext fetchSoundCloudOEmbed(trimmed)
        }
        null
    }

    suspend fun applyLinkMetadata(
        vault: MusicVault,
        track: Track,
        rawUrl: String
    ): Result<LinkMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = fetchFromLink(rawUrl)
                ?: error("Không lấy được thông tin từ link (chỉ hỗ trợ YouTube / SoundCloud)")

            val lyrics = if (vault.lyricsFile(track)?.exists() != true) {
                fetchLyrics(meta.title, meta.artist, track.durationMs)
            } else {
                null
            }

            vault.updateTrackMetadata(
                trackId = track.id,
                newTitle = meta.title.takeIf { it.isNotBlank() },
                newArtist = meta.artist.takeIf { it.isNotBlank() },
                coverBytes = meta.coverBytes,
                lyricsContent = lyrics
            )
            meta
        }
    }

    private fun fetchYouTubeOEmbed(videoId: String): LinkMetadata? {
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val body = httpGetText("https://www.youtube.com/oembed?url=${encode(watchUrl)}&format=json")
            ?: return null

        val obj = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val rawTitle = obj.optString("title").trim()
        val rawAuthor = topicSuffixRegex.replace(obj.optString("author_name").trim(), "").trim()
        val oembedThumb = obj.optString("thumbnail_url").trim()

        val (cleanTitle, cleanArtist) = splitVideoTitle(rawTitle, rawAuthor)

        val thumbCandidates = listOfNotNull(
            "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
            "https://i.ytimg.com/vi/$videoId/sddefault.jpg",
            oembedThumb.takeIf { it.startsWith("https://") },
            "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        ).distinct()

        var coverBytes: ByteArray? = null
        for (url in thumbCandidates) {
            val bytes = httpGetBytes(url, MAX_COVER_BYTES)
            val minBytes = if (url.contains("maxresdefault")) MIN_YT_MAXRES_BYTES else 1_000
            if (bytes != null && bytes.size >= minBytes) {
                coverBytes = bytes
                break
            }
        }

        return LinkMetadata(
            title = cleanTitle.ifBlank { rawTitle },
            artist = cleanArtist.ifBlank { UNKNOWN_ARTIST },
            coverBytes = coverBytes,
            sourceName = "YouTube"
        )
    }

    private fun fetchSoundCloudOEmbed(rawUrl: String): LinkMetadata? {
        val resolvedUrl = resolveRedirectUrl(rawUrl)
        val body = httpGetText("https://soundcloud.com/oembed?format=json&url=${encode(resolvedUrl)}")
            ?: return null

        val obj = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val rawTitle = obj.optString("title").trim()
        val rawAuthor = obj.optString("author_name").trim()
        val rawThumb = obj.optString("thumbnail_url").trim()

        val strippedTitle = if (rawAuthor.isNotBlank() &&
            rawTitle.endsWith(" by $rawAuthor", ignoreCase = true)
        ) {
            rawTitle.substring(0, rawTitle.length - (" by $rawAuthor").length).trim()
        } else {
            soundcloudByRegex.replace(rawTitle) { m ->
                if (rawAuthor.isBlank() || m.groupValues[1].trim().equals(rawAuthor, ignoreCase = true)) {
                    ""
                } else {
                    m.value
                }
            }.trim()
        }

        val (cleanTitle, cleanArtist) = splitVideoTitle(strippedTitle, rawAuthor)

        val thumbCandidates = buildList {
            if (rawThumb.startsWith("https://")) {
                val hd = rawThumb
                    .replace("-t200x200.", "-t500x500.")
                    .replace("-large.", "-t500x500.")
                if (hd != rawThumb) add(hd)
                add(rawThumb)
            }
        }

        var coverBytes: ByteArray? = null
        for (url in thumbCandidates) {
            val bytes = httpGetBytes(url, MAX_COVER_BYTES)
            if (bytes != null && bytes.size >= 1_000) {
                coverBytes = bytes
                break
            }
        }

        return LinkMetadata(
            title = cleanTitle.ifBlank { rawTitle },
            artist = cleanArtist.ifBlank { UNKNOWN_ARTIST },
            coverBytes = coverBytes,
            sourceName = "SoundCloud"
        )
    }

    private fun splitVideoTitle(rawTitle: String, fallbackArtist: String): Pair<String, String> {
        val cleaned = cleanText(rawTitle)
        val parts = cleaned.split(" - ", limit = 2)
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            parts[1].trim() to parts[0].trim()
        } else {
            cleaned to fallbackArtist
        }
    }

    private fun findBestMetadata(
        primaryTitle: String,
        strippedTitle: String,
        artist: String,
        durationMs: Long
    ): MetadataMatch? {
        val queries = buildList {
            add(primaryTitle to artist)
            if (strippedTitle != primaryTitle) add(strippedTitle to artist)
            if (artist.isNotBlank()) add(strippedTitle to "")
        }.distinct()

        var bestOverall: MetadataMatch? = null

        // 1. iTunes Search API
        for ((t, a) in queries) {
            val cand = searchItunes(t, a, primaryTitle, artist, durationMs)
            if (cand != null && (bestOverall == null || cand.score > bestOverall.score)) {
                bestOverall = cand
            }
            if (bestOverall != null && bestOverall.score >= 70 && !bestOverall.artworkUrl.isNullOrBlank()) {
                return bestOverall
            }
        }

        // 2. Deezer Public Search API (nhiều nhạc indie / lo-fi / electronic / game OST)
        for ((t, a) in queries) {
            val cand = searchDeezer(t, a, primaryTitle, artist, durationMs)
            if (cand != null && (bestOverall == null || cand.score > bestOverall.score)) {
                bestOverall = cand
            }
            if (bestOverall != null && bestOverall.score >= 70 && !bestOverall.artworkUrl.isNullOrBlank()) {
                return bestOverall
            }
        }

        if (bestOverall != null && !bestOverall.artworkUrl.isNullOrBlank()) {
            return bestOverall
        }

        // 3. MusicBrainz + Cover Art Archive (dự phòng cho nhạc cực hiếm / doujin / OST)
        val mbMatch = searchMusicBrainz(strippedTitle, artist, durationMs)
        if (mbMatch != null && (bestOverall == null || mbMatch.score > bestOverall.score)) {
            bestOverall = mbMatch
        }

        return bestOverall
    }

    private fun searchItunes(
        queryTitle: String,
        queryArtist: String,
        refTitle: String,
        refArtist: String,
        targetDurationMs: Long
    ): MetadataMatch? {
        val term = listOf(queryTitle, queryArtist).filter { it.isNotBlank() }.joinToString(" ")
        if (term.isBlank()) return null

        val body = httpGetText("https://itunes.apple.com/search?term=${encode(term)}&entity=song&limit=8")
            ?: return null

        return runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return null
            var best: MetadataMatch? = null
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
                val score = scoreCandidate(refTitle, refArtist, targetDurationMs, trackName, artistName, dur)
                if (score >= MIN_VALID_SCORE && (best == null || score > best.score)) {
                    best = MetadataMatch(trackName, artistName, artHd, dur, score)
                }
            }
            best
        }.getOrNull()
    }

    private fun searchDeezer(
        queryTitle: String,
        queryArtist: String,
        refTitle: String,
        refArtist: String,
        targetDurationMs: Long
    ): MetadataMatch? {
        val term = listOf(queryTitle, queryArtist).filter { it.isNotBlank() }.joinToString(" ")
        if (term.isBlank()) return null

        val body = httpGetText("https://api.deezer.com/search?q=${encode(term)}&limit=8")
            ?: return null

        return runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: return null
            var best: MetadataMatch? = null
            for (i in 0 until data.length()) {
                val obj = data.getJSONObject(i)
                val trackName = obj.optString("title").trim()
                val artistName = obj.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
                if (trackName.isEmpty()) continue
                val album = obj.optJSONObject("album")
                val coverUrl = listOfNotNull(
                    album?.optString("cover_xl")?.takeIf { it.startsWith("https://") },
                    album?.optString("cover_big")?.takeIf { it.startsWith("https://") },
                    album?.optString("cover_medium")?.takeIf { it.startsWith("https://") }
                ).firstOrNull()
                val durMs = obj.optLong("duration", 0L) * 1000L
                val score = scoreCandidate(refTitle, refArtist, targetDurationMs, trackName, artistName, durMs)
                if (score >= MIN_VALID_SCORE && (best == null || score > best.score)) {
                    best = MetadataMatch(trackName, artistName, coverUrl, durMs, score)
                }
            }
            best
        }.getOrNull()
    }

    private fun searchMusicBrainz(
        title: String,
        artist: String,
        targetDurationMs: Long
    ): MetadataMatch? {
        if (title.isBlank()) return null
        val safeTitle = title.replace("\"", "")
        val query = buildString {
            append("recording:\"").append(safeTitle).append("\"")
            if (artist.isNotBlank()) {
                val safeArtist = artist.replace("\"", "")
                append(" AND artist:\"").append(safeArtist).append("\"")
            }
        }
        val body = httpGetText("https://musicbrainz.org/ws/2/recording/?query=${encode(query)}&fmt=json&limit=5")
            ?: return null

        return runCatching {
            val recs = JSONObject(body).optJSONArray("recordings") ?: return null
            var best: MetadataMatch? = null
            for (i in 0 until recs.length()) {
                val obj = recs.getJSONObject(i)
                val trackName = obj.optString("title").trim()
                if (trackName.isEmpty()) continue
                val artistCredits = obj.optJSONArray("artist-credit")
                val artistName = artistCredits?.optJSONObject(0)?.optString("name")?.trim().orEmpty()
                val durMs = obj.optLong("length", 0L)
                val releaseId = obj.optJSONArray("releases")?.optJSONObject(0)?.optString("id")?.trim()
                val coverUrl = releaseId
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "https://coverartarchive.org/release/$it/front-500" }
                val score = scoreCandidate(title, artist, targetDurationMs, trackName, artistName, durMs)
                if (score >= MIN_VALID_SCORE && (best == null || score > best.score)) {
                    best = MetadataMatch(trackName, artistName, coverUrl, durMs, score)
                }
            }
            best
        }.getOrNull()
    }

    private fun scoreCandidate(
        queryTitle: String,
        queryArtist: String,
        targetDurationMs: Long,
        candTitle: String,
        candArtist: String,
        candDurationMs: Long
    ): Int {
        val qt = normalizeForMatch(queryTitle)
        val ct = normalizeForMatch(candTitle)
        if (qt.isEmpty() || ct.isEmpty()) return 0

        var score = 0
        score += when {
            qt == ct -> 50
            ct.contains(qt) || qt.contains(ct) -> 32
            else -> {
                val overlap = tokenOverlapRatio(qt, ct)
                (overlap * 35).toInt()
            }
        }

        val qa = normalizeForMatch(queryArtist)
        val ca = normalizeForMatch(candArtist)
        var artistMatched = false
        if (qa.isNotEmpty() && ca.isNotEmpty()) {
            when {
                qa == ca -> {
                    score += 35
                    artistMatched = true
                }
                ca.contains(qa) || qa.contains(ca) -> {
                    score += 22
                    artistMatched = true
                }
                else -> {
                    val overlap = tokenOverlapRatio(qa, ca)
                    if (overlap > 0.0) {
                        score += (overlap * 20).toInt()
                        artistMatched = true
                    } else {
                        score -= 25
                    }
                }
            }
        }

        if (targetDurationMs > 0L && candDurationMs > 0L) {
            val diff = abs(candDurationMs - targetDurationMs)
            score += when {
                diff <= 3_000L -> 25
                diff <= 8_000L -> 15
                diff <= 15_000L -> 5
                diff > 45_000L -> -20
                else -> 0
            }
            if (!artistMatched && qa.isNotEmpty() && qt == ct && diff <= 3_000L) {
                score += 15
            }
        }

        return score
    }

    private fun titleLooksDirty(rawTitle: String, rawArtist: String): Boolean {
        if (junkPrefixRegex.containsMatchIn(rawTitle) || junkBracketRegex.containsMatchIn(rawTitle)) {
            return true
        }
        val normalized = dashNormalizeRegex.replace(rawTitle, " - ")
        if (normalized.contains(" - ") && rawArtist.isNotBlank() &&
            !rawArtist.equals(UNKNOWN_ARTIST, ignoreCase = true)
        ) {
            val parts = normalized.split(" - ", limit = 2)
            val left = normalizeForMatch(parts[0])
            val right = normalizeForMatch(parts[1])
            val art = normalizeForMatch(rawArtist)
            if (art.isNotEmpty() && (left == art || left.contains(art) || right == art)) {
                return true
            }
        }
        return false
    }

    private fun extractSearchPair(rawTitle: String, rawArtist: String, artistMissing: Boolean): Pair<String, String> {
        val cleanedTitle = cleanText(rawTitle)
        val cleanedArtist = if (artistMissing) "" else cleanText(rawArtist)

        val dashParts = cleanedTitle.split(" - ", limit = 2)
        if (dashParts.size == 2 && dashParts[0].isNotBlank() && dashParts[1].isNotBlank()) {
            val left = dashParts[0].trim()
            val right = dashParts[1].trim()
            if (artistMissing) {
                return right to left
            }
            val nLeft = normalizeForMatch(left)
            val nRight = normalizeForMatch(right)
            val nArt = normalizeForMatch(cleanedArtist)
            if (nArt.isNotEmpty()) {
                if (nLeft == nArt || nLeft.contains(nArt) || nArt.contains(nLeft)) {
                    return right to cleanedArtist
                }
                if (nRight == nArt || nRight.contains(nArt)) {
                    return left to cleanedArtist
                }
            }
        }
        return cleanedTitle to cleanedArtist
    }

    private fun cleanText(input: String): String {
        return input
            .replace('_', ' ')
            .let { dashNormalizeRegex.replace(it, " - ") }
            .let { junkPrefixRegex.replace(it, "") }
            .let { junkBracketRegex.replace(it, "") }
            .let { trackNumberPrefixRegex.replace(it, "") }
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
    }

    private fun normalizeForMatch(input: String): String {
        return nonWordRegex.replace(input.lowercase(Locale.getDefault()), " ")
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
    }

    private fun tokenOverlapRatio(a: String, b: String): Double {
        val sa = a.split(' ').filter { it.isNotBlank() }.toSet()
        val sb = b.split(' ').filter { it.isNotBlank() }.toSet()
        if (sa.isEmpty() || sb.isEmpty()) return 0.0
        val common = sa.intersect(sb).size
        return common.toDouble() / minOf(sa.size, sb.size).toDouble()
    }

    private fun fetchLyrics(title: String, artist: String, durationMs: Long): String? {
        if (title.isBlank()) return null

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

    private fun resolveRedirectUrl(urlStr: String): String {
        if (!urlStr.startsWith("https://")) return urlStr
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val code = conn.responseCode
            val loc = conn.getHeaderField("Location")
            if (code in 300..399 && !loc.isNullOrBlank()) loc else urlStr
        } catch (_: Exception) {
            urlStr
        } finally {
            conn?.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun httpGetText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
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
                instanceFollowRedirects = true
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
