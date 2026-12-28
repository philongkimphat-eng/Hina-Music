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
    val gotText: Boolean,
    val debugHint: String = ""
)

data class LinkMetadata(
    val title: String,
    val artist: String,
    val coverBytes: ByteArray?,
    val sourceName: String
)

private data class SearchPair(
    val title: String,
    val artist: String,
    val extractedFromTitle: Boolean = false,
    val titleOnly: Boolean = false
)

private data class MetadataMatch(
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val coverFallbacks: List<String>,
    val durationMs: Long,
    val score: Int,
    val fromExtractedPair: Boolean
)

object MetadataFetcher {
    private const val USER_AGENT = "LocalMusicAndroid/0.2.2 (https://github.com/localmusic)"
    private const val UNKNOWN_ARTIST = "Không rõ nghệ sĩ"
    private const val MAX_COVER_BYTES = 4 * 1024 * 1024
    private const val MIN_VALID_SCORE = 30
    private const val MIN_TITLE_ONLY_SCORE = 58
    private const val TITLE_ONLY_MAX_DUR_DIFF_MS = 18_000L
    private const val LYRIC_MAX_DUR_DIFF_MS = 15_000L
    private const val MIN_YT_MAXRES_BYTES = 5_000

    private val dashNormalizeRegex = Regex("""\s*[–—−－‐‑‒]\s*""")
    private val cjkRegex = Regex("""[\u3040-\u30FF\u3400-\u9FFF\uAC00-\uD7AF]""")
    private val junkBracketRegex = Regex(
        """\s*[\(\[（［【](?:official|lyric|lyrics|mv|m/v|music\s*video|audio|visualizer|video|hd|hq|4k|320\s?kbps|128\s?kbps|flac|mp3|vietsub|engsub|karaoke|tv\s*size|full|original|歌ってみた|公式|高音質|歌詞|中文字幕|out\s+on\s+[^\)\]）］】]*|out\s+now[^\)\]）］】]*|available\s+on\s+[^\)\]）］】]*|stream\s+on\s+[^\)\]）］】]*|free\s+download[^\)\]）］】]*|no\s+copyright[^\)\]）］】]*|copyright\s+free[^\)\]）］】]*|ncs\s+release[^\)\]）］】]*)[^\)\]）］】]*[\)\]）］】]""",
        RegexOption.IGNORE_CASE
    )
    private val anyBracketRegex = Regex("""\s*[\(\[（［【「『][^\)\]）］】」』\(\[（［【「『]*[\)\]）］】」』]""")
    private val trailingOpenBracketRegex = Regex("""[\(\[（［【「『].*$""")
    private val bracketCharsOnlyRegex = Regex("""[\(\[（［【「『\)\]）］】」』]""")
    private val variantNoiseRegex = Regex(
        """\b(?:karaoke|instrumental|inst|off\s*vocal|music\s*box|orgel|piano|acoustic|guitar\s*cover|cover|nightcore|slowed|sped\s*up|8[\s-]?bit|chiptune|ringtone|tv\s*size|game\s*size|short\s*ver|remix)\b""",
        RegexOption.IGNORE_CASE
    )
    private val junkPrefixRegex = Regex(
        """^\s*(?:y2mate\.com\s*[-_]\s*|ytmp3[^\s]*\s*[-_]\s*|snaptik[^\s]*\s*[-_]\s*)""",
        RegexOption.IGNORE_CASE
    )
    private val trackNumberPrefixRegex = Regex("""^\s*\d{1,3}\s*[\.\-_]\s*""")
    private val titleSplitPipeRegex = Regex("""\s*[|｜／]\s*|\s+/\s+""")
    private val featSuffixRegex = Regex(
        """\s+(?:feat\.?|ft\.?|featuring)\s+.*$""",
        RegexOption.IGNORE_CASE
    )
    private val artistSplitRegex = Regex(
        """\s*(?:/|／|,|&|×|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+)\s*""",
        RegexOption.IGNORE_CASE
    )
    private val artistNoiseRegex = Regex(
        """\b(?:official|channel|ch\.?|topic|vevo|music\s*channel|records)\b""",
        RegexOption.IGNORE_CASE
    )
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

    fun needsEnrich(track: Track, coverExists: Boolean, lyricsExists: Boolean): Boolean {
        val artistMissing = track.artist.isBlank() ||
            track.artist.equals(UNKNOWN_ARTIST, ignoreCase = true)
        return artistMissing ||
            !coverExists ||
            !lyricsExists ||
            titleLooksDirty(track.title) ||
            artistLooksLikeChannel(track.artist)
    }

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
        val dirtyTitle = titleLooksDirty(track.title)
        val noisyArtist = artistLooksLikeChannel(track.artist)

        if (!forceRefresh && !artistMissing && !coverMissing && !lyricsMissing && !dirtyTitle && !noisyArtist) {
            return@withContext EnrichOutcome(false, false, false, false)
        }

        val allowVariants = variantNoiseRegex.containsMatchIn(track.title)
        val searchPairs = buildSearchPairs(track.title, track.artist, artistMissing)
        val needMeta = forceRefresh || artistMissing || coverMissing || dirtyTitle || noisyArtist

        var bestSeenScore = -999
        val match = if (needMeta) {
            findBestMetadata(searchPairs, track.durationMs, allowVariants) { s ->
                if (s > bestSeenScore) bestSeenScore = s
            }
        } else {
            null
        }

        var newTitle: String? = null
        var newArtist: String? = null
        var coverBytes: ByteArray? = null

        if (match != null) {
            val shouldUpdateTitle = forceRefresh || artistMissing || dirtyTitle || noisyArtist || match.fromExtractedPair
            val shouldUpdateArtist = forceRefresh || artistMissing || noisyArtist || match.fromExtractedPair

            if (shouldUpdateTitle) {
                newTitle = match.title.takeIf { it.isNotBlank() }
            }
            if (shouldUpdateArtist) {
                newArtist = match.artist.takeIf { it.isNotBlank() }
            }
            if (forceRefresh || coverMissing) {
                val allCoverUrls = (listOfNotNull(match.artworkUrl) + match.coverFallbacks).distinct()
                for (url in allCoverUrls) {
                    val bytes = httpGetBytes(url, MAX_COVER_BYTES)
                    if (bytes != null && bytes.isNotEmpty()) {
                        coverBytes = bytes
                        break
                    }
                }
            }
        }

        val lyricCandidates = buildList {
            if (match != null) add(SearchPair(match.title, match.artist))
            addAll(searchPairs)
        }.distinctBy { "${normalizeCompact(it.title)}|${normalizeCompact(it.artist)}" }.take(8)

        var lyrics: String? = null
        if (forceRefresh || lyricsMissing) {
            for (cand in lyricCandidates) {
                lyrics = fetchLyrics(cand.title, cand.artist, track.durationMs, cand.titleOnly)
                if (!lyrics.isNullOrBlank()) break
            }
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
            val firstQuery = searchPairs.firstOrNull()?.let {
                listOf(it.title, it.artist).filter { s -> s.isNotBlank() }.joinToString(" - ")
            }.orEmpty()
            val hint = if (bestSeenScore > -999) {
                "Không đủ khớp ($bestSeenScore đ) cho \"$firstQuery\" — dán link YT/SC nhé"
            } else {
                "Không thấy kết quả cho \"$firstQuery\" — dán link YT/SC nhé"
            }
            EnrichOutcome(updated = false, gotCover = false, gotLyrics = false, gotText = false, debugHint = hint)
        }
    }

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
                fetchLyrics(meta.title, meta.artist, track.durationMs, titleOnly = false)
                    ?: fetchLyrics(meta.title, "", track.durationMs, titleOnly = true)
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
        val pipeParts = cleaned.split(titleSplitPipeRegex).map { it.trim() }.filter { it.isNotEmpty() }
        val base = stripAllBrackets(pipeParts.firstOrNull().orEmpty().ifBlank { cleaned })
        val parts = base.split(" - ", limit = 2)
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            parts[1].trim() to parts[0].trim()
        } else {
            base to fallbackArtist
        }
    }

    private fun buildSearchPairs(
        rawTitle: String,
        rawArtist: String,
        artistMissing: Boolean
    ): List<SearchPair> {
        val cleanedFullTitle = cleanText(rawTitle)
        val pipeParts = cleanedFullTitle
            .split(titleSplitPipeRegex)
            .map { stripAllBrackets(it) }
            .filter { it.isNotBlank() }

        val coreTitle = stripAllBrackets(pipeParts.firstOrNull().orEmpty().ifBlank { cleanedFullTitle })
            .let { featSuffixRegex.replace(it, "").trim() }
            .ifBlank { cleanedFullTitle }

        val artistCandidates = buildList {
            if (!artistMissing) {
                val baseArtist = cleanArtistText(rawArtist)
                artistSplitRegex.split(rawArtist)
                    .map { cleanArtistText(it) }
                    .filter { it.isNotBlank() && !isGenericNoiseWord(it) }
                    .forEach { add(it) }
                if (baseArtist.isNotBlank() && !isGenericNoiseWord(baseArtist)) {
                    add(baseArtist)
                }
            }
            if (pipeParts.size >= 2) {
                pipeParts.drop(1).forEach { extra ->
                    val cleanedExtra = cleanArtistText(extra)
                    if (cleanedExtra.isNotBlank() && !isGenericNoiseWord(cleanedExtra)) {
                        add(cleanedExtra)
                    }
                }
            }
        }.distinct()

        val result = mutableListOf<SearchPair>()
        val dashParts = coreTitle.split(" - ", limit = 2).map { it.trim() }

        // 1. Khi tiêu đề có " - ", tách hai vế (trị cả "Title - Artist" lẫn "Artist - Title")
        if (dashParts.size == 2 && dashParts[0].isNotBlank() && dashParts[1].isNotBlank()) {
            val left = dashParts[0]
            val right = dashParts[1]
            val nLeft = normalizeCompact(left)
            val nRight = normalizeCompact(right)
            val primaryArtistNorm = artistCandidates.firstOrNull()?.let { normalizeCompact(it) }.orEmpty()

            when {
                primaryArtistNorm.isNotEmpty() && (nLeft == primaryArtistNorm || nLeft.contains(primaryArtistNorm) || primaryArtistNorm.contains(nLeft)) -> {
                    result.add(SearchPair(right, left, extractedFromTitle = true))
                    result.add(SearchPair(left, right, extractedFromTitle = true))
                    result.add(SearchPair(right, "", extractedFromTitle = true, titleOnly = true))
                    result.add(SearchPair(left, "", extractedFromTitle = true, titleOnly = true))
                }
                primaryArtistNorm.isNotEmpty() && (nRight == primaryArtistNorm || nRight.contains(primaryArtistNorm) || primaryArtistNorm.contains(nRight)) -> {
                    result.add(SearchPair(left, right, extractedFromTitle = true))
                    result.add(SearchPair(right, left, extractedFromTitle = true))
                    result.add(SearchPair(left, "", extractedFromTitle = true, titleOnly = true))
                    result.add(SearchPair(right, "", extractedFromTitle = true, titleOnly = true))
                }
                else -> {
                    result.add(SearchPair(left, right, extractedFromTitle = true))
                    result.add(SearchPair(right, left, extractedFromTitle = true))
                    // Cực kỳ quan trọng khi tên nghệ sĩ lưu ở kho Nhật là Kanji còn file là Romaji (vd: Akari Kito vs 鬼頭明里)
                    result.add(SearchPair(left, "", extractedFromTitle = true, titleOnly = true))
                    result.add(SearchPair(right, "", extractedFromTitle = true, titleOnly = true))
                }
            }
        }

        // 2. Ghép coreTitle với từng tên nghệ sĩ sạch
        for (art in artistCandidates.take(2)) {
            result.add(SearchPair(coreTitle, art, extractedFromTitle = false))
        }

        // 3. Dự phòng chỉ tìm bằng coreTitle (khóa chặt thời lượng ±18 giây)
        result.add(SearchPair(coreTitle, "", extractedFromTitle = false, titleOnly = true))

        return result
            .filter { it.title.isNotBlank() }
            .distinctBy { "${normalizeCompact(it.title)}|${normalizeCompact(it.artist)}" }
            .take(10)
    }

    private fun findBestMetadata(
        pairs: List<SearchPair>,
        durationMs: Long,
        allowVariants: Boolean,
        onScoreSeen: (Int) -> Unit
    ): MetadataMatch? {
        var bestOverall: MetadataMatch? = null

        fun consider(candidate: MetadataMatch?) {
            if (candidate == null) return
            if (bestOverall == null || candidate.score > bestOverall!!.score) {
                bestOverall = candidate
            }
        }

        for (pair in pairs) {
            val isCjk = isLikelyCjk("${pair.title} ${pair.artist}")
            val countries = if (isCjk) listOf("JP", null) else listOf(null, "JP")

            // 1. iTunes Search (quét cả US & JP, limit=20)
            for (country in countries) {
                val cand = searchItunes(pair, country, durationMs, allowVariants, onScoreSeen)
                consider(cand)
                if (bestOverall != null && bestOverall!!.score >= 85 && !bestOverall!!.artworkUrl.isNullOrBlank()) {
                    return bestOverall
                }
            }

            // 2. Deezer Public API (limit=20)
            val deezerCand = searchDeezer(pair, durationMs, allowVariants, onScoreSeen)
            consider(deezerCand)
            if (bestOverall != null && bestOverall!!.score >= 85 && !bestOverall!!.artworkUrl.isNullOrBlank()) {
                return bestOverall
            }
        }

        if (bestOverall != null && bestOverall!!.score >= 60 && !bestOverall!!.artworkUrl.isNullOrBlank()) {
            return bestOverall
        }

        // 3. MusicBrainz + Cover Art Archive (dự phòng cho Vocaloid / anime OST / doujin)
        for (pair in pairs.take(4)) {
            val mbCand = searchMusicBrainz(pair, durationMs, allowVariants, onScoreSeen)
            consider(mbCand)
            if (bestOverall != null && bestOverall!!.score >= 80 && !bestOverall!!.artworkUrl.isNullOrBlank()) {
                return bestOverall
            }
        }

        return bestOverall
    }

    private fun searchItunes(
        pair: SearchPair,
        country: String?,
        targetDurationMs: Long,
        allowVariants: Boolean,
        onScoreSeen: (Int) -> Unit
    ): MetadataMatch? {
        val term = listOf(pair.title, pair.artist).filter { it.isNotBlank() }.joinToString(" ")
        if (term.isBlank()) return null

        val countryParam = country?.let { "&country=$it" }.orEmpty()
        val body = httpGetText(
            "https://itunes.apple.com/search?term=${encode(term)}$countryParam&entity=song&limit=20"
        ) ?: return null

        val minScore = if (pair.titleOnly) MIN_TITLE_ONLY_SCORE else MIN_VALID_SCORE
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
                val score = scoreCandidate(pair, targetDurationMs, allowVariants, trackName, artistName, dur)
                onScoreSeen(score)
                if (score >= minScore && (best == null || score > best.score)) {
                    best = MetadataMatch(
                        title = trackName,
                        artist = artistName,
                        artworkUrl = artHd,
                        coverFallbacks = emptyList(),
                        durationMs = dur,
                        score = score,
                        fromExtractedPair = pair.extractedFromTitle
                    )
                }
            }
            best
        }.getOrNull()
    }

    private fun searchDeezer(
        pair: SearchPair,
        targetDurationMs: Long,
        allowVariants: Boolean,
        onScoreSeen: (Int) -> Unit
    ): MetadataMatch? {
        val term = listOf(pair.title, pair.artist).filter { it.isNotBlank() }.joinToString(" ")
        if (term.isBlank()) return null

        val body = httpGetText("https://api.deezer.com/search?q=${encode(term)}&limit=20")
            ?: return null

        val minScore = if (pair.titleOnly) MIN_TITLE_ONLY_SCORE else MIN_VALID_SCORE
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
                val score = scoreCandidate(pair, targetDurationMs, allowVariants, trackName, artistName, durMs)
                onScoreSeen(score)
                if (score >= minScore && (best == null || score > best.score)) {
                    best = MetadataMatch(
                        title = trackName,
                        artist = artistName,
                        artworkUrl = coverUrl,
                        coverFallbacks = emptyList(),
                        durationMs = durMs,
                        score = score,
                        fromExtractedPair = pair.extractedFromTitle
                    )
                }
            }
            best
        }.getOrNull()
    }

    private fun searchMusicBrainz(
        pair: SearchPair,
        targetDurationMs: Long,
        allowVariants: Boolean,
        onScoreSeen: (Int) -> Unit
    ): MetadataMatch? {
        if (pair.title.isBlank()) return null
        val safeTitle = pair.title.replace("\"", "")
        val query = buildString {
            append("recording:\"").append(safeTitle).append("\"")
            if (pair.artist.isNotBlank()) {
                val safeArtist = pair.artist.replace("\"", "")
                append(" AND artist:\"").append(safeArtist).append("\"")
            }
        }
        val body = httpGetText("https://musicbrainz.org/ws/2/recording/?query=${encode(query)}&fmt=json&limit=10")
            ?: return null

        val minScore = if (pair.titleOnly) MIN_TITLE_ONLY_SCORE else MIN_VALID_SCORE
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
                val releases = obj.optJSONArray("releases")
                val coverUrls = buildList {
                    if (releases != null) {
                        for (r in 0 until minOf(releases.length(), 3)) {
                            val relId = releases.optJSONObject(r)?.optString("id")?.trim()
                            if (!relId.isNullOrBlank()) {
                                add("https://coverartarchive.org/release/$relId/front-500")
                            }
                        }
                    }
                }
                val score = scoreCandidate(pair, targetDurationMs, allowVariants, trackName, artistName, durMs)
                onScoreSeen(score)
                if (score >= minScore && (best == null || score > best.score)) {
                    best = MetadataMatch(
                        title = trackName,
                        artist = artistName,
                        artworkUrl = coverUrls.firstOrNull(),
                        coverFallbacks = coverUrls.drop(1),
                        durationMs = durMs,
                        score = score,
                        fromExtractedPair = pair.extractedFromTitle
                    )
                }
            }
            best
        }.getOrNull()
    }

    private fun scoreCandidate(
        pair: SearchPair,
        targetDurationMs: Long,
        allowVariants: Boolean,
        candTitle: String,
        candArtist: String,
        candDurationMs: Long
    ): Int {
        val qt = normalizeForMatch(pair.title)
        val ct = normalizeForMatch(candTitle)
        val qtCompact = qt.replace(" ", "")
        val ctCompact = ct.replace(" ", "")
        if (qtCompact.isEmpty() || ctCompact.isEmpty()) return 0

        // Tìm theo tên bài đơn lẻ: bắt buộc thời lượng khớp sát (±18 giây) để tránh bắt nhầm bài khác
        if (pair.titleOnly && targetDurationMs > 0L) {
            if (candDurationMs <= 0L || abs(candDurationMs - targetDurationMs) > TITLE_ONLY_MAX_DUR_DIFF_MS) {
                return 0
            }
        }

        var score = 0
        score += when {
            qtCompact == ctCompact -> 50
            ctCompact.contains(qtCompact) || qtCompact.contains(ctCompact) -> {
                if (pair.titleOnly) 32 else 36
            }
            isLikelyCjk(qtCompact + ctCompact) -> (charBigramOverlap(qtCompact, ctCompact) * 40).toInt()
            else -> (tokenOverlapRatio(qt, ct) * 35).toInt()
        }

        // Phạt nặng bản Karaoke / Instrumental / TV Size / Cover nếu file gốc không phải bản đó
        if (!allowVariants && variantNoiseRegex.containsMatchIn(candTitle)) {
            score -= 40
        }

        val qa = normalizeForMatch(pair.artist)
        val ca = normalizeForMatch(candArtist)
        val qaCompact = qa.replace(" ", "")
        val caCompact = ca.replace(" ", "")

        if (qaCompact.isNotEmpty() && caCompact.isNotEmpty()) {
            when {
                qaCompact == caCompact -> score += 35
                caCompact.contains(qaCompact) || qaCompact.contains(caCompact) -> score += 26
                // Không phạt -20 khi khác hệ chữ (vd: Akari Kito vs 鬼頭明里)
                !isSameScript(qaCompact, caCompact) -> score += 0
                isLikelyCjk(qaCompact) -> {
                    val sim = charBigramOverlap(qaCompact, caCompact)
                    score += if (sim >= 0.4) (sim * 28).toInt() else -20
                }
                else -> {
                    val overlap = tokenOverlapRatio(qa, ca)
                    score += if (overlap > 0.0) (overlap * 22).toInt() else -20
                }
            }
        }

        if (targetDurationMs > 0L && candDurationMs > 0L) {
            val diff = abs(candDurationMs - targetDurationMs)
            score += when {
                diff <= 3_000L -> 35
                diff <= 8_000L -> 20
                diff <= 15_000L -> 10
                diff <= 25_000L -> 0
                diff > 40_000L -> -30
                else -> -10
            }
        }

        return score
    }

    private fun titleLooksDirty(rawTitle: String): Boolean {
        if (junkPrefixRegex.containsMatchIn(rawTitle) ||
            junkBracketRegex.containsMatchIn(rawTitle) ||
            rawTitle.contains('(') || rawTitle.contains('[') ||
            rawTitle.contains('（') || rawTitle.contains('［') ||
            rawTitle.contains('【') || rawTitle.contains('｜') ||
            rawTitle.contains('|') || rawTitle.contains('／')
        ) {
            return true
        }
        val normalized = dashNormalizeRegex.replace(rawTitle, " - ")
        return normalized.contains(" - ")
    }

    private fun artistLooksLikeChannel(rawArtist: String): Boolean {
        if (rawArtist.isBlank() || rawArtist.equals(UNKNOWN_ARTIST, ignoreCase = true)) return false
        return rawArtist.contains('/') ||
            rawArtist.contains('／') ||
            artistNoiseRegex.containsMatchIn(rawArtist)
    }

    private fun isGenericNoiseWord(text: String): Boolean {
        val low = text.trim().lowercase(Locale.US)
        return low in setOf("official", "mv", "m/v", "music video", "audio", "lyric", "lyrics", "video", "hd", "hq")
    }

    private fun isLikelyCjk(text: String): Boolean = cjkRegex.containsMatchIn(text)

    private fun isSameScript(a: String, b: String): Boolean = isLikelyCjk(a) == isLikelyCjk(b)

    private fun cleanText(input: String): String {
        return input
            .replace('\u00A0', ' ')
            .replace('\u3000', ' ')
            .replace('_', ' ')
            .let { dashNormalizeRegex.replace(it, " - ") }
            .let { junkPrefixRegex.replace(it, "") }
            .let { junkBracketRegex.replace(it, "") }
            .let { trackNumberPrefixRegex.replace(it, "") }
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
    }

    private fun stripAllBrackets(input: String): String {
        var cur = input
        repeat(4) {
            val next = anyBracketRegex.replace(cur, " ")
            if (next == cur) return@repeat
            cur = next
        }
        // Xử lý cả ngoặc mở bị cắt cụt (vd: "Tiny Light - Akari Kito ( Toilet...")
        val openTrimmed = trailingOpenBracketRegex.replace(cur, " ").trim()
        if (openTrimmed.length >= 2) {
            cur = openTrimmed
        }
        val cleaned = bracketCharsOnlyRegex.replace(cur, " ")
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
        return cleaned.ifBlank { input.trim() }
    }

    private fun cleanArtistText(input: String): String {
        return artistNoiseRegex.replace(stripAllBrackets(input), " ")
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
    }

    private fun normalizeForMatch(input: String): String {
        return nonWordRegex.replace(input.lowercase(Locale.getDefault()), " ")
            .let { multiSpaceRegex.replace(it, " ") }
            .trim()
    }

    private fun normalizeCompact(input: String): String = normalizeForMatch(input).replace(" ", "")

    private fun tokenOverlapRatio(a: String, b: String): Double {
        val sa = a.split(' ').filter { it.isNotBlank() }.toSet()
        val sb = b.split(' ').filter { it.isNotBlank() }.toSet()
        if (sa.isEmpty() || sb.isEmpty()) return 0.0
        val common = sa.intersect(sb).size
        return common.toDouble() / minOf(sa.size, sb.size).toDouble()
    }

    private fun charBigramOverlap(a: String, b: String): Double {
        if (a.length < 2 || b.length < 2) return if (a == b) 1.0 else 0.0
        val sa = (0 until a.length - 1).map { a.substring(it, it + 2) }.toSet()
        val sb = (0 until b.length - 1).map { b.substring(it, it + 2) }.toSet()
        if (sa.isEmpty() || sb.isEmpty()) return 0.0
        return sa.intersect(sb).size.toDouble() / minOf(sa.size, sb.size).toDouble()
    }

    private fun fetchLyrics(
        title: String,
        artist: String,
        durationMs: Long,
        titleOnly: Boolean
    ): String? {
        if (title.isBlank()) return null

        if (artist.isNotBlank()) {
            val directParams = buildString {
                append("track_name=").append(encode(title))
                append("&artist_name=").append(encode(artist))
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
        }

        val query = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        val searchBody = httpGetText("https://lrclib.net/api/search?q=${encode(query)}") ?: return null
        val qtCompact = normalizeCompact(title)

        return runCatching {
            val array = JSONArray(searchBody)
            if (array.length() == 0) return null

            var bestSynced: String? = null
            var bestSyncedDiff = Long.MAX_VALUE
            var bestPlain: String? = null
            var bestPlainDiff = Long.MAX_VALUE

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val itemTitleCompact = normalizeCompact(obj.optString("trackName"))
                val itemDurMs = (obj.optDouble("duration", 0.0) * 1000.0).toLong()
                val diff = if (durationMs > 0L && itemDurMs > 0L) {
                    abs(itemDurMs - durationMs)
                } else {
                    0L
                }

                // Khóa an toàn để truy vấn title-only không kéo nhầm lời bài khác
                val titleOk = itemTitleCompact == qtCompact ||
                    itemTitleCompact.contains(qtCompact) ||
                    qtCompact.contains(itemTitleCompact)
                if (!titleOk) continue
                if (titleOnly && durationMs > 0L && (itemDurMs <= 0L || diff > LYRIC_MAX_DUR_DIFF_MS)) {
                    continue
                }
                if (!titleOnly && durationMs > 0L && itemDurMs > 0L && diff > 25_000L) {
                    continue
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
