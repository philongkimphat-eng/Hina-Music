package com.localmusic.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

data class SyncedLyricLine(
    val timeMs: Long,
    val text: String
)

data class EnrichOutcome(
    val updated: Boolean,
    val coverUpdated: Boolean = false,
    val lyricsUpdated: Boolean = false,
    val suggestedTag: String? = null,
    val sourceName: String? = null
)

data class LinkMetadataResult(
    val title: String,
    val artist: String,
    val coverBytes: ByteArray?,
    val suggestedTag: String? = null,
    val sourceName: String
)

object MetadataFetcher {

    private const val USER_AGENT = "LocalMusicPlayer/0.3.1 (Android)"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000

    private val NOISE_PREFIXES = listOf(
        Regex("^(?:y2mate\\.com|y2meta\\.com|yt1s\\.com|ssyoutube\\.com|savefrom\\.net)\\s*[-–—_:]+\\s*", RegexOption.IGNORE_CASE),
        Regex("^\\[(?:official|mv|pv|hd|hq|4k|lyrics?|audio|vietsub|engsub)[^\\]]*\\]\\s*", RegexOption.IGNORE_CASE),
        Regex("^(?:bgm|ost)\\s*[-–—_:]+\\s*", RegexOption.IGNORE_CASE)
    )

    private val NOISE_SUFFIXES = listOf(
        Regex("\\s*\\((?:official\\s*(?:music\\s*)?video|official\\s*audio|lyric\\s*video|lyrics?|mv|pv|hd|hq|4k|full\\s*ver\\.?|tv\\s*size|short\\s*ver\\.?|vietsub|engsub|color\\s*coded|audio)[^)]*\\)", RegexOption.IGNORE_CASE),
        Regex("\\s*\\[(?:official\\s*(?:music\\s*)?video|official\\s*audio|lyric\\s*video|lyrics?|mv|pv|hd|hq|4k|full\\s*ver\\.?|tv\\s*size|short\\s*ver\\.?|vietsub|engsub|color\\s*coded|audio)[^\\]]*\\]", RegexOption.IGNORE_CASE),
        Regex("\\s*【[^】]*(?:mv|pv|official|full|ver|lyrics?|オリジナル|楽曲)[^】]*】", RegexOption.IGNORE_CASE),
        Regex("\\s*[-–—|]\\s*(?:official\\s*(?:music\\s*)?video|official\\s*audio|lyrics?|mv|full\\s*ver\\.?)$", RegexOption.IGNORE_CASE)
    )

    private val LRC_LINE_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\](.*)")

    private val KNOWN_ARTIST_PREFIXES = listOf(
        "YOASOBI", "DAOKO", "DEAMN", "MY FIRST STORY", "Ado", "Eve", "Yorushika",
        "Kenshi Yonezu", "米津玄師", "LiSA", "Aimer", "SawanoHiroyuki", "ReoNa",
        "ZUTOMAYO", "ずっと真夜中でいいのに", "King Gnu", "Fujii Kaze", "Vaundy",
        "Mitski", "Kana Hanazawa", "花澤香菜", "Lucia", "Mitsukiyo", "KARUT", "Nor"
    )

    fun needsEnrich(track: Track, coverExists: Boolean, lyricsExists: Boolean): Boolean {
        val unknownArtist = track.artist.isBlank() || track.artist.equals("Không rõ nghệ sĩ", ignoreCase = true)
        val hasNoise = track.title.contains("y2mate", ignoreCase = true) ||
            track.title.contains("y2meta", ignoreCase = true)
        return !coverExists || !lyricsExists || unknownArtist || hasNoise
    }

    /**
     * Tự động đoán thể loại nhạc dựa trên tên bài, nghệ sĩ và genre từ iTunes API
     * để gắn trực tiếp vào bộ lọc của LocalMusic.
     */
    fun inferMoodTag(title: String, artist: String, apiGenre: String? = null): String? {
        val combined = "$title $artist ${apiGenre.orEmpty()}".lowercase(Locale.ROOT)
        return when {
            combined.contains("blue archive") ||
                combined.contains("mitsukiyo") ||
                combined.contains("karut") ||
                combined.contains("decagrammaton") ||
                combined.contains("schale") ||
                combined.contains("kivotos") ||
                combined.contains("abydos") ||
                combined.contains("gehenna") ||
                combined.contains("millennium") ||
                combined.contains("trinity") ||
                combined.contains("hina") -> "Blue Archive"

            combined.contains("phonk") ||
                combined.contains("drift") ||
                combined.contains("cowbell") -> "Phonk"

            combined.contains("lo-fi") ||
                combined.contains("lofi") ||
                combined.contains("study") ||
                combined.contains("coffee for your head") -> "Lo-fi"

            combined.contains("edm") ||
                combined.contains("deamn") ||
                combined.contains("house") ||
                combined.contains("dubstep") ||
                combined.contains("electronic") ||
                combined.contains("dance") ||
                combined.contains("techno") ||
                combined.contains("remix") ||
                combined.contains("dj") -> "EDM"

            combined.contains("anime") ||
                combined.contains("yoasobi") ||
                combined.contains("daoko") ||
                combined.contains("renai circulation") ||
                combined.contains("my first story") ||
                combined.contains("lisa") ||
                combined.contains("aimer") ||
                combined.contains("j-pop") ||
                combined.contains("jpop") ||
                combined.contains("ost") ||
                combined.contains("opening") ||
                combined.contains("ending") ||
                combined.contains("op ") ||
                combined.contains("ed ") ||
                containsCjk(title) -> "Anime"

            combined.contains("chill") ||
                combined.contains("relax") ||
                combined.contains("acoustic") ||
                combined.contains("ambient") ||
                combined.contains("piano") ||
                combined.contains("bgm") -> "Chill"

            combined.contains("focus") ||
                combined.contains("instrumental") ||
                combined.contains("soundtrack") -> "Focus"

            combined.contains("pop") -> "Pop"
            else -> null
        }
    }

    suspend fun enrichTrack(
        vault: MusicVault,
        track: Track,
        forceRefresh: Boolean = false
    ): EnrichOutcome = withContext(Dispatchers.IO) {
        val coverExists = vault.coverFile(track)?.exists() == true
        val lyricsExists = vault.lyricsFile(track)?.exists() == true

        val parsed = parseCleanTitleArtist(track.title, track.artist)
        val queries = buildSearchQueries(parsed.first, parsed.second, track.title)

        var bestTitle: String? = null
        var bestArtist: String? = null
        var bestCoverUrl: String? = null
        var bestGenre: String? = null
        var bestDurationMs: Long = track.durationMs

        // 1) Tìm trên iTunes Search API với nhiều biến thể (Romaji, CJK, tên đã tách y2mate)
        if (forceRefresh || !coverExists || track.artist.equals("Không rõ nghệ sĩ", ignoreCase = true) || track.title.contains("y2mate", ignoreCase = true)) {
            for (q in queries) {
                val hit = searchItunes(q, track.durationMs)
                if (hit != null) {
                    bestTitle = hit.title
                    bestArtist = hit.artist
                    bestCoverUrl = hit.artworkUrl
                    bestGenre = hit.genre
                    if (hit.durationMs > 0L) bestDurationMs = hit.durationMs
                    break
                }
            }
        }

        val targetTitle = bestTitle ?: parsed.first
        val targetArtist = bestArtist ?: parsed.second

        var coverBytes: ByteArray? = null
        var coverUpdated = false
        if ((forceRefresh || !coverExists) && !bestCoverUrl.isNullOrBlank()) {
            coverBytes = httpGetBytes(bestCoverUrl)
            coverUpdated = coverBytes != null
        }

        // 2) Tìm lời bài hát đồng bộ .lrc trên LRCLIB
        var lyricsText: String? = null
        var lyricsUpdated = false
        if (forceRefresh || !lyricsExists) {
            lyricsText = searchLrclib(targetTitle, targetArtist, bestDurationMs)
                ?: if (targetTitle != parsed.first) searchLrclib(parsed.first, parsed.second, track.durationMs) else null
            lyricsUpdated = !lyricsText.isNullOrBlank()
        }

        val suggestedTag = inferMoodTag(
            title = targetTitle,
            artist = targetArtist,
            apiGenre = bestGenre
        )

        val shouldRename = (bestTitle != null && bestArtist != null) && (
            forceRefresh ||
                track.artist.equals("Không rõ nghệ sĩ", ignoreCase = true) ||
                track.title.contains("y2mate", ignoreCase = true) ||
                track.title.contains("y2meta", ignoreCase = true)
            )

        if (shouldRename || coverUpdated || lyricsUpdated) {
            vault.updateTrackMetadata(
                trackId = track.id,
                newTitle = if (shouldRename) targetTitle else null,
                newArtist = if (shouldRename) targetArtist else null,
                coverBytes = coverBytes,
                lyricsText = lyricsText
            )
            return@withContext EnrichOutcome(
                updated = true,
                coverUpdated = coverUpdated,
                lyricsUpdated = lyricsUpdated,
                suggestedTag = suggestedTag,
                sourceName = if (bestCoverUrl != null) "iTunes" else "LRCLIB"
            )
        }

        EnrichOutcome(
            updated = false,
            suggestedTag = suggestedTag
        )
    }

    suspend fun applyLinkMetadata(
        vault: MusicVault,
        track: Track,
        rawUrl: String
    ): Result<LinkMetadataResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = rawUrl.trim()
            val encoded = URLEncoder.encode(cleanUrl, "UTF-8")
            val isSoundCloud = cleanUrl.contains("soundcloud.com", ignoreCase = true)
            val oembedUrl = if (isSoundCloud) {
                "https://soundcloud.com/oembed?format=json&url=$encoded"
            } else {
                "https://www.youtube.com/oembed?format=json&url=$encoded"
            }

            val rawJson = httpGetString(oembedUrl)
                ?: error("Không thể kết nối tới link này")
            val json = JSONObject(rawJson)
            val rawTitle = json.optString("title").trim()
            val rawAuthor = json.optString("author_name").trim()
            val thumbUrl = json.optString("thumbnail_url").trim()
                .replace("hqdefault.jpg", "maxresdefault.jpg")

            val (parsedTitle, parsedArtist) = parseCleanTitleArtist(rawTitle, rawAuthor)
            var coverBytes = if (thumbUrl.isNotBlank()) httpGetBytes(thumbUrl) else null
            if (coverBytes == null && thumbUrl.contains("maxresdefault.jpg")) {
                coverBytes = httpGetBytes(thumbUrl.replace("maxresdefault.jpg", "hqdefault.jpg"))
            }

            vault.updateTrackMetadata(
                trackId = track.id,
                newTitle = parsedTitle.ifBlank { rawTitle },
                newArtist = parsedArtist.ifBlank { rawAuthor.ifBlank { "Không rõ nghệ sĩ" } },
                coverBytes = coverBytes
            )

            LinkMetadataResult(
                title = parsedTitle.ifBlank { rawTitle },
                artist = parsedArtist.ifBlank { rawAuthor },
                coverBytes = coverBytes,
                suggestedTag = inferMoodTag(parsedTitle, parsedArtist),
                sourceName = if (isSoundCloud) "SoundCloud" else "YouTube"
            )
        }
    }

    fun parseLrc(raw: String): List<SyncedLyricLine> {
        val result = mutableListOf<SyncedLyricLine>()
        raw.lineSequence().forEach { line ->
            val match = LRC_LINE_REGEX.find(line.trim()) ?: return@forEach
            val min = match.groupValues[1].toLongOrNull() ?: return@forEach
            val sec = match.groupValues[2].toLongOrNull() ?: return@forEach
            val fracStr = match.groupValues[3]
            val msPart = when (fracStr.length) {
                0 -> 0L
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                else -> (fracStr.take(3).toLongOrNull() ?: 0L)
            }
            val lyric = match.groupValues[4].trim()
            if (lyric.isNotEmpty()) {
                result.add(SyncedLyricLine(timeMs = min * 60_000L + sec * 1_000L + msPart, text = lyric))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun parseCleanTitleArtist(rawTitle: String, rawArtist: String): Pair<String, String> {
        var t = rawTitle
            .replace(Regex("\\.(?:mp3|m4a|flac|wav|ogg|aac)$", RegexOption.IGNORE_CASE), "")
            .trim()
        for (rx in NOISE_PREFIXES) t = rx.replace(t, "")
        for (rx in NOISE_SUFFIXES) t = rx.replace(t, "")
        t = t.replace(Regex("\\s+"), " ").trim()

        // Tách ranh giới chữ Latin dính liền chữ Nhật/Hàn/Trung (VD: YOASOBIアイドル -> YOASOBI アイドル)
        val spaced = separateLatinAndCjk(t)

        var artist = if (rawArtist.equals("Không rõ nghệ sĩ", ignoreCase = true)) "" else rawArtist.trim()
        var title = spaced

        if (artist.isBlank()) {
            // 1) Thử tách bằng dấu gạch ngang
            val dashParts = spaced.split(Regex("\\s+[-–—]\\s+"), limit = 2)
            if (dashParts.size == 2 && dashParts[0].length in 2..40 && dashParts[1].isNotBlank()) {
                artist = dashParts[0].trim()
                title = dashParts[1].trim()
            } else {
                // 2) Thử nhận diện nghệ sĩ nổi tiếng đứng đầu tên file (VD: DEAMN Drive My Car)
                val matched = KNOWN_ARTIST_PREFIXES.firstOrNull { prefix ->
                    spaced.startsWith("$prefix ", ignoreCase = true)
                }
                if (matched != null) {
                    artist = matched
                    title = spaced.substring(matched.length).trim()
                }
            }
        }

        return title.ifBlank { rawTitle.trim() } to artist.ifBlank { "Không rõ nghệ sĩ" }
    }

    private fun buildSearchQueries(title: String, artist: String, rawTitle: String): List<String> {
        val list = linkedSetOf<String>()
        val cleanArtist = if (artist.equals("Không rõ nghệ sĩ", ignoreCase = true)) "" else artist

        if (cleanArtist.isNotBlank() && title.isNotBlank()) {
            list.add("$cleanArtist $title")
        }
        if (title.isNotBlank()) list.add(title)

        // Biến thể chỉ lấy phần Latin/Romaji (VD: "Renai Circulation")
        val latinOnly = title.replace(Regex("[\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}]+"), " ")
            .replace(Regex("\\s+"), " ").trim()
        if (latinOnly.length >= 3 && !latinOnly.equals(title, ignoreCase = true)) {
            if (cleanArtist.isNotBlank()) list.add("$cleanArtist $latinOnly")
            list.add(latinOnly)
        }

        // Biến thể chỉ lấy phần CJK (VD: "アイドル", "打上花火")
        val cjkOnly = Regex("[\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}]{2,}")
            .findAll(separateLatinAndCjk(rawTitle))
            .joinToString(" ") { it.value }
            .trim()
        if (cjkOnly.isNotBlank()) {
            if (cleanArtist.isNotBlank()) list.add("$cleanArtist $cjkOnly")
            list.add(cjkOnly)
        }

        return list.filter { it.length >= 2 }.take(6)
    }

    private fun separateLatinAndCjk(input: String): String {
        val step1 = input.replace(
            Regex("([A-Za-z0-9])([\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}])"),
            "$1 $2"
        )
        return step1.replace(
            Regex("([\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}])([A-Za-z0-9])"),
            "$1 $2"
        ).replace(Regex("\\s+"), " ").trim()
    }

    private fun containsCjk(text: String): Boolean {
        return Regex("[\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}]").containsMatchIn(text)
    }

    private data class ItunesHit(
        val title: String,
        val artist: String,
        val artworkUrl: String?,
        val genre: String?,
        val durationMs: Long
    )

    private fun searchItunes(query: String, targetDurationMs: Long): ItunesHit? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        // Tìm ưu tiên cả JP lẫn US để bao phủ tốt nhạc Anime/J-Pop lẫn Âu Mỹ
        val endpoints = listOf(
            "https://itunes.apple.com/search?term=$encoded&entity=song&limit=6",
            "https://itunes.apple.com/search?term=$encoded&entity=song&country=JP&limit=6"
        )
        for (url in endpoints) {
            val raw = httpGetString(url) ?: continue
            val results = runCatching { JSONObject(raw).optJSONArray("results") }.getOrNull() ?: continue
            var best: ItunesHit? = null
            var bestDiff = Long.MAX_VALUE
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val trackName = obj.optString("trackName").trim()
                val artistName = obj.optString("artistName").trim()
                if (trackName.isBlank()) continue
                val durMs = obj.optLong("trackTimeMillis", 0L)
                val diff = if (targetDurationMs > 0L && durMs > 0L) abs(durMs - targetDurationMs) else 0L
                // Nới nhẹ độ lệch thời lượng lên 45 giây để không loại oan bản có intro/outro YouTube
                if (targetDurationMs > 0L && durMs > 0L && diff > 45_000L) continue
                val art = obj.optString("artworkUrl100").trim()
                    .replace("100x100bb", "600x600bb")
                    .takeIf { it.isNotBlank() }
                val genre = obj.optString("primaryGenreName").trim().takeIf { it.isNotBlank() }
                if (diff < bestDiff) {
                    bestDiff = diff
                    best = ItunesHit(trackName, artistName, art, genre, durMs)
                }
            }
            if (best != null) return best
        }
        return null
    }

    private fun searchLrclib(title: String, artist: String, durationMs: Long): String? {
        val q = if (artist.isNotBlank() && !artist.equals("Không rõ nghệ sĩ", ignoreCase = true)) {
            "$artist $title"
        } else {
            title
        }
        val encoded = URLEncoder.encode(q, "UTF-8")
        val raw = httpGetString("https://lrclib.net/api/search?q=$encoded") ?: return null
        val arr = runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return null
        var fallbackPlain: String? = null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val synced = obj.optString("syncedLyrics").trim()
            val plain = obj.optString("plainLyrics").trim()
            val durSec = obj.optDouble("duration", 0.0)
            if (durationMs > 0L && durSec > 0.0) {
                val diffMs = abs((durSec * 1000.0).toLong() - durationMs)
                if (diffMs > 45_000L) continue
            }
            if (synced.isNotBlank()) return synced
            if (fallbackPlain == null && plain.isNotBlank()) fallbackPlain = plain
        }
        return fallbackPlain
    }

    private fun httpGetString(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun httpGetBytes(urlStr: String): ByteArray? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val r = input.read(buf)
                    if (r == -1) break
                    out.write(buf, 0, r)
                }
                out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
