package com.localmusic.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

data class PlayLog(
    val trackId: String,
    val titleSnapshot: String,
    val artistSnapshot: String,
    val timestampMs: Long,
    val listenedMs: Long,
    val trackDurationMs: Long
)

enum class StatsPeriod(val label: String) {
    WEEK("7 ngày"),
    MONTH("Tháng"),
    YEAR("Năm"),
    ALL("Tất cả")
}

data class TrackStat(
    val trackId: String,
    val title: String,
    val artist: String,
    val coverFileName: String?,
    val playCount: Int,
    val totalListenedMs: Long,
    val isInVault: Boolean
)

data class ArtistStat(
    val artist: String,
    val playCount: Int,
    val totalListenedMs: Long
)

data class RecapSummary(
    val periodTitle: String,
    val totalValidPlays: Int,
    val totalListenedMs: Long,
    val uniqueTracks: Int,
    val longestStreakDays: Int,
    val peakHour: Int?,
    val peakHourLabel: String,
    val topTracks: List<TrackStat>,
    val topArtists: List<ArtistStat>
)

class ListeningStats(context: Context) {
    private val appContext = context.applicationContext
    private val logsFile = File(appContext.filesDir, "play_logs.json")
    private val lock = Any()

    companion object {
        const val MIN_LISTEN_FLOOR_MS = 5_000L
        const val VALID_PLAY_MS = 30_000L
        const val VALID_PLAY_RATIO = 0.5

        fun isValidPlay(listenedMs: Long, trackDurationMs: Long): Boolean {
            if (listenedMs < MIN_LISTEN_FLOOR_MS) return false
            if (trackDurationMs > 0L) {
                val halfDuration = (trackDurationMs * VALID_PLAY_RATIO).toLong()
                return listenedMs >= VALID_PLAY_MS || listenedMs >= halfDuration
            }
            return listenedMs >= VALID_PLAY_MS
        }
    }

    fun loadLogs(): List<PlayLog> = synchronized(lock) {
        if (!logsFile.exists()) return emptyList()
        runCatching {
            parseLogsArray(JSONArray(logsFile.readText()))
        }.getOrElse { emptyList() }
    }

    fun recordPlay(
        trackId: String,
        title: String,
        artist: String,
        listenedMs: Long,
        trackDurationMs: Long,
        timestampMs: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        if (!isValidPlay(listenedMs, trackDurationMs)) return false
        val updated = loadLogs().toMutableList()
        updated.add(
            PlayLog(
                trackId = trackId,
                titleSnapshot = title.ifBlank { "Bản nhạc" },
                artistSnapshot = artist.ifBlank { "Không rõ nghệ sĩ" },
                timestampMs = timestampMs,
                listenedMs = listenedMs,
                trackDurationMs = trackDurationMs.coerceAtLeast(0L)
            )
        )
        saveLogs(updated)
        true
    }

    fun availableMonths(): List<YearMonth> {
        val zone = ZoneId.systemDefault()
        val set = sortedSetOf<YearMonth>(compareByDescending { it })
        set.add(YearMonth.now(zone))
        loadLogs().forEach { log ->
            val ym = YearMonth.from(Instant.ofEpochMilli(log.timestampMs).atZone(zone))
            set.add(ym)
        }
        return set.toList()
    }

    fun availableYears(): List<Int> {
        val zone = ZoneId.systemDefault()
        val set = sortedSetOf<Int>(compareByDescending { it })
        set.add(LocalDate.now(zone).year)
        loadLogs().forEach { log ->
            val year = Instant.ofEpochMilli(log.timestampMs).atZone(zone).year
            set.add(year)
        }
        return set.toList()
    }

    fun buildRecap(
        period: StatsPeriod,
        vaultTracks: List<Track>,
        selectedMonth: YearMonth = YearMonth.now(),
        selectedYear: Int = LocalDate.now().year
    ): RecapSummary {
        val zone = ZoneId.systemDefault()
        val weekCutoffMs = Instant.now().minus(7, ChronoUnit.DAYS).toEpochMilli()

        val allLogs = loadLogs()
        val filtered = allLogs.filter { log ->
            when (period) {
                StatsPeriod.WEEK -> log.timestampMs >= weekCutoffMs
                StatsPeriod.MONTH -> {
                    val ym = YearMonth.from(Instant.ofEpochMilli(log.timestampMs).atZone(zone))
                    ym == selectedMonth
                }
                StatsPeriod.YEAR -> {
                    val yr = Instant.ofEpochMilli(log.timestampMs).atZone(zone).year
                    yr == selectedYear
                }
                StatsPeriod.ALL -> true
            }
        }

        val periodTitle = when (period) {
            StatsPeriod.WEEK -> "7 ngày gần nhất"
            StatsPeriod.MONTH -> String.format(
                Locale.US,
                "Tháng %02d/%d",
                selectedMonth.monthValue,
                selectedMonth.year
            )
            StatsPeriod.YEAR -> "Năm $selectedYear"
            StatsPeriod.ALL -> "Mọi thời đại"
        }

        val tracksById = vaultTracks.associateBy { it.id }

        val topTracks = filtered
            .groupBy { it.trackId }
            .map { (trackId, logsForTrack) ->
                val liveTrack = tracksById[trackId]
                val latestLog = logsForTrack.maxByOrNull { it.timestampMs }!!
                TrackStat(
                    trackId = trackId,
                    title = liveTrack?.title ?: latestLog.titleSnapshot,
                    artist = liveTrack?.artist ?: latestLog.artistSnapshot,
                    coverFileName = liveTrack?.coverFileName,
                    playCount = logsForTrack.size,
                    totalListenedMs = logsForTrack.sumOf { it.listenedMs },
                    isInVault = liveTrack != null
                )
            }
            .sortedWith(
                compareByDescending<TrackStat> { it.playCount }
                    .thenByDescending { it.totalListenedMs }
            )

        val topArtists = filtered
            .groupBy { log ->
                val liveArtist = tracksById[log.trackId]?.artist
                (liveArtist ?: log.artistSnapshot).trim().lowercase(Locale.getDefault())
            }
            .map { (_, logsForArtist) ->
                val displayName = logsForArtist
                    .map { tracksById[it.trackId]?.artist ?: it.artistSnapshot }
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key ?: "Không rõ nghệ sĩ"
                ArtistStat(
                    artist = displayName,
                    playCount = logsForArtist.size,
                    totalListenedMs = logsForArtist.sumOf { it.listenedMs }
                )
            }
            .sortedWith(
                compareByDescending<ArtistStat> { it.playCount }
                    .thenByDescending { it.totalListenedMs }
            )

        val peakEntry = filtered
            .groupBy { Instant.ofEpochMilli(it.timestampMs).atZone(zone).hour }
            .maxByOrNull { (_, logsAtHour) -> logsAtHour.sumOf { it.listenedMs } }

        val peakHour = peakEntry?.key
        val peakHourLabel = if (peakHour != null) {
            formatPeakHourLabel(peakHour)
        } else {
            "Chưa có dữ liệu"
        }

        return RecapSummary(
            periodTitle = periodTitle,
            totalValidPlays = filtered.size,
            totalListenedMs = filtered.sumOf { it.listenedMs },
            uniqueTracks = filtered.map { it.trackId }.distinct().size,
            longestStreakDays = computeLongestStreak(filtered, zone),
            peakHour = peakHour,
            peakHourLabel = peakHourLabel,
            topTracks = topTracks,
            topArtists = topArtists
        )
    }

    fun exportBackupJson(): String = synchronized(lock) {
        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("playLogs", encodeLogsArray(loadLogs()))
        }
        root.toString(2)
    }

    fun importBackupJson(rawJson: String): Int = synchronized(lock) {
        val trimmed = rawJson.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONObject(trimmed).getJSONArray("playLogs")
        }
        val incoming = parseLogsArray(array)
        val existing = loadLogs().toMutableList()
        val existingKeys = existing.map { it.trackId to it.timestampMs }.toMutableSet()

        var added = 0
        for (log in incoming) {
            val key = log.trackId to log.timestampMs
            if (existingKeys.add(key)) {
                existing.add(log)
                added++
            }
        }
        if (added > 0) {
            existing.sortBy { it.timestampMs }
            saveLogs(existing)
        }
        added
    }

    private fun computeLongestStreak(logs: List<PlayLog>, zone: ZoneId): Int {
        if (logs.isEmpty()) return 0
        val dates = logs
            .map { Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate() }
            .distinct()
            .sorted()

        var longest = 1
        var current = 1
        for (i in 1 until dates.size) {
            val diff = ChronoUnit.DAYS.between(dates[i - 1], dates[i])
            if (diff == 1L) {
                current++
                if (current > longest) longest = current
            } else {
                current = 1
            }
        }
        return longest
    }

    private fun formatPeakHourLabel(hour: Int): String {
        val period = when (hour) {
            in 5..10 -> "Sáng"
            in 11..13 -> "Trưa"
            in 14..17 -> "Chiều"
            in 18..21 -> "Tối"
            else -> "Cú đêm"
        }
        return String.format(Locale.US, "%s (%02d:00)", period, hour)
    }

    private fun saveLogs(logs: List<PlayLog>) {
        val tmp = File(appContext.filesDir, "play_logs.json.tmp")
        tmp.writeText(encodeLogsArray(logs).toString())
        if (!tmp.renameTo(logsFile)) {
            logsFile.writeText(encodeLogsArray(logs).toString())
            tmp.delete()
        }
    }

    private fun encodeLogsArray(logs: List<PlayLog>): JSONArray {
        val array = JSONArray()
        for (log in logs) {
            val obj = JSONObject().apply {
                put("trackId", log.trackId)
                put("titleSnapshot", log.titleSnapshot)
                put("artistSnapshot", log.artistSnapshot)
                put("timestampMs", log.timestampMs)
                put("listenedMs", log.listenedMs)
                put("trackDurationMs", log.trackDurationMs)
            }
            array.put(obj)
        }
        return array
    }

    private fun parseLogsArray(array: JSONArray): List<PlayLog> {
        return List(array.length()) { index ->
            val obj = array.getJSONObject(index)
            PlayLog(
                trackId = obj.getString("trackId"),
                titleSnapshot = obj.optString("titleSnapshot", "Bản nhạc"),
                artistSnapshot = obj.optString("artistSnapshot", "Không rõ nghệ sĩ"),
                timestampMs = obj.getLong("timestampMs"),
                listenedMs = obj.optLong("listenedMs", 0L),
                trackDurationMs = obj.optLong("trackDurationMs", 0L)
            )
        }
    }
}
