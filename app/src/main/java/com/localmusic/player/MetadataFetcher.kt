package com.localmusic.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class SyncedLyricLine(
    val timeMs: Long,
    val text: String
)

enum class MatchConfidence {
    HIGH,
    MEDIUM,
    LOW
}

data class TrackCandidate(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val genre: String? = null,
    val artworkUrl: String? = null,
    val durationMs: Long = 0L,
    val sourceName: String,
    val titleSim: Double = 0.0,
    val artistSim: Double = 0.0,
    val durationDiffMs: Long? = null,
    val score: Int = 0,
    val confidence: MatchConfidence = MatchConfidence.LOW,
    val warning: String? = null
)

data class ApplyCandidateResult(
    val title: String,
    val artist: String,
    val album: String? = null,
    val genre: String? = null,
    val coverUpdated: Boolean = false,
    val lyricsUpdated: Boolean = false,
    val sourceName: String
)

data class EnrichOutcome(
    val updated: Boolean,
    val coverUpdated: Boolean = false,
    val lyricsUpdated: Boolean = false,
    val genreUpdated: Boolean = false,
    val skippedLocked: Boolean = false,
    val needsReview: Boolean = false,
    val suggestedTag: String? = null,
    val sourceName: String? = null,
    val debugHint: String? = null
)

data class LinkMetadataResult(
    val title: String,
    val artist: String,
    val album: String? = null,
    val genre: String? = null,
    val coverBytes: ByteArray?,
    val suggestedTag: String? = null,
    val lyricsUpdated: Boolean = false,
    val sourceName: String
)

object MetadataFetcher {

    private const val USER_AGENT = "LocalMusicPlayer/0.4.0 (Android)"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    private const val MAX_DEEZER_GENRE_LOOKUPS = 3

    private val deezerAlbumGenreCache = ConcurrentHashMap<Long, String>()

    // Script detection: dùng strictly để chọn storefront tìm kiếm (JP / KR / VN / US),
    // KHÔNG bao giờ dùng để đoán thể loại.
    private val KANA_PATTERN = Regex("[\\p{IsHiragana}\\p{IsKatakana}]")
    private val HANGUL_PATTERN = Regex("[\\p{IsHangul}]")
    private val HAN_PATTERN = Regex("[\\p{IsHan}]")
    private val VIET_DIACRITIC_PATTERN = Regex("[ăâđêôơưĂÂĐÊÔƠƯáàảãạấầẩẫậắằẳẵặéèẻẽẹếềểễệíìỉĩịóòỏõọốồổỗộớờởỡợúùủũụứừửữựýỳỷỹỵ]")

    private val CJK_MV_GLUED = Regex(
        "([\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}])(?:MUSIC\\s*VIDEO|OFFICIAL\\s*VIDEO|MV|PV)(?=[A-Za-z\\s\\p{IsHiragana}\\p{IsKatakana}\\p{IsHan}\\p{IsHangul}]|$)",
        RegexOption.IGNORE_CASE
    )
    private val QUOTE_REGEX = Regex("[「『]([^」』]{1,60})[」』]")
    private val LRC_MULTI_TAG_REGEX = Regex("^((?:\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\])+)(.*)$")
    private val LRC_SINGLE_TAG_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
    private val ID3_NUMERIC_PREFIX = Regex("^\\((\\d{1,3})\\)(.*)$")
    private val BARE_DIGITS = Regex("^\\d{1,3}$")
    private val AUDIO_EXT_REGEX = Regex("\\.(?:mp3|m4a|flac|wav|ogg|aac|opus)$", RegexOption.IGNORE_CASE)
    private val NON_WORD_REGEX = Regex("[^\\p{L}\\p{N}\\s]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val DOWNLOAD_NOISE_HOSTS = Regex(
        "\\b(?:y2mate|y2meta|yt1s|ytmp3|ssyoutube|savefrom|snaptik|spotdown|mp3juice|flvto)\\b",
        RegexOption.IGNORE_CASE
    )
    private val NOISE_PREFIXES = listOf(
        Regex("^(?:y2mate\\.(?:com|is|bz|mx|nu|gg|lol|ink)|y2meta\\.(?:com|is|app)|yt1s\\.(?:com|ltd)|ytmp3\\.(?:cc|nu)|ssyoutube\\.com|savefrom\\.net|snaptik\\.app|spotdown\\.org)\\s*[-–—_:|\\s]+", RegexOption.IGNORE_CASE),
        Regex("^\\[(?:official|mv|pv|hd|hq|4k|lyrics?|audio|vietsub|engsub|original\\s*mv|amv)[^\\]]*\\]\\s*", RegexOption.IGNORE_CASE),
        Regex("^【[^】]*(?:mv|pv|official|original|full|ver|lyrics?|オリジナル|楽曲|公式|歌ってみた|covered)[^】]*】\\s*", RegexOption.IGNORE_CASE),
        Regex("^(?:amv\\s*)?lyrics?\\s*vietsub\\s*[-–—_:|\\s]+", RegexOption.IGNORE_CASE),
        Regex("^(?:vietsub|engsub)\\s*[-–—_:|\\s]+", RegexOption.IGNORE_CASE),
        Regex("^公式\\s*")
    )

    // Chỉ bóc rác kỹ thuật/kênh tải, giữ nguyên modifier phiên bản (Live, Remix, Acoustic, Cover...)
    private val BRACKET_TECH_NOISE = listOf(
        Regex("\\s*\\((?:official\\s*(?:music\\s*)?video|official\\s*lyric\\s*video|official\\s*lyrics?\\s*video|official\\s*audio|official\\s*mv|music\\s*video|lyric\\s*video|lyrics?|mv|pv|hd|hq|4k|visualizer|vietsub|engsub|color\\s*coded|audio|320\\s*kbps|128\\s*kbps|flac|explicit|clean|hd\\s*audio|hq\\s*audio)(?:\\s*[^)]*)?\\)", RegexOption.IGNORE_CASE),
        Regex("\\s*\\[(?:official\\s*(?:music\\s*)?video|official\\s*lyric\\s*video|official\\s*lyrics?\\s*video|official\\s*audio|official\\s*mv|music\\s*video|lyric\\s*video|lyrics?|mv|pv|hd|hq|4k|visualizer|vietsub|engsub|color\\s*coded|audio|320\\s*kbps|128\\s*kbps|flac|explicit|clean|hd\\s*audio|hq\\s*audio)(?:\\s*[^\\]]*)?\\]", RegexOption.IGNORE_CASE),
        Regex("\\s*【[^】]*(?:mv|pv|official|lyrics?|オリジナル|楽曲|公式|vietsub|engsub|日本語|歌詞|フル)[^】]*】", RegexOption.IGNORE_CASE)
    )

    private val BARE_TECH_NOISE = listOf(
        Regex("\\b(?:official\\s*music\\s*video|official\\s*lyric\\s*video|official\\s*lyrics?\\s*video|official\\s*video|official\\s*audio|official\\s*mv|music\\s*video|lyric\\s*video|audio\\s*official|lyrics?\\s*vietsub|amv\\s*lyrics?\\s*vietsub|vietsub|engsub|color\\s*coded|320\\s*kbps|128\\s*kbps|hd\\s*audio|hq\\s*audio|visualizer|mp3|flac)\\b", RegexOption.IGNORE_CASE),
        Regex("\\s*歌詞付き\\s*"),
        Regex("\\s*公式\\s*")
    )

    // Strip feat/ft & benign mastering tags CHỈ khi tính điểm so khớp gốc
    private val FEAT_BRACKET_REGEX = Regex("\\s*[(\\[](?:feat\\.?|ft\\.?|featuring|with|prod\\.?\\s*by)\\s+[^)\\]]+[)\\]]", RegexOption.IGNORE_CASE)
    private val FEAT_TRAILING_REGEX = Regex("\\s+(?:feat\\.?|ft\\.?|featuring)\\s+.+$", RegexOption.IGNORE_CASE)
    private val BENIGN_EDITION_REGEX = Regex("\\s*[(\\[](?:\\d{4}\\s+)?(?:remaster(?:ed)?|single\\s*ver(?:sion)?|album\\s*ver(?:sion)?|radio\\s*edit|original\\s*mix|explicit|clean|deluxe|bonus\\s*track|mono|stereo)(?:\\s+\\d{4})?[)\\]]", RegexOption.IGNORE_CASE)

    // Phát hiện modifier phiên bản bằng ngữ cảnh/biên từ để không bắt nhầm ("Alive", "Undercover", "Live Your Life"...)
    private val SPEED_EDIT_REGEX = Regex("\\b(?:sped\\s*up|speed\\s*up|spedup|ultra\\s*slowed|super\\s*slowed|slowed(?:\\s*(?:\\+|and)\\s*reverb)?|nightcore)\\b", RegexOption.IGNORE_CASE)
    private val KARAOKE_FLAG_REGEX = Regex("\\b(?:karaoke|off\\s*vocal|backing\\s*track|minus\\s*one|instrumental\\s*ver(?:sion)?)\\b", RegexOption.IGNORE_CASE)
    private val TRIBUTE_FLAG_REGEX = Regex("\\b(?:tribute|in\\s*the\\s*style\\s*of|made\\s*famous\\s*by|music\\s*box|lullaby|ringtone|8[-\\s]?bit|chiptune|piano\\s*cover|guitar\\s*cover|violin\\s*cover|cover\\s*by)\\b", RegexOption.IGNORE_CASE)
    private val INSTRUMENTAL_FLAG_REGEX = Regex("[(\\[【\\-–—]\\s*(?:instrumental|inst\\b\\.?)(?:\\s*ver(?:sion)?)?\\s*[)\\]】]?|\\binstrumental\\s*(?:ver(?:sion)?|mix)\\b", RegexOption.IGNORE_CASE)
    private val COVER_FLAG_REGEX = Regex("[(\\[【]\\s*[^)\\]】]*\\bcover\\b[^)\\]】]*[)\\]】]|\\bcover\\s+ver(?:sion)?\\b|歌ってみた", RegexOption.IGNORE_CASE)
    private val LIVE_FLAG_REGEX = Regex("[(\\[【]\\s*live(?:\\b[^)\\]】]*)?[)\\]】]|[-–—]\\s*live\\b|\\blive\\s+(?:at|from|in|session|performance|version|ver\\.?)\\b|\\bmtv\\s+unplugged\\b", RegexOption.IGNORE_CASE)
    private val REMIX_FLAG_REGEX = Regex("\\b(?:remix|bootleg|mashup|vip\\s*mix|club\\s*mix)\\b", RegexOption.IGNORE_CASE)
    private val ACOUSTIC_FLAG_REGEX = Regex("[(\\[【]\\s*acoustic(?:\\b[^)\\]】]*)?[)\\]】]|[-–—]\\s*acoustic\\b|\\bacoustic\\s+(?:ver(?:sion)?|session)\\b", RegexOption.IGNORE_CASE)
    private val TV_SIZE_FLAG_REGEX = Regex("\\b(?:tv\\s*size|tv\\s*ver\\.?|anime\\s*size|short\\s*ver\\.?)\\b", RegexOption.IGNORE_CASE)

    // Tên kênh YouTube/upload chung chung không nên tin làm nghệ sĩ nếu tiêu đề có dạng "Artist - Title"
    private val GENERIC_CHANNEL_REGEX = Regex(
        "\\b(?:lyrics?|vietsub|engsub|karaoke|nightcore|amv|subtitles?|music\\s*channel|records?|playlist|radio|official\\s*music|audio|music\\s*video|hd|tv)\\b",
        RegexOption.IGNORE_CASE
    )
    private val ARTIST_SPLIT_REGEX = Regex("\\s*(?:,|&|/|／|×|\\bx\\b|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b|\\band\\b)\\s*", RegexOption.IGNORE_CASE)
    private val DASH_SPLIT_REGEX = Regex("\\s+[-–—|／]\\s+")

    // Bảng bí danh song ngữ (JP/Romaji) — CHỈ so khớp bằng == (exact normalized), KHÔNG bao giờ dùng contains()
    private val ARTIST_ALIAS_GROUPS: List<Set<String>> = listOf(
        setOf("zutomayo", "ずっと真夜中でいいのに"),
        setOf("kenshi yonezu", "yonezu kenshi", "米津玄師", "hachi"),
        setOf("rokudenashi", "ロクデナシ"),
        setOf("natori", "なとり"),
        setOf("kana hanazawa", "hanazawa kana", "花澤香菜"),
        setOf("dazbee", "ダズビー"),
        setOf("wolpis carter", "ウォルピスカーター"),
        setOf("tota kasamura", "kasamura tota", "傘村トータ"),
        setOf("haruka shimotsuki", "霜月はるか"),
        setOf("daoko", "ダヲコ"),
        setOf("yoasobi", "ヨアソビ"),
        setOf("vaundy", "バウンディ"),
        setOf("aimyon", "あいみょん"),
        setOf("fujii kaze", "kaze fujii", "藤井風"),
        setOf("radwimps", "ラッドウィンプス"),
        setOf("tatsuya kitani", "kitani tatsuya", "キタニタツヤ"),
        setOf("kessoku band", "結束バンド"),
        setOf("miraikodai gakudan", "未来古代楽団"),
        setOf("team shanghai alice", "上海アリス幻樂団"),
        setOf("hikaru utada", "utada hikaru", "宇多田ヒカル"),
        setOf("gen hoshino", "hoshino gen", "星野源"),
        setOf("yorushika", "ヨルシカ")
    ).map { group -> group.map { normalizeText(it) }.toSet() }

    // Bảng mã ID3v1/Winamp chuẩn (core subset đáng tin cậy)
    private val ID3V1_GENRES: Map<Int, String> = mapOf(
        0 to "Blues",
        1 to "Classic Rock",
        2 to "Country",
        3 to "Dance",
        4 to "Disco",
        5 to "Funk",
        6 to "Grunge",
        7 to "Hip-Hop",
        8 to "Jazz",
        9 to "Metal",
        10 to "New Age",
        11 to "Oldies",
        13 to "Pop",
        14 to "R&B",
        15 to "Rap",
        16 to "Reggae",
        17 to "Rock",
        18 to "Techno",
        19 to "Industrial",
        20 to "Alternative",
        21 to "Ska",
        22 to "Death Metal",
        24 to "Soundtrack",
        26 to "Ambient",
        28 to "Vocal",
        31 to "Trance",
        32 to "Classical",
        33 to "Instrumental",
        35 to "House",
        36 to "Game",
        40 to "Alternative",
        42 to "Soul",
        43 to "Punk",
        46 to "Instrumental Pop",
        47 to "Instrumental Rock",
        52 to "Electronic",
        57 to "Comedy",
        69 to "Showtunes",
        80 to "Folk",
        131 to "Indie",
        145 to "Anime",
        146 to "J-Pop",
        147 to "Synth-Pop"
    )

    // Chuẩn hóa EXACT trên giá trị thể loại chính thức từ file/API (KHÔNG chạy trên tên bài hát)
    private val GENRE_CANONICAL_MAP: Map<String, String> = mapOf(
        "pop" to "Pop",
        "j-pop" to "J-Pop",
        "jpop" to "J-Pop",
        "japanese pop" to "J-Pop",
        "j-rock" to "J-Rock",
        "jrock" to "J-Rock",
        "k-pop" to "K-Pop",
        "kpop" to "K-Pop",
        "korean pop" to "K-Pop",
        "k-hip-hop" to "Hip-Hop",
        "k-r&b" to "R&B",
        "v-pop" to "V-Pop",
        "vpop" to "V-Pop",
        "vietnamese pop" to "V-Pop",
        "nhac tre" to "V-Pop",
        "nhạc trẻ" to "V-Pop",
        "c-pop" to "C-Pop",
        "cpop" to "C-Pop",
        "mandopop" to "C-Pop",
        "cantopop" to "C-Pop",
        "anime" to "Anime",
        "vocaloid" to "Vocaloid",
        "city pop" to "City Pop",
        "synthpop" to "Synth-Pop",
        "synth-pop" to "Synth-Pop",
        "electropop" to "Electropop",
        "indie pop" to "Indie Pop",
        "pop/rock" to "Pop Rock",
        "pop rock" to "Pop Rock",
        "rock" to "Rock",
        "classic rock" to "Rock",
        "hard rock" to "Rock",
        "soft rock" to "Rock",
        "alternrock" to "Alternative",
        "alternative" to "Alternative",
        "alternative rock" to "Alternative",
        "alt-rock" to "Alternative",
        "indie" to "Indie",
        "indie rock" to "Indie",
        "metal" to "Metal",
        "heavy metal" to "Metal",
        "death metal" to "Metal",
        "nu metal" to "Metal",
        "punk" to "Punk",
        "punk rock" to "Punk",
        "grunge" to "Grunge",
        "hip-hop" to "Hip-Hop",
        "hip hop" to "Hip-Hop",
        "hip-hop/rap" to "Hip-Hop",
        "rap" to "Hip-Hop",
        "trap" to "Hip-Hop",
        "r&b" to "R&B",
        "rnb" to "R&B",
        "r&b/soul" to "R&B",
        "soul" to "Soul",
        "electronic" to "Electronic",
        "electronica" to "Electronic",
        "edm" to "Electronic",
        "dance" to "Dance",
        "house" to "House",
        "techno" to "Techno",
        "trance" to "Trance",
        "dubstep" to "Dubstep",
        "drum & bass" to "Drum & Bass",
        "drum and bass" to "Drum & Bass",
        "dnb" to "Drum & Bass",
        "phonk" to "Phonk",
        "lo-fi" to "Lo-Fi",
        "lofi" to "Lo-Fi",
        "ambient" to "Ambient",
        "downtempo" to "Chillout",
        "chillout" to "Chillout",
        "soundtrack" to "Soundtrack",
        "ost" to "Soundtrack",
        "film" to "Soundtrack",
        "score" to "Soundtrack",
        "video game" to "Game",
        "video game music" to "Game",
        "game" to "Game",
        "classical" to "Classical",
        "instrumental" to "Instrumental",
        "instrumental pop" to "Instrumental",
        "instrumental rock" to "Instrumental",
        "acoustic" to "Acoustic",
        "singer/songwriter" to "Singer-Songwriter",
        "singer-songwriter" to "Singer-Songwriter",
        "jazz" to "Jazz",
        "blues" to "Blues",
        "funk" to "Funk",
        "disco" to "Disco",
        "reggae" to "Reggae",
        "ska" to "Ska",
        "folk" to "Folk",
        "country" to "Country",
        "latin" to "Latin",
        "ballad" to "Ballad",
        "bolero" to "Bolero",
        "new age" to "New Age",
        "oldies" to "Oldies",
        "vocal" to "Vocal"
    )

    private val IGNORED_GENRES: Set<String> = setOf(
        "music", "audio", "other", "unknown", "general", "various", "none",
        "misc", "miscellaneous", "compilation", "podcast", "speech",
        "spoken word", "video", "sound clip", "noise", "n/a", "null", "-"
    )

    private enum class VersionFlag {
        KARAOKE, TRIBUTE, INSTRUMENTAL, COVER, LIVE, REMIX, ACOUSTIC, TV_SIZE, SPEED_EDIT
    }

    private val HARD_BAD_FLAGS = setOf(VersionFlag.KARAOKE, VersionFlag.TRIBUTE)
    private val VERSION_SENSITIVE_FLAGS = setOf(
        VersionFlag.INSTRUMENTAL, VersionFlag.COVER, VersionFlag.LIVE,
        VersionFlag.REMIX, VersionFlag.ACOUSTIC, VersionFlag.TV_SIZE,
        VersionFlag.SPEED_EDIT
    )

    /**
     * Chuẩn hóa chuỗi genre đọc từ tag file (METADATA_KEY_GENRE) hoặc trường API chính thức.
     * Tuyệt đối KHÔNG gọi hàm này trên tên bài hát/nghệ sĩ.
     */
    fun normalizeGenre(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .replace('\u0000', ' ')
            .trim()
        if (cleaned.isEmpty()) return null

        // Xử lý ID3v1 kiểu "(17)", "(13)Pop" hoặc "17"
        ID3_NUMERIC_PREFIX.matchEntire(cleaned)?.let { m ->
            val code = m.groupValues[1].toIntOrNull()
            val rest = m.groupValues[2].trim()
            if (rest.isNotEmpty()) return normalizeGenre(rest)
            return code?.let { ID3V1_GENRES[it] }
        }
        if (BARE_DIGITS.matches(cleaned)) {
            return cleaned.toIntOrNull()?.let { ID3V1_GENRES[it] }
        }

        // Thử exact match trước (giữ nguyên "Hip-Hop/Rap", "R&B/Soul", "Pop/Rock", "Singer/Songwriter")
        val lowerFull = cleaned.lowercase(Locale.ROOT)
        if (lowerFull in IGNORED_GENRES) return null
        GENRE_CANONICAL_MAP[lowerFull]?.let { return it }

        // Nếu có nhiều genre ngăn bằng ';', '|', ',', hoặc '/' (khi không khớp nguyên chuỗi)
        val parts = cleaned.split(Regex("[;|,]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        for (part in parts) {
            val low = part.lowercase(Locale.ROOT)
            if (low in IGNORED_GENRES) continue
            GENRE_CANONICAL_MAP[low]?.let { return it }
            if (part.contains('/') && !low.contains("r&b")) {
                val firstSub = part.substringBefore('/').trim()
                GENRE_CANONICAL_MAP[firstSub.lowercase(Locale.ROOT)]?.let { return it }
            }
        }

        // Giữ nguyên tên genre hợp lệ chưa có trong map (vd: "Bossa Nova", "Shoegaze", "Eurobeat")
        val candidate = parts.firstOrNull { it.lowercase(Locale.ROOT) !in IGNORED_GENRES } ?: return null
        if (candidate.length !in 2..24) return null
        val candLow = candidate.lowercase(Locale.ROOT)
        if (candLow in IGNORED_GENRES) return null
        if (candidate.any { it.isDigit() } || candidate.contains("http", ignoreCase = true)) return null
        if (!candidate.matches(Regex("^[\\p{L}&\\-\\s/]+$"))) return null

        return candidate
    }

    fun isUnknownArtist(artist: String?): Boolean {
        if (artist.isNullOrBlank()) return true
        val low = artist.trim().lowercase(Locale.ROOT)
        return low == UNKNOWN_ARTIST.lowercase(Locale.ROOT) ||
            low == "<unknown>" ||
            low == "unknown" ||
            low == "unknown artist"
    }

    fun needsEnrich(track: Track, coverExists: Boolean, lyricsExists: Boolean): Boolean {
        // Tôn trọng khóa thủ công: không quét sửa lại các bài user đã tự xác nhận/chỉnh tay
        if (track.manualLocked) return false
        return !coverExists ||
            !lyricsExists ||
            isUnknownArtist(track.artist) ||
            hasDownloadNoise(track.title) ||
            track.genre.isNullOrBlank()
    }

    private fun hasDownloadNoise(title: String): Boolean {
        if (AUDIO_EXT_REGEX.containsMatchIn(title)) return true
        if (DOWNLOAD_NOISE_HOSTS.containsMatchIn(title)) return true
        if (title.contains("  ")) return true
        if (title.contains('【') && title.contains('】')) return true
        return BRACKET_TECH_NOISE.any { it.containsMatchIn(title) } ||
            BARE_TECH_NOISE.any { it.containsMatchIn(title) }
    }

    fun parseLrc(raw: String): List<SyncedLyricLine> {
        val result = mutableListOf<SyncedLyricLine>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val multiMatch = LRC_MULTI_TAG_REGEX.find(trimmed) ?: return@forEach
            val tagsBlock = multiMatch.groupValues[1]
            val lyric = multiMatch.groupValues[2].trim()
            if (lyric.isEmpty()) return@forEach
            LRC_SINGLE_TAG_REGEX.findAll(tagsBlock).forEach { tag ->
                val min = tag.groupValues[1].toLongOrNull() ?: return@forEach
                val sec = tag.groupValues[2].toLongOrNull() ?: return@forEach
                val fracStr = tag.groupValues[3]
                val msPart = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                result.add(SyncedLyricLine(timeMs = min * 60_000L + sec * 1_000L + msPart, text = lyric))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    suspend fun fetchArtworkBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        httpGetBytes(url)
    }

    /**
     * Tìm danh sách ứng viên (KHÔNG ghi đè file/metadata). Dùng cho hộp thoại "Tìm lại".
     */
    suspend fun searchCandidates(
        track: Track,
        customQuery: String? = null,
        maxResults: Int = 6
    ): List<TrackCandidate> = withContext(Dispatchers.IO) {
        val parsed = parseCleanTitleArtist(track.title, track.artist)
        val rawCustom = customQuery?.trim()?.takeIf { it.isNotEmpty() }

        val queries = linkedSetOf<String>()
        if (rawCustom != null) {
            queries.add(rawCustom)
        } else {
            if (parsed.artist.isNotBlank()) {
                queries.add("${parsed.artist} ${parsed.title}".trim())
            }
            if (parsed.title.isNotBlank()) {
                queries.add(parsed.title)
            }
            if (parsed.cleanedFull.isNotBlank()) {
                queries.add(parsed.cleanedFull)
            }
        }
        val queryList = queries.filter { it.length >= 2 }.take(3)
        if (queryList.isEmpty()) return@withContext emptyList()

        val rawHits = collectRemoteHits(
            queries = queryList,
            scriptSample = rawCustom ?: "${track.title} ${track.artist}",
            includeSecondaryStores = true,
            includeDeezer = true
        )

        val scored = rawHits
            .map { hit ->
                evaluateCandidate(
                    hit = hit,
                    parsed = parsed,
                    customQuery = rawCustom,
                    targetDurationMs = track.durationMs
                )
            }
            .sortedWith(
                compareByDescending<EvaluatedCandidate> { it.candidate.score }
                    .thenByDescending { it.hit.genre != null }
                    .thenByDescending { it.hit.artworkUrl != null }
            )
            .distinctBy {
                val nTitle = normalizeText(stripBaseTitle(it.candidate.title))
                val nArtist = normalizeText(it.candidate.artist)
                "$nTitle|$nArtist|${it.candidate.durationMs / 4000L}"
            }
            .take(maxResults)

        // Gắn thể loại chuẩn từ Deezer /album/{id} cho tối đa 3 ứng viên đầu nếu thiếu genre
        var deezerLookups = 0
        scored.map { eval ->
            val hit = eval.hit
            if (hit.genre == null && hit.deezerAlbumId != null && deezerLookups < MAX_DEEZER_GENRE_LOOKUPS) {
                deezerLookups += 1
                val albumGenre = fetchDeezerAlbumGenre(hit.deezerAlbumId)
                if (albumGenre != null) {
                    eval.candidate.copy(genre = albumGenre)
                } else {
                    eval.candidate
                }
            } else {
                eval.candidate
            }
        }
    }

    /**
     * Áp dụng chính xác ứng viên mà người dùng đã tự chọn và đánh dấu khóa thủ công.
     */
    suspend fun applyCandidate(
        vault: MusicVault,
        track: Track,
        candidate: TrackCandidate,
        applyTitleArtist: Boolean,
        applyCover: Boolean,
        applyGenre: Boolean,
        fetchLyrics: Boolean
    ): Result<ApplyCandidateResult> = withContext(Dispatchers.IO) {
        val coverBytes = if (applyCover && !candidate.artworkUrl.isNullOrBlank()) {
            httpGetBytes(candidate.artworkUrl)
        } else {
            null
        }

        val finalTitle = if (applyTitleArtist) candidate.title.trim() else track.title
        val finalArtist = if (applyTitleArtist) candidate.artist.trim() else track.artist
        val finalDuration = if (track.durationMs > 0L) track.durationMs else candidate.durationMs
        val finalAlbum = candidate.album?.trim()?.takeIf { it.isNotEmpty() }
        val finalGenre = if (applyGenre) normalizeGenre(candidate.genre) else null

        val foundLyrics = if (fetchLyrics) {
            searchLrclib(
                title = finalTitle,
                artist = finalArtist,
                targetDurationMs = finalDuration,
                isSpeedEdit = SPEED_EDIT_REGEX.containsMatchIn(finalTitle)
            )
        } else {
            null
        }

        vault.updateTrackMetadata(
            trackId = track.id,
            newTitle = if (applyTitleArtist) finalTitle else null,
            newArtist = if (applyTitleArtist) finalArtist else null,
            coverBytes = coverBytes,
            lyricsContent = foundLyrics,
            newAlbum = if (applyTitleArtist || applyGenre) finalAlbum else null,
            newGenre = finalGenre,
            metadataSource = candidate.sourceName,
            manualLocked = true
        )

        Result.success(
            ApplyCandidateResult(
                title = finalTitle,
                artist = finalArtist,
                album = finalAlbum ?: track.album,
                genre = finalGenre ?: track.genre,
                coverUpdated = coverBytes != null && coverBytes.isNotEmpty(),
                lyricsUpdated = !foundLyrics.isNullOrBlank(),
                sourceName = candidate.sourceName
            )
        )
    }

    /**
     * Tự động làm giàu metadata theo nguyên tắc AN TOÀN:
     * - Không bao giờ đoán thể loại bằng contains/regex trên tiêu đề.
     * - Không bao giờ sửa bài đã khóa thủ công (trừ khi forceRefresh).
     * - Chỉ tự điền trường còn trống hoặc sửa tên file tải về rác khi ứng viên vượt qua hard gate.
     */
    suspend fun enrichTrack(
        vault: MusicVault,
        track: Track,
        forceRefresh: Boolean = false
    ): EnrichOutcome = withContext(Dispatchers.IO) {
        val coverExists = vault.coverFile(track)?.exists() == true
        val lyricsExists = vault.lyricsFile(track)?.exists() == true

        if (track.manualLocked && !forceRefresh) {
            return@withContext EnrichOutcome(
                updated = false,
                skippedLocked = true,
                debugHint = "Bài đã khóa chỉnh tay — mở ⋮ → Tìm lại nếu muốn đổi"
            )
        }

        val parsed = parseCleanTitleArtist(track.title, track.artist)
        val hasQueryArtist = parsed.artist.isNotBlank()
        val hasNoise = hasDownloadNoise(track.title)
        val unknownArtist = isUnknownArtist(track.artist)
        val needsGenre = track.genre.isNullOrBlank()
        val needsAlbum = track.album.isNullOrBlank()
        val needsCover = !coverExists || forceRefresh
        val needsRemote = needsCover || unknownArtist || hasNoise || needsGenre || needsAlbum

        var acceptedEval: EvaluatedCandidate? = null
        var sawAmbiguousCandidate = false

        if (needsRemote) {
            val queries = buildList {
                if (parsed.artist.isNotBlank()) add("${parsed.artist} ${parsed.title}".trim())
                if (parsed.title.isNotBlank()) add(parsed.title)
                if (parsed.cleanedFull.isNotBlank() && parsed.cleanedFull != parsed.title) add(parsed.cleanedFull)
            }.distinct().filter { it.length >= 2 }.take(3)

            val hits = collectRemoteHits(
                queries = queries,
                scriptSample = "${track.title} ${track.artist}",
                includeSecondaryStores = false,
                includeDeezer = true
            )

            val evaluated = hits
                .map { evaluateCandidate(it, parsed, customQuery = null, targetDurationMs = track.durationMs) }
                .sortedWith(
                    compareByDescending<EvaluatedCandidate> { it.candidate.score }
                        .thenByDescending { it.hit.genre != null }
                        .thenByDescending { it.hit.artworkUrl != null }
                )

            val bestAuto = evaluated.firstOrNull { eval ->
                passesAutoGate(
                    eval = eval,
                    hasQueryArtist = hasQueryArtist,
                    queryTitleLength = stripBaseTitle(parsed.title).length,
                    isSpeedEdit = parsed.isSpeedEdit
                )
            }

            if (bestAuto != null) {
                acceptedEval = bestAuto
            } else if (evaluated.any { it.candidate.confidence != MatchConfidence.LOW }) {
                sawAmbiguousCandidate = true
            }
        }

        val acceptedHit = acceptedEval?.hit
        var resolvedGenre = acceptedHit?.genre
        if (acceptedHit != null && resolvedGenre == null && acceptedHit.deezerAlbumId != null && needsGenre) {
            resolvedGenre = fetchDeezerAlbumGenre(acceptedHit.deezerAlbumId)
        }

        val coverBytes = if (acceptedHit != null && needsCover && !acceptedHit.artworkUrl.isNullOrBlank()) {
            httpGetBytes(acceptedHit.artworkUrl)
        } else {
            null
        }

        // Chỉ đổi tên/nghệ sĩ khi bản gốc là tên file rác hoặc thiếu nghệ sĩ, và KHÔNG phải bản chỉnh tốc độ
        val shouldRename = acceptedHit != null &&
            !parsed.isSpeedEdit &&
            (unknownArtist || hasNoise)

        val lyricTitle = when {
            acceptedHit != null && !parsed.isSpeedEdit -> acceptedHit.title
            else -> parsed.title.ifBlank { track.title }
        }
        val lyricArtist = when {
            acceptedHit != null -> acceptedHit.artist
            parsed.artist.isNotBlank() -> parsed.artist
            !unknownArtist -> track.artist
            else -> ""
        }

        val foundLyrics = if (!lyricsExists || forceRefresh) {
            // Chỉ query LRCLIB khi có nghệ sĩ rõ hoặc vừa khớp chắc chắn
            if (lyricArtist.isNotBlank() || acceptedHit != null || track.durationMs > 0L) {
                searchLrclib(
                    title = lyricTitle,
                    artist = lyricArtist,
                    targetDurationMs = track.durationMs,
                    isSpeedEdit = parsed.isSpeedEdit
                )
            } else {
                null
            }
        } else {
            null
        }

        val newTitle = if (shouldRename) acceptedHit?.title else null
        val newArtist = if (shouldRename) acceptedHit?.artist else null
        val newAlbum = if (needsAlbum) acceptedHit?.album else null
        val newGenre = if (needsGenre) normalizeGenre(resolvedGenre) else null

        val coverUpdated = coverBytes != null && coverBytes.isNotEmpty()
        val lyricsUpdated = !foundLyrics.isNullOrBlank()
        val genreUpdated = !newGenre.isNullOrBlank()
        val textUpdated = shouldRename || !newAlbum.isNullOrBlank()
        val updated = coverUpdated || lyricsUpdated || genreUpdated || textUpdated

        if (updated) {
            vault.updateTrackMetadata(
                trackId = track.id,
                newTitle = newTitle,
                newArtist = newArtist,
                coverBytes = coverBytes,
                lyricsContent = foundLyrics,
                newAlbum = newAlbum,
                newGenre = newGenre,
                metadataSource = acceptedHit?.sourceName ?: track.metadataSource
            )
        }

        val hint = if (!updated) {
            when {
                sawAmbiguousCandidate ->
                    "Có vài kết quả gần giống nhưng độ khớp chưa đủ an toàn — mở ⋮ → Tìm lại để chọn đúng bài"
                parsed.isSpeedEdit ->
                    "Bản chỉnh tốc độ (${parsed.title}) — giữ nguyên tên gốc; mở ⋮ → Tìm lại nếu muốn chọn bìa"
                else ->
                    "Không tìm thấy bản khớp an toàn cho \"${parsed.title}\""
            }
        } else {
            null
        }

        EnrichOutcome(
            updated = updated,
            coverUpdated = coverUpdated,
            lyricsUpdated = lyricsUpdated,
            genreUpdated = genreUpdated,
            needsReview = !updated && sawAmbiguousCandidate,
            suggestedTag = newGenre,
            sourceName = acceptedHit?.sourceName ?: if (lyricsUpdated) "LRCLIB" else null,
            debugHint = hint
        )
    }

    /**
     * Lấy metadata từ link YouTube / SoundCloud qua oEmbed.
     * Chỉ gắn thể loại/album nếu iTunes/Deezer xác thực khớp độ tin cậy cao — không đoán mò.
     */
    suspend fun applyLinkMetadata(
        vault: MusicVault,
        track: Track,
        rawUrl: String
    ): Result<LinkMetadataResult> = withContext(Dispatchers.IO) {
        val urlStr = rawUrl.trim()
        if (!urlStr.startsWith("http://", ignoreCase = true) && !urlStr.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Link phải bắt đầu bằng https://"))
        }

        val host = runCatching { URL(urlStr).host.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        val isSoundCloud = host == "soundcloud.com" || host.endsWith(".soundcloud.com")
        val isYouTube = host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")

        if (!isSoundCloud && !isYouTube) {
            return@withContext Result.failure(IllegalArgumentException("Chỉ hỗ trợ link YouTube hoặc SoundCloud"))
        }

        val encoded = URLEncoder.encode(urlStr, "UTF-8")
        val oEmbedUrl = if (isSoundCloud) {
            "https://soundcloud.com/oembed?format=json&url=$encoded"
        } else {
            "https://www.youtube.com/oembed?format=json&url=$encoded"
        }

        val jsonText = httpGetString(oEmbedUrl)
            ?: return@withContext Result.failure(IllegalStateException("Không truy cập được link (video riêng tư hoặc lỗi mạng)"))

        val obj = runCatching { JSONObject(jsonText) }.getOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Dữ liệu trả về từ link không hợp lệ"))

        val rawTitle = obj.optString("title").trim()
        val rawAuthor = obj.optString("author_name").trim()
        val thumbUrl = obj.optString("thumbnail_url").trim().takeIf { it.isNotEmpty() }

        if (rawTitle.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Link này không trả về tiêu đề bài hát"))
        }

        val authorClean = rawAuthor
            .replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+Official(?:\\s+(?:Channel|Music|Artist|YouTube))?$", RegexOption.IGNORE_CASE), "")
            .trim()
        val isTopicChannel = rawAuthor.endsWith("- Topic", ignoreCase = true)
        val isGenericAuthor = !isTopicChannel && (
            authorClean.endsWith("VEVO", ignoreCase = true) ||
                GENERIC_CHANNEL_REGEX.containsMatchIn(authorClean)
            )

        val parsedFromTitle = parseCleanTitleArtist(rawTitle, "")
        val finalTitle: String
        val finalArtist: String
        when {
            parsedFromTitle.artist.isNotBlank() && (!isTopicChannel || DASH_SPLIT_REGEX.containsMatchIn(rawTitle)) -> {
                finalTitle = parsedFromTitle.title
                finalArtist = parsedFromTitle.artist
            }
            authorClean.isNotBlank() && !isGenericAuthor -> {
                finalTitle = parsedFromTitle.title.ifBlank { rawTitle }
                finalArtist = authorClean
            }
            else -> {
                finalTitle = parsedFromTitle.title.ifBlank { rawTitle }
                finalArtist = track.artist
            }
        }

        val coverBytes = if (thumbUrl != null) {
            if (!isSoundCloud) {
                val hdUrl = thumbUrl
                    .replace("hqdefault.jpg", "maxresdefault.jpg")
                    .replace("mqdefault.jpg", "maxresdefault.jpg")
                val hdBytes = if (hdUrl != thumbUrl) httpGetBytes(hdUrl) else null
                if (hdBytes != null && hdBytes.size > 4000) hdBytes else httpGetBytes(thumbUrl)
            } else {
                httpGetBytes(thumbUrl)
            }
        } else {
            null
        }

        // Chỉ tra album/genre chính thức khi khớp hard gate (KHÔNG đoán từ tiêu đề)
        val verifiedMeta = lookupVerifiedAlbumAndGenre(
            title = finalTitle,
            artist = finalArtist,
            targetDurationMs = track.durationMs
        )

        val hasLyrics = vault.lyricsFile(track)?.exists() == true
        val foundLyrics = if (!hasLyrics) {
            searchLrclib(
                title = finalTitle,
                artist = finalArtist,
                targetDurationMs = track.durationMs,
                isSpeedEdit = SPEED_EDIT_REGEX.containsMatchIn(rawTitle)
            )
        } else {
            null
        }

        val sourceName = if (isSoundCloud) "SoundCloud" else "YouTube"
        val normalizedGenre = normalizeGenre(verifiedMeta?.second)
        val officialAlbum = verifiedMeta?.first

        vault.updateTrackMetadata(
            trackId = track.id,
            newTitle = finalTitle,
            newArtist = finalArtist,
            coverBytes = coverBytes,
            lyricsContent = foundLyrics,
            newAlbum = officialAlbum,
            newGenre = normalizedGenre,
            metadataSource = sourceName,
            manualLocked = true
        )

        Result.success(
            LinkMetadataResult(
                title = finalTitle,
                artist = finalArtist,
                album = officialAlbum,
                genre = normalizedGenre,
                coverBytes = coverBytes,
                suggestedTag = normalizedGenre,
                lyricsUpdated = !foundLyrics.isNullOrBlank(),
                sourceName = sourceName
            )
        )
    }

    private suspend fun lookupVerifiedAlbumAndGenre(
        title: String,
        artist: String,
        targetDurationMs: Long
    ): Pair<String?, String?>? {
        val parsed = parseCleanTitleArtist(title, artist)
        val queries = listOfNotNull(
            "${parsed.artist} ${parsed.title}".trim().takeIf { parsed.artist.isNotBlank() && it.length >= 2 },
            parsed.title.takeIf { it.length >= 2 }
        ).distinct()
        if (queries.isEmpty()) return null

        val hits = collectRemoteHits(
            queries = queries,
            scriptSample = "$title $artist",
            includeSecondaryStores = false,
            includeDeezer = true
        )

        val best = hits
            .map { evaluateCandidate(it, parsed, customQuery = null, targetDurationMs = targetDurationMs) }
            .sortedWith(
                compareByDescending<EvaluatedCandidate> { it.candidate.score }
                    .thenByDescending { it.hit.genre != null }
                    .thenByDescending { it.hit.artworkUrl != null }
            )
            .firstOrNull { eval ->
                passesAutoGate(
                    eval = eval,
                    hasQueryArtist = parsed.artist.isNotBlank(),
                    queryTitleLength = stripBaseTitle(parsed.title).length,
                    isSpeedEdit = parsed.isSpeedEdit
                )
            } ?: return null

        val genre = best.hit.genre ?: best.hit.deezerAlbumId?.let { fetchDeezerAlbumGenre(it) }
        val album = best.hit.album
        return if (album != null || genre != null) album to genre else null
    }

    private data class ParsedTrack(
        val title: String,
        val artist: String,
        val cleanedFull: String,
        val isSpeedEdit: Boolean,
        val versionFlags: Set<VersionFlag>
    )

    private data class RemoteTrackHit(
        val id: String,
        val title: String,
        val artist: String,
        val album: String?,
        val genre: String?,
        val artworkUrl: String?,
        val durationMs: Long,
        val sourceName: String,
        val deezerAlbumId: Long? = null
    )

    private data class EvaluatedCandidate(
        val hit: RemoteTrackHit,
        val candidate: TrackCandidate,
        val hasHardBadVersion: Boolean,
        val hasVersionMismatch: Boolean
    )

    private fun parseCleanTitleArtist(rawTitle: String, rawArtist: String): ParsedTrack {
        val flags = extractVersionFlags(rawTitle)
        val isSpeedEdit = VersionFlag.SPEED_EDIT in flags

        var t = Normalizer.normalize(rawTitle, Normalizer.Form.NFKC)
            .replace(AUDIO_EXT_REGEX, "")
            .replace('\u3000', ' ')
            .replace('_', ' ')
            .trim()

        for (rx in NOISE_PREFIXES) t = rx.replace(t, "").trim()
        for (rx in BRACKET_TECH_NOISE) t = rx.replace(t, " ")

        val quoted = QUOTE_REGEX.findAll(t).map { it.groupValues[1].trim() }.filter { it.isNotBlank() }.toList()

        t = CJK_MV_GLUED.replace(t, "$1 ")
        for (rx in BARE_TECH_NOISE) t = rx.replace(t, " ")
        t = t.replace(MULTI_SPACE_REGEX, " ").trim().trim('-', '–', '—', '|', '/', '／', '・')

        var artist = if (isUnknownArtist(rawArtist)) "" else rawArtist.trim()
        var title = t

        if (artist.isBlank()) {
            // 1) Dạng Artist「Title」 hoặc Artist『Title』
            if (quoted.isNotEmpty()) {
                val before = t.substringBefore('「').substringBefore('『')
                    .replace(MULTI_SPACE_REGEX, " ")
                    .trim()
                    .trim('-', '–', '—', '。', '|', '／', ' ')
                if (before.length in 1..40) {
                    artist = before
                    title = quoted.first()
                }
            }

            // 2) Dạng "Artist - Title" / "Artist | Title" / "Artist ／ Title"
            if (artist.isBlank()) {
                val parts = t.split(DASH_SPLIT_REGEX, limit = 2)
                if (parts.size == 2 && parts[0].trim().length in 2..40 && parts[1].trim().isNotEmpty()) {
                    artist = parts[0].trim()
                    title = parts[1].trim()
                }
            }

            // 3) Dạng 2 khoảng trắng trở lên từ downloader xóa dấu gạch
            if (artist.isBlank() && rawTitle.contains("  ")) {
                val parts = rawTitle.replace(AUDIO_EXT_REGEX, "").trim().split(Regex("\\s{2,}"), limit = 2)
                if (parts.size == 2 && parts[0].trim().length in 2..35 && parts[1].trim().isNotEmpty()) {
                    artist = parts[0].trim()
                    title = parts[1].trim()
                    for (rx in BRACKET_TECH_NOISE) title = rx.replace(title, " ")
                    for (rx in BARE_TECH_NOISE) title = rx.replace(title, " ")
                    title = title.replace(MULTI_SPACE_REGEX, " ").trim()
                }
            }
        }

        return ParsedTrack(
            title = title.trim(),
            artist = artist.trim(),
            cleanedFull = t,
            isSpeedEdit = isSpeedEdit,
            versionFlags = flags
        )
    }

    private fun extractVersionFlags(title: String): Set<VersionFlag> {
        val out = mutableSetOf<VersionFlag>()
        if (SPEED_EDIT_REGEX.containsMatchIn(title)) out.add(VersionFlag.SPEED_EDIT)
        if (KARAOKE_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.KARAOKE)
        if (TRIBUTE_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.TRIBUTE)
        if (INSTRUMENTAL_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.INSTRUMENTAL)
        if (COVER_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.COVER)
        if (LIVE_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.LIVE)
        if (REMIX_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.REMIX)
        if (ACOUSTIC_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.ACOUSTIC)
        if (TV_SIZE_FLAG_REGEX.containsMatchIn(title)) out.add(VersionFlag.TV_SIZE)
        return out
    }

    private fun stripBaseTitle(title: String): String {
        var s = Normalizer.normalize(title, Normalizer.Form.NFKC)
        s = SPEED_EDIT_REGEX.replace(s, " ")
        s = FEAT_BRACKET_REGEX.replace(s, " ")
        s = BENIGN_EDITION_REGEX.replace(s, " ")
        s = FEAT_TRAILING_REGEX.replace(s, "")
        // Xóa ngoặc trống còn sót sau khi strip
        s = s.replace(Regex("[(\\[【]\\s*[)\\]】]"), " ")
        return s.replace(MULTI_SPACE_REGEX, " ").trim().trim('-', '–', '—', ' ')
    }

    private fun normalizeText(input: String): String {
        val nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace("\u200B", "")
            .replace("'", "")
            .replace("’", "")
            .replace("`", "")
        return NON_WORD_REGEX.replace(nfkc, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun tokenize(norm: String): List<String> =
        if (norm.isBlank()) emptyList() else norm.split(' ').filter { it.isNotEmpty() }

    private fun levenshteinSimilarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val maxLen = max(a.length, b.length)
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return (1.0 - prev[b.length].toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    private fun tokenF1(a: String, b: String): Double {
        val ta = tokenize(a).toSet()
        val tb = tokenize(b).toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0.0
        val common = ta.count { it in tb }
        if (common == 0) return 0.0
        return (2.0 * common) / (ta.size + tb.size)
    }

    private fun computeTitleSimilarity(queryTitle: String, hitTitle: String): Double {
        val qBase = normalizeText(stripBaseTitle(queryTitle))
        val hBase = normalizeText(stripBaseTitle(hitTitle))
        if (qBase.isEmpty() || hBase.isEmpty()) return 0.0
        if (qBase == hBase) return 1.0

        val qCompact = qBase.replace(" ", "")
        val hCompact = hBase.replace(" ", "")
        val levNorm = levenshteinSimilarity(qBase, hBase)
        val levCompact = if (qCompact.isNotEmpty() && hCompact.isNotEmpty()) {
            levenshteinSimilarity(qCompact, hCompact)
        } else {
            0.0
        }
        val f1 = tokenF1(qBase, hBase)

        // Tiêu đề rất ngắn (<= 4 ký tự): yêu cầu gần như trùng tuyệt đối, tránh "Run" khớp "Runaway"
        if (qCompact.length <= 4) {
            return levCompact
        }

        return max(max(levNorm, levCompact), f1 * 0.96)
    }

    private fun splitArtists(raw: String): List<String> {
        val parts = raw.split(ARTIST_SPLIT_REGEX)
            .map { normalizeText(it) }
            .filter { it.isNotEmpty() }
        val full = normalizeText(raw)
        return (listOfNotNull(full.takeIf { it.isNotEmpty() }) + parts).distinct()
    }

    private fun artistsMatchExactAlias(aNorm: String, bNorm: String): Boolean {
        if (aNorm.isEmpty() || bNorm.isEmpty()) return false
        if (aNorm == bNorm) return true
        return ARTIST_ALIAS_GROUPS.any { grp -> aNorm in grp && bNorm in grp }
    }

    private fun computeArtistSimilarity(queryArtist: String, hitArtist: String): Double {
        if (isUnknownArtist(queryArtist) || queryArtist.isBlank()) return 0.0
        val qList = splitArtists(queryArtist)
        val hList = splitArtists(hitArtist)
        if (qList.isEmpty() || hList.isEmpty()) return 0.0

        var best = 0.0
        for (qa in qList) {
            for (ha in hList) {
                if (artistsMatchExactAlias(qa, ha)) return 1.0
                val lev = levenshteinSimilarity(qa, ha)
                val f1 = tokenF1(qa, ha)
                val score = max(lev, f1 * 0.98)
                if (score > best) best = score
            }
        }
        return best
    }

    private fun evaluateCandidate(
        hit: RemoteTrackHit,
        parsed: ParsedTrack,
        customQuery: String?,
        targetDurationMs: Long
    ): EvaluatedCandidate {
        val queryTitleForScore = customQuery ?: parsed.title
        val queryArtistForScore = if (customQuery != null) "" else parsed.artist
        val hasQueryArtist = queryArtistForScore.isNotBlank()

        val titleSim = computeTitleSimilarity(queryTitleForScore, hit.title)
        val artistSim = if (hasQueryArtist) {
            computeArtistSimilarity(queryArtistForScore, hit.artist)
        } else if (customQuery != null) {
            // Với truy vấn tự do do user gõ, xem có khớp phần nghệ sĩ hay toàn bộ câu không
            val fullNorm = normalizeText("$queryTitleForScore")
            val hitArtistNorm = normalizeText(hit.artist)
            if (hitArtistNorm.isNotEmpty() && tokenF1(fullNorm, "${normalizeText(hit.title)} $hitArtistNorm") > titleSim) {
                tokenF1(fullNorm, hitArtistNorm)
            } else {
                0.0
            }
        } else {
            0.0
        }

        // Nếu user gõ "Artist Title" vào ô tìm kiếm tự do, chấm điểm theo cả cặp
        val combinedSim = if (customQuery != null) {
            val qNorm = normalizeText(customQuery)
            val hNorm = normalizeText("${hit.artist} ${hit.title}")
            val hNormRev = normalizeText("${hit.title} ${hit.artist}")
            max(tokenF1(qNorm, hNorm), max(levenshteinSimilarity(qNorm, hNorm), levenshteinSimilarity(qNorm, hNormRev)))
        } else {
            0.0
        }

        val effectiveTitleSim = if (customQuery != null) max(titleSim, combinedSim) else titleSim

        val expectedFlags = if (customQuery != null) {
            parsed.versionFlags + extractVersionFlags(customQuery)
        } else {
            parsed.versionFlags
        }
        val hitFlags = extractVersionFlags(hit.title)
        val unexpectedHardBad = hitFlags.intersect(HARD_BAD_FLAGS).filter { it !in expectedFlags }
        val unexpectedVersion = hitFlags.intersect(VERSION_SENSITIVE_FLAGS).filter { it !in expectedFlags }
        val hasHardBadVersion = unexpectedHardBad.isNotEmpty()
        val hasVersionMismatch = unexpectedVersion.isNotEmpty()

        val durationDiffMs = if (targetDurationMs > 0L && hit.durationMs > 0L) {
            abs(hit.durationMs - targetDurationMs)
        } else {
            null
        }

        var score = (effectiveTitleSim * 60.0).toInt()
        if (hasQueryArtist) {
            score += (artistSim * 40.0).toInt()
        } else if (customQuery != null) {
            score += (combinedSim * 30.0).toInt()
        }

        if (durationDiffMs != null) {
            when {
                durationDiffMs <= 4_000L -> score += 20
                durationDiffMs <= 10_000L -> score += 14
                durationDiffMs <= 20_000L -> score += 6
                durationDiffMs <= 45_000L && parsed.isSpeedEdit -> score += 4
                durationDiffMs <= 45_000L -> score -= 12
                durationDiffMs <= 120_000L && parsed.isSpeedEdit -> score -= 4
                else -> score -= 35
            }
        }

        if (hasHardBadVersion) score -= 70
        if (hasVersionMismatch) score -= 35

        val warning = when {
            hasHardBadVersion -> "Khác bản: ${unexpectedHardBad.joinToString { formatFlagLabel(it) }}"
            hasVersionMismatch -> "Khác bản: ${unexpectedVersion.joinToString { formatFlagLabel(it) }}"
            parsed.isSpeedEdit -> "Bản chỉnh tốc độ"
            durationDiffMs != null && durationDiffMs > 15_000L -> "Lệch ${durationDiffMs / 1000L}s"
            else -> null
        }

        val confidence = when {
            hasHardBadVersion -> MatchConfidence.LOW
            hasVersionMismatch -> MatchConfidence.LOW
            hasQueryArtist && titleSim >= 0.80 && artistSim >= 0.72 && (durationDiffMs == null || durationDiffMs <= 12_000L || parsed.isSpeedEdit) ->
                MatchConfidence.HIGH
            !hasQueryArtist && customQuery == null && titleSim >= 0.88 && durationDiffMs != null && durationDiffMs <= 10_000L ->
                MatchConfidence.HIGH
            customQuery != null && effectiveTitleSim >= 0.75 && (durationDiffMs == null || durationDiffMs <= 15_000L) ->
                MatchConfidence.HIGH
            effectiveTitleSim >= 0.65 && (!hasQueryArtist || artistSim >= 0.50) ->
                MatchConfidence.MEDIUM
            else -> MatchConfidence.LOW
        }

        return EvaluatedCandidate(
            hit = hit,
            candidate = TrackCandidate(
                id = hit.id,
                title = hit.title,
                artist = hit.artist,
                album = hit.album,
                genre = hit.genre,
                artworkUrl = hit.artworkUrl,
                durationMs = hit.durationMs,
                sourceName = hit.sourceName,
                titleSim = effectiveTitleSim,
                artistSim = artistSim,
                durationDiffMs = durationDiffMs,
                score = score,
                confidence = confidence,
                warning = warning
            ),
            hasHardBadVersion = hasHardBadVersion,
            hasVersionMismatch = hasVersionMismatch
        )
    }

    private fun passesAutoGate(
        eval: EvaluatedCandidate,
        hasQueryArtist: Boolean,
        queryTitleLength: Int,
        isSpeedEdit: Boolean
    ): Boolean {
        if (eval.hasHardBadVersion || eval.hasVersionMismatch) return false
        val c = eval.candidate

        val minTitleSim = if (queryTitleLength <= 4) 0.92 else 0.75
        val diff = c.durationDiffMs

        return if (hasQueryArtist) {
            val durOk = when {
                diff == null -> true
                isSpeedEdit -> diff <= 120_000L
                diff <= 12_000L -> true
                diff <= 25_000L && c.titleSim >= 0.90 && c.artistSim >= 0.80 -> true
                else -> false
            }
            c.titleSim >= minTitleSim && c.artistSim >= 0.65 && durOk
        } else {
            // Không có tên nghệ sĩ: bắt buộc tiêu đề rất sát VÀ thời lượng lệch <= 10 giây
            diff != null && diff <= 10_000L && c.titleSim >= max(minTitleSim, 0.88)
        }
    }

    private fun formatFlagLabel(flag: VersionFlag): String = when (flag) {
        VersionFlag.KARAOKE -> "Karaoke"
        VersionFlag.TRIBUTE -> "Tribute/Cover"
        VersionFlag.INSTRUMENTAL -> "Instrumental"
        VersionFlag.COVER -> "Cover"
        VersionFlag.LIVE -> "Live"
        VersionFlag.REMIX -> "Remix"
        VersionFlag.ACOUSTIC -> "Acoustic"
        VersionFlag.TV_SIZE -> "TV Size"
        VersionFlag.SPEED_EDIT -> "Sped/Slowed"
    }

    private fun detectStoreOrder(sample: String): List<String> = when {
        KANA_PATTERN.containsMatchIn(sample) -> listOf("JP", "US")
        HANGUL_PATTERN.containsMatchIn(sample) -> listOf("KR", "US")
        VIET_DIACRITIC_PATTERN.containsMatchIn(sample) -> listOf("VN", "US")
        HAN_PATTERN.containsMatchIn(sample) -> listOf("US", "JP", "TW")
        else -> listOf("US", "JP")
    }

    private fun collectRemoteHits(
        queries: List<String>,
        scriptSample: String,
        includeSecondaryStores: Boolean,
        includeDeezer: Boolean
    ): List<RemoteTrackHit> {
        val stores = detectStoreOrder(scriptSample)
        val hits = mutableListOf<RemoteTrackHit>()

        val primaryStore = stores.first()
        for (q in queries) {
            hits.addAll(searchItunesCandidates(q, primaryStore))
            if (hits.size >= 12 && !includeSecondaryStores) break
        }

        val secondaryStores = if (includeSecondaryStores) {
            stores.drop(1)
        } else {
            if (hits.isEmpty()) stores.drop(1).take(1) else emptyList()
        }
        for (store in secondaryStores) {
            for (q in queries.take(2)) {
                hits.addAll(searchItunesCandidates(q, store))
            }
        }

        if (includeDeezer) {
            for (q in queries.take(2)) {
                hits.addAll(searchDeezerCandidates(q))
                if (!includeSecondaryStores && hits.size >= 18) break
            }
        }

        return hits.distinctBy { it.id }
    }

    private fun searchItunesCandidates(query: String, country: String): List<RemoteTrackHit> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&country=$country&media=music&entity=song&limit=10"
        val body = httpGetString(url) ?: return emptyList()
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RemoteTrackHit>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val wrapperType = obj.optString("wrapperType")
            val kind = obj.optString("kind")
            if (wrapperType.isNotBlank() && wrapperType != "track") continue
            if (kind.isNotBlank() && kind != "song") continue

            val trackName = obj.optString("trackName").trim()
            val artistName = obj.optString("artistName").trim()
            if (trackName.isBlank() || artistName.isBlank()) continue

            val trackId = obj.optLong("trackId", 0L)
            val id = if (trackId > 0L) "iTunes-$country:$trackId" else "iTunes-$country:${trackName.hashCode()}:${artistName.hashCode()}"
            val album = obj.optString("collectionName").trim().takeIf { it.isNotEmpty() }
            val art = obj.optString("artworkUrl100")
                .takeIf { it.isNotBlank() }
                ?.replace(Regex("/\\d+x\\d+bb(?=\\.|\\?|$)"), "/600x600bb")
            val durMs = obj.optLong("trackTimeMillis", 0L)
            val genre = normalizeGenre(obj.optString("primaryGenreName"))

            out.add(
                RemoteTrackHit(
                    id = id,
                    title = trackName,
                    artist = artistName,
                    album = album,
                    genre = genre,
                    artworkUrl = art,
                    durationMs = durMs,
                    sourceName = "iTunes-$country"
                )
            )
        }
        return out
    }

    private fun searchDeezerCandidates(query: String): List<RemoteTrackHit> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.deezer.com/search?q=$encoded&limit=10"
        val body = httpGetString(url) ?: return emptyList()
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RemoteTrackHit>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val trackName = obj.optString("title").trim()
            val artistObj = obj.optJSONObject("artist")
            val artistName = artistObj?.optString("name")?.trim().orEmpty()
            if (trackName.isBlank() || artistName.isBlank()) continue

            val trackId = obj.optLong("id", 0L)
            val albumObj = obj.optJSONObject("album")
            val albumId = albumObj?.optLong("id", 0L)?.takeIf { it > 0L }
            val albumTitle = albumObj?.optString("title")?.trim()?.takeIf { it.isNotEmpty() }
            val art = albumObj?.optString("cover_xl")?.takeIf { it.isNotBlank() }
                ?: albumObj?.optString("cover_big")?.takeIf { it.isNotBlank() }
                ?: albumObj?.optString("cover_medium")?.takeIf { it.isNotBlank() }
            val durMs = obj.optLong("duration", 0L) * 1000L

            out.add(
                RemoteTrackHit(
                    id = if (trackId > 0L) "Deezer:$trackId" else "Deezer:${trackName.hashCode()}:${artistName.hashCode()}",
                    title = trackName,
                    artist = artistName,
                    album = albumTitle,
                    genre = null,
                    artworkUrl = art,
                    durationMs = durMs,
                    sourceName = "Deezer",
                    deezerAlbumId = albumId
                )
            )
        }
        return out
    }

    private fun fetchDeezerAlbumGenre(albumId: Long): String? {
        deezerAlbumGenreCache[albumId]?.let { cached ->
            return cached.takeIf { it.isNotEmpty() }
        }
        val body = httpGetString("https://api.deezer.com/album/$albumId") ?: return null
        val normalized = runCatching {
            val obj = JSONObject(body)
            val arr = obj.optJSONObject("genres")?.optJSONArray("data")
            if (arr != null && arr.length() > 0) {
                normalizeGenre(arr.optJSONObject(0)?.optString("name"))
            } else {
                null
            }
        }.getOrNull()
        deezerAlbumGenreCache[albumId] = normalized.orEmpty()
        return normalized
    }

    private fun searchLrclib(
        title: String,
        artist: String,
        targetDurationMs: Long,
        isSpeedEdit: Boolean
    ): String? {
        val cleanTitle = stripBaseTitle(title).ifBlank { title.trim() }
        if (cleanTitle.length < 2) return null
        val cleanArtist = if (isUnknownArtist(artist)) "" else artist.trim()

        val urls = buildList {
            if (cleanArtist.isNotBlank()) {
                val tEnc = URLEncoder.encode(cleanTitle, "UTF-8")
                val aEnc = URLEncoder.encode(cleanArtist, "UTF-8")
                add("https://lrclib.net/api/search?track_name=$tEnc&artist_name=$aEnc")
            }
            val qEnc = URLEncoder.encode(if (cleanArtist.isNotBlank()) "$cleanArtist $cleanTitle" else cleanTitle, "UTF-8")
            add("https://lrclib.net/api/search?q=$qEnc")
        }

        val trackFlags = extractVersionFlags(title)
        var bestLyrics: String? = null
        var bestScore = -1.0

        for (url in urls) {
            val body = httpGetString(url) ?: continue
            val arr = runCatching { JSONArray(body) }.getOrNull() ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                if (synced == null && plain == null) continue

                val hitTitle = obj.optString("trackName")
                val hitArtist = obj.optString("artistName")
                val hitDurMs = (obj.optDouble("duration", 0.0) * 1000.0).toLong()

                val hitFlags = extractVersionFlags(hitTitle)
                if (hitFlags.intersect(HARD_BAD_FLAGS).any { it !in trackFlags }) continue
                if (hitFlags.intersect(VERSION_SENSITIVE_FLAGS).any { it !in trackFlags }) continue

                val titleSim = computeTitleSimilarity(cleanTitle, hitTitle)
                val minTitle = if (normalizeText(cleanTitle).replace(" ", "").length <= 4) 0.92 else 0.80
                if (titleSim < minTitle) continue

                val artistSim = if (cleanArtist.isNotBlank()) {
                    computeArtistSimilarity(cleanArtist, hitArtist)
                } else {
                    0.0
                }
                if (cleanArtist.isNotBlank() && artistSim < 0.60) continue

                val diffMs = if (targetDurationMs > 0L && hitDurMs > 0L) abs(hitDurMs - targetDurationMs) else null
                if (cleanArtist.isBlank() && (diffMs == null || diffMs > 10_000L || titleSim < 0.90)) continue
                val maxDurDiff = if (isSpeedEdit) 120_000L else 15_000L
                if (diffMs != null && diffMs > maxDurDiff) continue

                // Không gắn timestamps .lrc lệch thời lượng cho bản sped-up/slowed
                val useSynced = synced != null && !isSpeedEdit && (diffMs == null || diffMs <= 15_000L)
                val chosenLyrics = if (useSynced) synced else plain ?: continue

                val durBonus = when {
                    diffMs == null -> 0.0
                    diffMs <= 3_000L -> 20.0
                    diffMs <= 8_000L -> 12.0
                    diffMs <= 15_000L -> 5.0
                    else -> -5.0
                }
                val totalScore = titleSim * 50.0 + artistSim * 35.0 + durBonus + if (useSynced) 12.0 else 0.0
                if (totalScore > bestScore) {
                    bestScore = totalScore
                    bestLyrics = chosenLyrics
                }
            }
            if (bestLyrics != null && bestScore >= 75.0) break
        }
        return bestLyrics
    }

    private fun httpGetString(urlStr: String): String? = runCatching {
        if (!urlStr.startsWith("http://", ignoreCase = true) && !urlStr.startsWith("https://", ignoreCase = true)) {
            return@runCatching null
        }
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
        if (!urlStr.startsWith("http://", ignoreCase = true) && !urlStr.startsWith("https://", ignoreCase = true)) {
            return@runCatching null
        }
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
                var total = 0
                while (true) {
                    val r = input.read(buf)
                    if (r == -1) break
                    total += r
                    if (total > MAX_IMAGE_BYTES) return@runCatching null
                    out.write(buf, 0, r)
                }
                out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
