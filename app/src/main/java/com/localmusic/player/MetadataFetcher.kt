package com.localmusic.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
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
    val sourceName: String? = null,
    val debugHint: String? = null
)

data class LinkMetadataResult(
    val title: String,
    val artist: String,
    val coverBytes: ByteArray?,
    val suggestedTag: String? = null,
    val lyricsUpdated: Boolean = false,
    val sourceName: String
)

object MetadataFetcher {

    private const val USER_AGENT = "LocalMusicPlayer/0.3.3 (Android)"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000

    private val CJK_PATTERN = Regex("[\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}]")
    private val KANA_PATTERN = Regex("[\\p{IsHiragana}\\p{IsKatakana}]")
    private val LATIN_TO_CJK = Regex("([A-Za-z0-9])([\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}])")
    private val CJK_TO_LATIN = Regex("([\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}])([A-Za-z0-9])")
    private val CJK_MV_GLUED = Regex(
        "([\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}])(?:MUSIC\\s*VIDEO|OFFICIAL\\s*VIDEO|MV|PV)(?=[A-Za-z\\s\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}]|$)",
        RegexOption.IGNORE_CASE
    )
    private val QUOTE_REGEX = Regex("[「『]([^」』]{1,45})[」』]")
    private val LRC_LINE_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?\\](.*)")

    private val NOISE_PREFIXES = listOf(
        Regex("^(?:y2mate\\.(?:com|is|bz|mx|nu|gg|lol|ink)|y2meta\\.(?:com|is|app)|yt1s\\.(?:com|ltd)|ytmp3\\.(?:cc|nu)|ssyoutube\\.com|savefrom\\.net|snaptik\\.app)\\s*[-–—_:|\\s]*\\s*", RegexOption.IGNORE_CASE),
        Regex("^\\[(?:official|mv|pv|hd|hq|4k|lyrics?|audio|vietsub|engsub|original\\s*mv|amv)[^\\]]*\\]\\s*", RegexOption.IGNORE_CASE),
        Regex("^【[^】]*(?:mv|pv|official|original|full|ver|lyrics?|オリジナル|楽曲|公式|歌ってみた|covered|東方|touhou)[^】]*】\\s*", RegexOption.IGNORE_CASE),
        Regex("^(?:amv\\s*)?lyrics?\\s*vietsub\\s*[-–—_:|\\s]*", RegexOption.IGNORE_CASE),
        Regex("^(?:vietsub|engsub)\\s*[-–—_:|\\s]*", RegexOption.IGNORE_CASE),
        Regex("^(?:bgm|ost)\\s*[-–—_:]+\\s*", RegexOption.IGNORE_CASE),
        Regex("^公式\\s*")
    )

    private val BRACKET_NOISE = listOf(
        Regex("\\s*\\((?:official\\s*(?:music\\s*)?video|official\\s*audio|lyric\\s*video|lyrics?|mv|pv|hd|hq|4k|full\\s*ver\\.?|tv\\s*size|short\\s*ver\\.?|vietsub|engsub|color\\s*coded|audio|320\\s*kbps|128\\s*kbps|sped\\s*up|speed\\s*up|slowed(?:\\s*\\+?\\s*reverb)?|reverb|bass\\s*boosted|explicit|clean|remaster(?:ed)?|hd\\s*audio|hq\\s*audio|nightcore|extended[^)]*)[^)]*\\)", RegexOption.IGNORE_CASE),
        Regex("\\s*\\[(?:official\\s*(?:music\\s*)?video|official\\s*audio|lyric\\s*video|lyrics?|mv|pv|hd|hq|4k|full\\s*ver\\.?|tv\\s*size|short\\s*ver\\.?|vietsub|engsub|color\\s*coded|audio|320\\s*kbps|128\\s*kbps|sped\\s*up|speed\\s*up|slowed(?:\\s*\\+?\\s*reverb)?|reverb|bass\\s*boosted|explicit|clean|remaster(?:ed)?|nightcore|extended[^\\]]*)[^\\]]*\\]", RegexOption.IGNORE_CASE),
        Regex("\\s*【[^】]*(?:mv|pv|official|full|ver|lyrics?|オリジナル|楽曲|公式|歌ってみた|vietsub|engsub|日本語|歌詞|covered|tv|op|ed|アニメ)[^】]*】", RegexOption.IGNORE_CASE)
    )

    // Bóc từ khóa rác ngay cả khi y2mate đã xóa ngoặc () / []
    private val BARE_NOISE = listOf(
        Regex("\\b(?:official\\s*music\\s*video|official\\s*lyric\\s*video|official\\s*lyrics?\\s*video|official\\s*video|official\\s*audio|official\\s*mv|music\\s*video|lyric\\s*video|audio\\s*official|lyrics?\\s*vietsub|amv\\s*lyrics?\\s*vietsub|vietsub(?:\\s*\\+\\s*lyrics?)?|engsub|sped\\s*up|speed\\s*up|spedup|ultra\\s*slowed|super\\s*slowed|slowed\\s*and\\s*reverb|slowed\\s*\\+\\s*reverb|slowed|reverb|nightcore|bass\\s*boosted|full\\s*ver(?:sion)?|tv\\s*size|short\\s*ver(?:sion)?|color\\s*coded|320\\s*kbps|128\\s*kbps|mp3|hd\\s*audio|hq\\s*audio|explicit|lyrics?|lyric|mv|pv|amv|cover)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:19|20)\\d{2}\\s*ver\\.?\\b", RegexOption.IGNORE_CASE),
        Regex("\\s*歌ってみた\\s*"),
        Regex("\\s*歌詞付き\\s*"),
        Regex("\\s*公式\\s*")
    )

    private val BAD_CANDIDATE_TERMS = listOf(
        "karaoke", "tribute", "music box", "8-bit", "8 bit", "lullaby",
        "made famous", "ringtone", "piano cover", "instrumental version",
        "cover by", "in the style of"
    )

    // Sắp xếp dài trước để khớp chính xác nhất
    private val KNOWN_ARTISTS = listOf(
        "ずっと真夜中でいいのに。", "ずっと真夜中でいいのに", "ZUTOMAYO",
        "MY FIRST STORY", "YOASOBI", "DAOKO", "DEAMN",
        "Kenshi Yonezu", "米津玄師", "ロクデナシ", "Rokudenashi",
        "Katy Perry", "Lady Gaga", "Eminem", "Alan Walker", "TheFatRat",
        "Fall Out Boy", "Panic! At The Disco", "Unknown Brain",
        "Rob Gasser", "KUTE x Razihel", "KUTE", "Razihel",
        "Raven & Kreyn", "Raven and Kreyn", "Toby Fox",
        "Kana Hanazawa", "花澤香菜", "SawanoHiroyuki", "ReoNa",
        "LiSA", "Aimer", "Ado", "Eve", "Yorushika", "なとり", "natori",
        "King Gnu", "Fujii Kaze", "Vaundy", "Mitski", "Lucia",
        "DJ OKAWARI", "Mitsukiyo", "KARUT", "Nor", "Indila",
        "Rammstein", "The Walters", "CAPSULE", "FIFTY FIFTY", "Powfu",
        "C418", "Lamp", "ウォルピスカーター", "ダズビー", "DAZBEE",
        "霜月はるか", "未来古代楽団", "傘村トータ", "Blue Archive", "xi", "XI", "Ghost"
    ).sortedByDescending { it.length }

    private val JP_HINT_ARTISTS = listOf(
        "zutomayo", "yoasobi", "daoko", "my first story", "ado", "eve",
        "yorushika", "kenshi yonezu", "lisa", "aimer", "reona", "natori",
        "rokudenashi", "renai circulation", "dazbee", "lucia", "capsule",
        "lamp", "touhou", "beastars", "evangelion", "senbonzakura", "mitsukiyo",
        "karut", "kana hanazawa", "dj okawari", "servant of evil", "vocaloid"
    )

    // Ánh xạ bí danh JP <-> Romaji/EN để chấm điểm iTunes US/JP & Deezer chính xác
    private val ARTIST_ALIAS_GROUPS = listOf(
        setOf("zutomayo", "ずっと真夜中でいいのに", "ずっと真夜中でいいのに。"),
        setOf("kenshi yonezu", "米津玄師", "yonezu kenshi", "hachi"),
        setOf("rokudenashi", "ロクデナシ"),
        setOf("natori", "なとり"),
        setOf("kana hanazawa", "hanazawa kana", "花澤香菜", "nadeko sengoku", "千石撫子"),
        setOf("dazbee", "ダズビー"),
        setOf("wolpis carter", "ウォルピスカーター"),
        setOf("tota kasamura", "kasamura tota", "傘村トータ"),
        setOf("haruka shimotsuki", "霜月はるか"),
        setOf("touhou", "東方", "上海アリス幻樂団"),
        setOf("daoko", "ダヲコ")
    )

    fun needsEnrich(track: Track, coverExists: Boolean, lyricsExists: Boolean): Boolean {
        val unknownArtist = track.artist.isBlank() || track.artist.equals("Không rõ nghệ sĩ", ignoreCase = true)
        val hasNoise = hasDownloadNoise(track.title)
        return !coverExists || !lyricsExists || unknownArtist || hasNoise
    }

    private fun hasDownloadNoise(title: String): Boolean {
        val lower = title.lowercase(Locale.ROOT)
        return lower.contains("y2mate") ||
            lower.contains("y2meta") ||
            lower.contains("yt1s") ||
            lower.contains("ytmp3") ||
            title.contains("  ")
    }

    /**
     * Tự động đoán thể loại nhạc để gắn trực tiếp vào bộ lọc của LocalMusic.
     */
    fun inferMoodTag(title: String, artist: String, apiGenre: String? = null): String? {
        val combined = "$title $artist ${apiGenre.orEmpty()}".lowercase(Locale.ROOT)
        return when {
            combined.contains("blue archive") ||
                combined.contains("mitsukiyo") ||
                combined.contains("karut") ||
                combined.contains("decagrammaton") ||
                combined.contains("echoes of longing") ||
                combined.contains("schale") ||
                combined.contains("kivotos") ||
                combined.contains("abydos") ||
                combined.contains("gehenna") ||
                combined.contains("millennium") ||
                combined.contains("trinity") ||
                combined.contains("hina") -> "Blue Archive"

            combined.contains("phonk") ||
                combined.contains("montagem") ||
                combined.contains("vandela") ||
                combined.contains("karvenora") ||
                combined.contains("lovely bastards") ||
                combined.contains("cowbell") ||
                combined.contains("kute") ||
                combined.contains("nueki") ||
                combined.contains("tolchonov") ||
                combined.contains("wharoxmane") ||
                combined.contains("tekk") -> "Phonk"

            combined.contains("lo-fi") ||
                combined.contains("lofi") ||
                combined.contains("coffee for your head") ||
                combined.contains("powfu") ||
                combined.contains("c418") ||
                combined.contains("mice on venus") ||
                combined.contains("hatachi no koi") ||
                combined.contains("dj okawari") ||
                combined.contains("flower dance") ||
                (combined.contains("july") && combined.contains("somewhere")) -> "Lo-fi"

            // Kiểm tra Anime / J-Pop / Vocaloid / Touhou trước EDM & Pop để tránh bắt nhầm chữ "sped up" / "remix"
            combined.contains("zutomayo") ||
                combined.contains("ずっと真夜中でいいのに") ||
                combined.contains("yoasobi") ||
                combined.contains("daoko") ||
                combined.contains("米津玄師") ||
                combined.contains("ado") ||
                combined.contains("うっせぇわ") ||
                combined.contains("renai circulation") ||
                combined.contains("恋愛サーキュレーション") ||
                combined.contains("my first story") ||
                combined.contains("なとり") ||
                combined.contains("natori") ||
                combined.contains("ロクデナシ") ||
                combined.contains("rokudenashi") ||
                combined.contains("ただ声一つ") ||
                combined.contains("ウォルピスカーター") ||
                combined.contains("ダズビー") ||
                combined.contains("dazbee") ||
                combined.contains("lucia") ||
                combined.contains("霜月はるか") ||
                combined.contains("未来古代楽団") ||
                combined.contains("傘村トータ") ||
                combined.contains("東方") ||
                combined.contains("touhou") ||
                combined.contains("eosd") ||
                combined.contains("beastars") ||
                combined.contains("evangelion") ||
                combined.contains("エヴァンゲリオン") ||
                combined.contains("senbonzakura") ||
                combined.contains("千本桜") ||
                combined.contains("servant of evil") ||
                combined.contains("vocaloid") ||
                combined.contains("j-pop") ||
                combined.contains("jpop") ||
                combined.contains("anime") ||
                combined.contains("lisa") ||
                combined.contains("aimer") ||
                KANA_PATTERN.containsMatchIn(title) ||
                KANA_PATTERN.containsMatchIn(artist) -> "Anime"

            combined.contains("edm") ||
                combined.contains("alan walker") ||
                combined.contains("thefatrat") ||
                combined.contains("deamn") ||
                combined.contains("unknown brain") ||
                combined.contains("rob gasser") ||
                combined.contains("freedom dive") ||
                combined.contains("raven & kreyn") ||
                combined.contains("raven and kreyn") ||
                combined.contains("muse dash") ||
                combined.contains("nightcore") ||
                combined.contains("capsule") ||
                combined.contains("house") ||
                combined.contains("dubstep") ||
                combined.contains("electronic") ||
                combined.contains("dance") ||
                combined.contains("techno") ||
                combined.contains("ryukyuvania") ||
                combined.contains("tokyovania") -> "EDM"

            combined.contains("chill") ||
                combined.contains("relax") ||
                combined.contains("acoustic") ||
                combined.contains("ambient") ||
                combined.contains("piano") ||
                combined.contains("bgm") ||
                combined.contains("toby fox") ||
                combined.contains("pandora palace") ||
                combined.contains("가디언 테일즈") ||
                combined.contains("guardian tales") ||
                combined.contains("credens justitiam") ||
                combined.contains("sideralis") -> "Chill"

            combined.contains("eminem") ||
                combined.contains("katy perry") ||
                combined.contains("lady gaga") ||
                combined.contains("fall out boy") ||
                combined.contains("panic!") ||
                combined.contains("indila") ||
                combined.contains("fifty fifty") ||
                combined.contains("the walters") ||
                combined.contains("i love you so") ||
                combined.contains("rammstein") ||
                combined.contains("ghost") ||
                combined.contains("mary on a cross") ||
                combined.contains("pop") ||
                combined.contains("hip-hop") ||
                combined.contains("rap") ||
                combined.contains("rock") -> "Pop"

            combined.contains("focus") ||
                combined.contains("instrumental") ||
                combined.contains("soundtrack") -> "Focus"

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
        val queries = buildSearchQueries(parsed, track.title)
        val rawLower = track.title.lowercase(Locale.ROOT)
        val isSpeedEdit = rawLower.contains("sped up") ||
            rawLower.contains("speed up") ||
            rawLower.contains("spedup") ||
            rawLower.contains("slowed") ||
            rawLower.contains("nightcore")
        val preferJp = CJK_PATTERN.containsMatchIn(track.title) ||
            CJK_PATTERN.containsMatchIn(track.artist) ||
            JP_HINT_ARTISTS.any { rawLower.contains(it) || parsed.artist.lowercase(Locale.ROOT).contains(it) }

        var bestHit: RemoteTrackHit? = null
        var bestScore = Int.MIN_VALUE

        val needRemote = forceRefresh ||
            !coverExists ||
            track.artist.equals("Không rõ nghệ sĩ", ignoreCase = true) ||
            hasDownloadNoise(track.title)

        if (needRemote) {
            // 1) Tìm trên iTunes (tự ưu tiên store JP cho nhạc Nhật/Anime/Vocaloid, US cho Âu Mỹ)
            val countries = if (preferJp) listOf("JP", "US") else listOf("US", "JP")
            for (q in queries) {
                for (country in countries) {
                    val hits = searchItunesCandidates(q, country)
                    for (h in hits) {
                        val sc = scoreCandidate(h, parsed, track.title, track.durationMs, isSpeedEdit)
                        if (sc > bestScore) {
                            bestScore = sc
                            bestHit = h
                        }
                    }
                    if (bestScore >= 85) break
                }
                if (bestScore >= 85) break
            }

            // 2) Dự phòng Deezer API nếu iTunes không có ứng viên đạt ngưỡng
            if (bestScore < 50) {
                for (q in queries.take(4)) {
                    val hits = searchDeezerCandidates(q)
                    for (h in hits) {
                        val sc = scoreCandidate(h, parsed, track.title, track.durationMs, isSpeedEdit)
                        if (sc > bestScore) {
                            bestScore = sc
                            bestHit = h
                        }
                    }
                    if (bestScore >= 80) break
                }
            }
        }

        val acceptedHit = if (bestScore >= 45) bestHit else null
        val targetTitle = acceptedHit?.title ?: parsed.title
        val targetArtist = acceptedHit?.artist ?: parsed.artist

        var coverBytes: ByteArray? = null
        var coverUpdated = false
        if ((forceRefresh || !coverExists) && !acceptedHit?.artworkUrl.isNullOrBlank()) {
            coverBytes = httpGetBytes(acceptedHit!!.artworkUrl!!)
            coverUpdated = coverBytes != null
        }

        val suggestedTag = inferMoodTag(
            title = targetTitle,
            artist = targetArtist,
            apiGenre = acceptedHit?.genre
        )

        val shouldRename = acceptedHit != null && (
            forceRefresh ||
                track.artist.equals("Không rõ nghệ sĩ", ignoreCase = true) ||
                hasDownloadNoise(track.title)
            )

        var foundLyrics: String? = null
        if (forceRefresh || !lyricsExists) {
            foundLyrics = searchLrclib(
                title = targetTitle,
                artist = targetArtist,
                durationMs = track.durationMs,
                isSpeedEdit = isSpeedEdit
            )
            if (foundLyrics.isNullOrBlank() &&
                (targetTitle != parsed.title || targetArtist != parsed.artist)
            ) {
                foundLyrics = searchLrclib(
                    title = parsed.title,
                    artist = parsed.artist,
                    durationMs = track.durationMs,
                    isSpeedEdit = isSpeedEdit
                )
            }
            if (foundLyrics.isNullOrBlank() &&
                targetTitle.length >= 4 &&
                !targetArtist.equals("Không rõ nghệ sĩ", ignoreCase = true)
            ) {
                foundLyrics = searchLrclib(
                    title = targetTitle,
                    artist = "",
                    durationMs = track.durationMs,
                    isSpeedEdit = isSpeedEdit,
                    strictNoArtist = true
                )
            }
        }
        val lyricsUpdated = !foundLyrics.isNullOrBlank()

        if (shouldRename || coverUpdated || lyricsUpdated) {
            vault.updateTrackMetadata(
                trackId = track.id,
                newTitle = if (shouldRename) targetTitle else null,
                newArtist = if (shouldRename) targetArtist else null,
                coverBytes = coverBytes,
                lyricsContent = foundLyrics
            )
            return@withContext EnrichOutcome(
                updated = true,
                coverUpdated = coverUpdated,
                lyricsUpdated = lyricsUpdated,
                suggestedTag = suggestedTag,
                sourceName = acceptedHit?.sourceName ?: if (lyricsUpdated) "LRCLIB" else null
            )
        }

        val hint = when {
            needRemote && queries.isNotEmpty() && bestScore == Int.MIN_VALUE ->
                "Chưa tìm thấy bìa/lời cho '${queries.first().take(28)}'"
            needRemote && queries.isNotEmpty() ->
                "Chưa khớp '${queries.first().take(28)}' (điểm: $bestScore)"
            !lyricsExists ->
                "Chưa có lời .lrc cho '${targetTitle.take(28)}'"
            else ->
                "Tên file quá ngắn hoặc đã đầy đủ"
        }

        EnrichOutcome(
            updated = false,
            suggestedTag = suggestedTag,
            debugHint = hint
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

            val parsed = parseCleanTitleArtist(rawTitle, rawAuthor)
            var coverBytes = if (thumbUrl.isNotBlank()) httpGetBytes(thumbUrl) else null
            if (coverBytes == null && thumbUrl.contains("maxresdefault.jpg")) {
                coverBytes = httpGetBytes(thumbUrl.replace("maxresdefault.jpg", "hqdefault.jpg"))
            }

            val finalTitle = parsed.title.ifBlank { rawTitle }
            val finalArtist = parsed.artist.ifBlank { rawAuthor.ifBlank { "Không rõ nghệ sĩ" } }

            val hasLyrics = vault.lyricsFile(track)?.exists() == true
            val foundLyrics = if (!hasLyrics) {
                runCatching {
                    searchLrclib(title = finalTitle, artist = finalArtist, durationMs = track.durationMs)
                }.getOrNull()
            } else {
                null
            }
            val lyricsUpdated = !foundLyrics.isNullOrBlank()

            vault.updateTrackMetadata(
                trackId = track.id,
                newTitle = finalTitle,
                newArtist = finalArtist,
                coverBytes = coverBytes,
                lyricsContent = foundLyrics
            )

            LinkMetadataResult(
                title = finalTitle,
                artist = finalArtist,
                coverBytes = coverBytes,
                suggestedTag = inferMoodTag(finalTitle, finalArtist),
                lyricsUpdated = lyricsUpdated,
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

    private data class ParsedTrack(
        val title: String,
        val artist: String,
        val cleanedFull: String,
        val quoted: List<String>
    )

    private fun parseCleanTitleArtist(rawTitle: String, rawArtist: String): ParsedTrack {
        var t = rawTitle
            .replace(Regex("\\.(?:mp3|m4a|flac|wav|ogg|aac)$", RegexOption.IGNORE_CASE), "")
            .replace('_', ' ')
            .trim()
        for (rx in NOISE_PREFIXES) t = rx.replace(t, "").trim()
        for (rx in BRACKET_NOISE) t = rx.replace(t, " ")

        val quoted = QUOTE_REGEX.findAll(t).map { it.groupValues[1].trim() }.filter { it.isNotBlank() }.toList()

        t = CJK_MV_GLUED.replace(t, "$1 ")
        t = LATIN_TO_CJK.replace(t, "$1 $2")
        t = CJK_TO_LATIN.replace(t, "$1 $2")
        for (rx in BARE_NOISE) t = rx.replace(t, " ")
        t = t.trim().trim('-', '–', '—', '|', '/', '／', '・')

        val cleanedFull = t.replace(Regex("\\s+"), " ").trim()
        var artist = if (rawArtist.equals("Không rõ nghệ sĩ", ignoreCase = true)) "" else rawArtist.trim()
        var title = cleanedFull

        if (artist.isBlank()) {
            // 1) Tiêu đề trong 「...」 hoặc 『...』 (VD: ずっと真夜中でいいのに。『秒針を噛む』)
            if (quoted.isNotEmpty()) {
                val before = t.substringBefore('「').substringBefore('『')
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .trim('-', '–', '—', '。', '|', '／', ' ')
                if (before.length in 1..35) {
                    artist = before
                    title = quoted.first()
                }
            }

            // 2) Phân cách bằng dấu gạch ngang / gạch chéo
            if (artist.isBlank()) {
                val dashParts = cleanedFull.split(Regex("\\s+[-–—|／]\\s+"), limit = 2)
                if (dashParts.size == 2 && dashParts[0].length in 2..35 && dashParts[1].isNotBlank()) {
                    artist = dashParts[0].trim()
                    title = dashParts[1].trim()
                }
            }

            // 3) Khớp nghệ sĩ đứng đầu (không bắt buộc có dấu cách sau tên Nhật/Hàn/Trung)
            if (artist.isBlank()) {
                for (ka in KNOWN_ARTISTS) {
                    if (cleanedFull.startsWith(ka, ignoreCase = true)) {
                        val nextCh = cleanedFull.getOrNull(ka.length)
                        val isLatinKa = ka.all { it.isLetterOrDigit() || it == ' ' || it == '!' || it == '&' }
                        if (!isLatinKa || nextCh == null || nextCh in listOf(' ', '-', '–', '—', '/', '×', 'x', 'X')) {
                            val rest = cleanedFull.substring(ka.length)
                                .trimStart(' ', '.', '。', '・', '-', '–', '—', 'x', 'X', '×', '「', '『', '/')
                                .trimEnd(' ', '」', '』')
                            if (rest.length >= 2) {
                                artist = ka.trimEnd('。')
                                title = rest
                                break
                            }
                        }
                    }
                }
            }

            // 4) Phân cách bằng 2+ dấu cách (đặc sản của y2mate khi xóa dấu "-" trên YouTube)
            if (artist.isBlank()) {
                val dsParts = t.split(Regex("\\s{2,}"), limit = 2)
                if (dsParts.size == 2) {
                    val left = dsParts[0].replace(Regex("\\s+"), " ").trim()
                    val right = dsParts[1].replace(Regex("\\s+"), " ").trim()
                    if (left.length in 2..30 && right.length >= 2) {
                        val rightIsKnown = KNOWN_ARTISTS.any { it.equals(right, ignoreCase = true) }
                        if (rightIsKnown) {
                            artist = right
                            title = left
                        } else {
                            artist = left
                            title = right
                        }
                    }
                }
            }
        }

        // Gỡ tên nghệ sĩ collab dính đầu bài (VD: "DAOKO 米津玄師 打上花火" -> "打上花火")
        if (artist.equals("DAOKO", ignoreCase = true) && title.startsWith("米津玄師")) {
            val trimmed = title.removePrefix("米津玄師").trim(' ', '×', 'x', '・', '-')
            if (trimmed.length >= 2) title = trimmed
        }

        title = title
            .replace(Regex("\\bIm\\b"), "I'm")
            .replace(Regex("\\bDont\\b", RegexOption.IGNORE_CASE), "Don't")
            .replace(Regex("\\bCant\\b", RegexOption.IGNORE_CASE), "Can't")
            .replace(Regex("\\s+"), " ")
            .trim()

        return ParsedTrack(
            title = title.ifBlank { rawTitle.trim() },
            artist = artist.ifBlank { "Không rõ nghệ sĩ" },
            cleanedFull = cleanedFull,
            quoted = quoted
        )
    }

    private fun buildSearchQueries(parsed: ParsedTrack, rawTitle: String): List<String> {
        val list = linkedSetOf<String>()
        val cleanArtist = if (parsed.artist.equals("Không rõ nghệ sĩ", ignoreCase = true)) "" else parsed.artist
        val title = parsed.title

        if (cleanArtist.isNotBlank() && title.isNotBlank()) list.add("$cleanArtist $title")
        if (title.isNotBlank()) list.add(title)
        for (q in parsed.quoted) {
            if (cleanArtist.isNotBlank()) list.add("$cleanArtist $q")
            list.add(q)
        }

        val latinOnly = CJK_PATTERN.replace(title, " ").replace(Regex("\\s+"), " ").trim()
        if (latinOnly.length >= 3 && !latinOnly.equals(title, ignoreCase = true)) {
            if (cleanArtist.isNotBlank()) list.add("$cleanArtist $latinOnly")
            list.add(latinOnly)
        }

        val cjkChunks = Regex("[\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}]{2,}")
            .findAll(title)
            .map { it.value }
            .toList()
        if (cjkChunks.isNotEmpty()) {
            val cjkJoined = cjkChunks.joinToString(" ")
            if (cleanArtist.isNotBlank()) list.add("$cleanArtist $cjkJoined")
            list.add(cjkJoined)
        }

        if (parsed.cleanedFull.length >= 3) list.add(parsed.cleanedFull)

        val aliasGroup = ARTIST_ALIAS_GROUPS.firstOrNull { grp ->
            grp.any { it.equals(cleanArtist, ignoreCase = true) }
        }
        if (aliasGroup != null) {
            val altArtist = aliasGroup.firstOrNull { !it.equals(cleanArtist, ignoreCase = true) }
            if (altArtist != null && title.isNotBlank()) list.add("$altArtist $title")
        }

        if (rawTitle.contains("Renai Circulation", ignoreCase = true)) list.add("恋愛サーキュレーション")
        if (rawTitle.contains("Coffee for Your Head", ignoreCase = true)) list.add("Powfu death bed")

        return list.map { it.trim() }.filter { it.length >= 2 }.take(8)
    }

    private data class RemoteTrackHit(
        val title: String,
        val artist: String,
        val artworkUrl: String?,
        val genre: String?,
        val durationMs: Long,
        val sourceName: String
    )

    private fun scoreCandidate(
        hit: RemoteTrackHit,
        parsed: ParsedTrack,
        rawTitle: String,
        targetDurationMs: Long,
        isSpeedEdit: Boolean
    ): Int {
        val hitTitleNorm = normalizeForMatch(hit.title)
        val hitArtistNorm = normalizeForMatch(hit.artist)
        val rawLower = rawTitle.lowercase(Locale.ROOT)
        val parsedTitleNorm = normalizeForMatch(parsed.title)
        val parsedArtistNorm = if (parsed.artist.equals("Không rõ nghệ sĩ", ignoreCase = true)) "" else normalizeForMatch(parsed.artist)
        val cleanedFullNorm = normalizeForMatch(parsed.cleanedFull)

        var score = 0

        val titleLatin = normalizeForMatch(CJK_PATTERN.replace(parsed.title, " "))
        val titleCjk = CJK_PATTERN.findAll(parsed.title).joinToString("") { it.value }
        val hitTitleCjk = CJK_PATTERN.findAll(hit.title).joinToString("") { it.value }

        val titleMatched = when {
            parsedTitleNorm.isNotEmpty() && hitTitleNorm == parsedTitleNorm -> { score += 60; true }
            titleLatin.length >= 3 && hitTitleNorm == titleLatin -> { score += 55; true }
            titleCjk.length >= 2 && hitTitleCjk == titleCjk -> { score += 55; true }
            parsedTitleNorm.length >= 3 && hitTitleNorm.isNotEmpty() && (hitTitleNorm.contains(parsedTitleNorm) || parsedTitleNorm.contains(hitTitleNorm)) -> { score += 35; true }
            titleLatin.length >= 3 && hitTitleNorm.contains(titleLatin) -> { score += 32; true }
            titleCjk.length >= 2 && hitTitleCjk.contains(titleCjk) -> { score += 32; true }
            cleanedFullNorm.contains(hitTitleNorm) && hitTitleNorm.length >= 3 -> { score += 30; true }
            else -> {
                val tok = tokenOverlapScore(parsed.title, hit.title)
                score += tok
                tok >= 18
            }
        }

        if (parsedArtistNorm.isNotEmpty()) {
            when {
                artistsMatchAlias(parsed.artist, hit.artist) -> score += 40
                hitArtistNorm == parsedArtistNorm -> score += 40
                hitArtistNorm.isNotEmpty() && (hitArtistNorm.contains(parsedArtistNorm) || parsedArtistNorm.contains(hitArtistNorm)) -> score += 26
                cleanedFullNorm.contains(hitArtistNorm) && hitArtistNorm.length >= 2 -> score += 22
                parsedTitleNorm.contains(hitArtistNorm) && hitArtistNorm.length >= 3 -> score += 16
                else -> score += tokenOverlapScore(parsed.artist, hit.artist)
            }
        } else if (hitArtistNorm.length >= 2 && normalizeForMatch(rawTitle).contains(hitArtistNorm)) {
            score += 22
        }

        if (!titleMatched && score < 30) return -100

        val hitCombinedLower = "${hit.title} ${hit.artist}".lowercase(Locale.ROOT)
        for (bad in BAD_CANDIDATE_TERMS) {
            if (hitCombinedLower.contains(bad) && !rawLower.contains(bad)) score -= 80
        }
        if (rawTitle.contains("coffee for your head", ignoreCase = true) && hitArtistNorm.contains("powfu")) score += 35
        if (rawTitle.contains("mary on a cross", ignoreCase = true) && hitArtistNorm == "ghost") score += 35

        if (targetDurationMs > 0L && hit.durationMs > 0L) {
            val diff = abs(hit.durationMs - targetDurationMs)
            val maxAllowed = if (isSpeedEdit) 120_000L else 75_000L
            when {
                diff <= 5_000L -> score += 25
                diff <= 15_000L -> score += 18
                diff <= 35_000L -> score += 10
                diff <= maxAllowed -> score += 2
                else -> score -= 50
            }
        }

        return score
    }

    private fun artistsMatchAlias(a: String, b: String): Boolean {
        val na = normalizeForMatch(a)
        val nb = normalizeForMatch(b)
        if (na.isEmpty() || nb.isEmpty()) return false
        for (grp in ARTIST_ALIAS_GROUPS) {
            val normGrp = grp.map { normalizeForMatch(it) }
            val hitA = normGrp.any { na.contains(it) || it.contains(na) }
            val hitB = normGrp.any { nb.contains(it) || it.contains(nb) }
            if (hitA && hitB) return true
        }
        return false
    }

    private fun normalizeForMatch(s: String): String {
        return s.lowercase(Locale.ROOT)
            .replace(Regex("[’'`\"()\\[\\]{}「」『』【】.,!?\\-–—_:;/／×&+]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tokenOverlapScore(a: String, b: String): Int {
        val ta = normalizeForMatch(a).split(' ').filter { it.length >= 2 }.toSet()
        val tb = normalizeForMatch(b).split(' ').filter { it.length >= 2 }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0
        val overlap = ta.intersect(tb).size
        return (overlap * 30) / maxOf(ta.size, tb.size)
    }

    private fun searchItunesCandidates(query: String, country: String): List<RemoteTrackHit> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&entity=song&country=$country&limit=10"
        val raw = httpGetString(url) ?: return emptyList()
        val results = runCatching { JSONObject(raw).optJSONArray("results") }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RemoteTrackHit>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val trackName = obj.optString("trackName").trim()
            val artistName = obj.optString("artistName").trim()
            if (trackName.isBlank()) continue
            val durMs = obj.optLong("trackTimeMillis", 0L)
            val art = obj.optString("artworkUrl100").trim()
                .replace("100x100bb", "600x600bb")
                .takeIf { it.isNotBlank() }
            val genre = obj.optString("primaryGenreName").trim().takeIf { it.isNotBlank() }
            out.add(RemoteTrackHit(trackName, artistName, art, genre, durMs, "iTunes-$country"))
        }
        return out
    }

    private fun searchDeezerCandidates(query: String): List<RemoteTrackHit> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.deezer.com/search?q=$encoded&limit=8"
        val raw = httpGetString(url) ?: return emptyList()
        val data = runCatching { JSONObject(raw).optJSONArray("data") }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RemoteTrackHit>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val trackName = obj.optString("title").trim()
            val artistName = obj.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
            if (trackName.isBlank()) continue
            val durMs = obj.optLong("duration", 0L) * 1000L
            val album = obj.optJSONObject("album")
            val art = album?.optString("cover_xl")?.takeIf { it.isNotBlank() }
                ?: album?.optString("cover_big")?.takeIf { it.isNotBlank() }
            out.add(RemoteTrackHit(trackName, artistName, art, null, durMs, "Deezer"))
        }
        return out
    }

    private fun searchLrclib(
        title: String,
        artist: String,
        durationMs: Long,
        isSpeedEdit: Boolean = false,
        strictNoArtist: Boolean = false
    ): String? {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) return null
        val cleanArtist = if (artist.equals("Không rõ nghệ sĩ", ignoreCase = true)) "" else artist.trim()
        val q = if (cleanArtist.isNotBlank()) "$cleanArtist $cleanTitle" else cleanTitle
        val encoded = URLEncoder.encode(q, "UTF-8")
        val raw = httpGetString("https://lrclib.net/api/search?q=$encoded") ?: return null
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return null

        val normTargetTitle = normalizeForMatch(cleanTitle)
        val normTargetArtist = normalizeForMatch(cleanArtist)
        val maxAllowedDiff = when {
            strictNoArtist -> 15_000L
            isSpeedEdit -> 120_000L
            else -> 45_000L
        }

        var bestLyrics: String? = null
        var bestScore = Int.MIN_VALUE

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val synced = obj.optString("syncedLyrics").trim()
            val plain = obj.optString("plainLyrics").trim()
            val candidateLyrics = when {
                synced.isNotBlank() -> synced
                plain.isNotBlank() -> plain
                else -> continue
            }

            val durSec = obj.optDouble("duration", 0.0)
            val diffMs = if (durationMs > 0L && durSec > 0.0) {
                abs((durSec * 1000.0).toLong() - durationMs)
            } else {
                -1L
            }
            if (diffMs > maxAllowedDiff) continue

            val hitTitle = obj.optString("trackName").trim()
            val hitArtist = obj.optString("artistName").trim()
            val normHitTitle = normalizeForMatch(hitTitle)
            val normHitArtist = normalizeForMatch(hitArtist)

            val titleMatches = normTargetTitle.isNotEmpty() && normHitTitle.isNotEmpty() && (
                normHitTitle == normTargetTitle ||
                    (normTargetTitle.length >= 3 && (normHitTitle.contains(normTargetTitle) || normTargetTitle.contains(normHitTitle))) ||
                    tokenOverlapScore(cleanTitle, hitTitle) >= 18
                )
            val artistMatches = normTargetArtist.isNotEmpty() && normHitArtist.isNotEmpty() && (
                artistsMatchAlias(cleanArtist, hitArtist) ||
                    normHitArtist == normTargetArtist ||
                    (normTargetArtist.length >= 2 && (normHitArtist.contains(normTargetArtist) || normTargetArtist.contains(normHitArtist)))
                )

            if (strictNoArtist && (diffMs < 0L || !titleMatches)) continue
            if (!titleMatches && !artistMatches && (diffMs < 0L || diffMs > 15_000L)) continue

            val syncBonus = if (synced.isNotBlank()) 100 else 0
            val titleBonus = if (titleMatches) 40 else 0
            val artistBonus = if (artistMatches) 35 else 0
            val durPenalty = if (diffMs >= 0L) (diffMs / 2_000L).toInt() else 10
            val sc = syncBonus + titleBonus + artistBonus - durPenalty

            if (sc > bestScore) {
                bestScore = sc
                bestLyrics = candidateLyrics
            }
        }
        return bestLyrics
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
