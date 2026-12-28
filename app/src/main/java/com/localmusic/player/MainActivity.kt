package com.localmusic.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val BgDark = Color(0xFF181825)
private val SurfaceDark = Color(0xFF1E1E2E)
private val CardDark = Color(0xFF252538)
private val CardHighlight = Color(0xFF2B3338)
private val DividerDark = Color(0xFF313244)
private val AccentGreen = Color(0xFFA6E3A1)
private val AccentSoft = Color(0x28A6E3A1)
private val DangerRed = Color(0xFFF38BA8)
private val TextPrimary = Color(0xFFCDD6F4)
private val TextMuted = Color(0xFF9399B2)

private enum class AppTab(val label: String, val icon: ImageVector) {
    LIBRARY("Thư viện", Icons.Rounded.LibraryMusic),
    NOW_PLAYING("Đang phát", Icons.Rounded.GraphicEq),
    RECAP("BXH & Recap", Icons.Rounded.BarChart)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = AccentGreen,
                    onPrimary = BgDark,
                    background = BgDark,
                    surface = SurfaceDark,
                    onBackground = TextPrimary,
                    onSurface = TextPrimary
                )
            ) {
                LocalMusicApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalMusicApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vault = remember { MusicVault(context) }
    val stats = remember { ListeningStats(context) }

    var selectedTab by remember { mutableStateOf(AppTab.LIBRARY) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var trackToDelete by remember { mutableStateOf<Track?>(null) }
    var coverRefreshTick by remember { mutableIntStateOf(0) }

    // Trạng thái tự động tìm bìa / tên / lời
    var enrichJob by remember { mutableStateOf<Job?>(null) }
    var enrichDone by remember { mutableIntStateOf(0) }
    var enrichTotal by remember { mutableIntStateOf(0) }
    var isEnriching by remember { mutableStateOf(false) }

    // Trạng thái MediaController
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var currentMediaId by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragValue by remember { mutableFloatStateOf(0f) }

    // Trạng thái lời bài hát & hẹn giờ tắt
    var showLyrics by remember { mutableStateOf(false) }
    var currentLyricsRaw by remember { mutableStateOf<String?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }
    val sleepTimerEndEpochMs by MusicPlaybackService.sleepTimerEndEpochMs.collectAsState()
    val stopAfterCurrentTrack by MusicPlaybackService.stopAfterCurrentTrack.collectAsState()
    val statsVersion by MusicPlaybackService.statsVersion.collectAsState()
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Trạng thái BXH & Recap
    var statsPeriod by remember { mutableStateOf(StatsPeriod.MONTH) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var localStatsTick by remember { mutableIntStateOf(0) }
    var isExportingRecap by remember { mutableStateOf(false) }
    var recapSummary by remember {
        mutableStateOf(
            RecapSummary(
                periodTitle = "Tháng hiện tại",
                totalValidPlays = 0,
                totalListenedMs = 0L,
                uniqueTracks = 0,
                longestStreakDays = 0,
                peakHour = null,
                peakHourLabel = "Chưa có dữ liệu",
                topTracks = emptyList(),
                topArtists = emptyList()
            )
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        tracks = withContext(Dispatchers.IO) { vault.loadTracks() }
    }

    fun startEnrichBatch(targets: List<Track>, forceRefresh: Boolean) {
        if (targets.isEmpty()) {
            Toast.makeText(context, "Không có bài nào cần cập nhật", Toast.LENGTH_SHORT).show()
            return
        }
        enrichJob?.cancel()
        enrichJob = scope.launch {
            isEnriching = true
            enrichDone = 0
            enrichTotal = targets.size
            var updatedCount = 0

            try {
                for (item in targets) {
                    val outcome = MetadataFetcher.enrichTrack(vault, item, forceRefresh)
                    enrichDone += 1
                    if (outcome.updated) {
                        updatedCount += 1
                        val freshTracks = withContext(Dispatchers.IO) { vault.loadTracks() }
                        tracks = freshTracks
                        coverRefreshTick += 1

                        val updatedTrack = freshTracks.firstOrNull { it.id == item.id }
                        val mc = controller
                        if (updatedTrack != null && mc != null && mc.currentMediaItem?.mediaId != updatedTrack.id) {
                            val queueIdx = (0 until mc.mediaItemCount).firstOrNull {
                                mc.getMediaItemAt(it).mediaId == updatedTrack.id
                            }
                            if (queueIdx != null) {
                                mc.replaceMediaItem(queueIdx, updatedTrack.toMediaItem(vault))
                            }
                        }
                    }
                    if (targets.size > 1) delay(250L)
                }
                val msg = if (updatedCount > 0) {
                    "Đã tự cập nhật bìa/tên/lời cho $updatedCount/${targets.size} bài"
                } else {
                    "Chưa tìm thấy thông tin mới hơn"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } finally {
                isEnriching = false
                enrichJob = null
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            val previousIds = tracks.map { it.id }.toSet()
            val (count, updated) = withContext(Dispatchers.IO) { vault.importUris(uris) }
            tracks = updated
            isImporting = false

            if (count > 0) {
                Toast.makeText(
                    context,
                    "Đã nạp $count bài vào két — đang tự tìm bìa & lời...",
                    Toast.LENGTH_SHORT
                ).show()
                val newlyImported = updated.filter { it.id !in previousIds }
                if (newlyImported.isNotEmpty()) {
                    startEnrichBatch(newlyImported, forceRefresh = false)
                }
            } else {
                Toast.makeText(context, "Không thể nạp file đã chọn", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = stats.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Không thể mở file để ghi")
                }
            }
            if (result.isSuccess) {
                Toast.makeText(context, "Đã sao lưu lịch sử nghe JSON", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Lỗi khi sao lưu dữ liệu", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() } ?: error("Không thể đọc file backup")
                    stats.importBackupJson(raw)
                }
            }
            result.onSuccess { added ->
                localStatsTick += 1
                Toast.makeText(
                    context,
                    if (added > 0) "Đã khôi phục thêm $added lượt nghe" else "Không có lượt nghe mới nào",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(context, "File backup JSON không hợp lệ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    DisposableEffect(context) {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicPlaybackService::class.java)
        )
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        var activeController: MediaController? = null

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentMediaId = mediaItem?.mediaId
                val mc = activeController
                positionMs = (mc?.currentPosition ?: 0L).coerceAtLeast(0L)
                durationMs = (mc?.duration ?: 0L).coerceAtLeast(0L)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = activeController?.duration ?: 0L
                if (dur > 0L) durationMs = dur
            }

            override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                shuffleEnabled = enabled
            }

            override fun onRepeatModeChanged(mode: Int) {
                repeatMode = mode
            }
        }

        controllerFuture.addListener({
            runCatching { controllerFuture.get() }.onSuccess { mc ->
                activeController = mc
                controller = mc
                mc.addListener(listener)
                isPlaying = mc.isPlaying
                shuffleEnabled = mc.shuffleModeEnabled
                repeatMode = mc.repeatMode
                currentMediaId = mc.currentMediaItem?.mediaId
                positionMs = mc.currentPosition.coerceAtLeast(0L)
                durationMs = mc.duration.coerceAtLeast(0L)
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            activeController?.removeListener(listener)
            MediaController.releaseFuture(controllerFuture)
            controller = null
        }
    }

    LaunchedEffect(controller, isPlaying, isDraggingSlider) {
        val mc = controller ?: return@LaunchedEffect
        while (true) {
            if (!isDraggingSlider) {
                positionMs = mc.currentPosition.coerceAtLeast(0L)
                val dur = mc.duration
                if (dur > 0L) durationMs = dur
            }
            delay(400L)
        }
    }

    LaunchedEffect(sleepTimerEndEpochMs) {
        if (sleepTimerEndEpochMs <= 0L) return@LaunchedEffect
        while (sleepTimerEndEpochMs > System.currentTimeMillis()) {
            nowEpochMs = System.currentTimeMillis()
            delay(1_000L)
        }
        nowEpochMs = System.currentTimeMillis()
    }

    val currentTrack = remember(tracks, currentMediaId) {
        tracks.firstOrNull { it.id == currentMediaId }
    }

    LaunchedEffect(currentTrack?.id, currentTrack?.lyricsFileName, coverRefreshTick) {
        currentLyricsRaw = currentTrack?.let { tr ->
            withContext(Dispatchers.IO) { vault.loadLyrics(tr) }
        }
    }

    LaunchedEffect(selectedTab, statsVersion, localStatsTick, statsPeriod, selectedMonth, selectedYear, tracks) {
        recapSummary = withContext(Dispatchers.IO) {
            stats.buildRecap(
                period = statsPeriod,
                vaultTracks = tracks,
                selectedMonth = selectedMonth,
                selectedYear = selectedYear
            )
        }
    }

    val totalVaultBytes = remember(tracks) { tracks.sumOf { it.sizeBytes } }
    val filteredTracks = remember(tracks, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) tracks
        else tracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true)
        }
    }

    fun playAt(index: Int, openPlayer: Boolean = false) {
        val mc = controller ?: return
        if (index !in tracks.indices) return
        val items = tracks.map { it.toMediaItem(vault) }
        mc.setMediaItems(items, index, 0L)
        mc.prepare()
        mc.play()
        currentMediaId = tracks[index].id
        if (openPlayer) selectedTab = AppTab.NOW_PLAYING
    }

    fun confirmDelete(track: Track) {
        scope.launch {
            val updated = withContext(Dispatchers.IO) { vault.deleteTrack(track.id) }
            tracks = updated
            controller?.let { mc ->
                val queueIdx = (0 until mc.mediaItemCount).firstOrNull {
                    mc.getMediaItemAt(it).mediaId == track.id
                }
                if (queueIdx != null) {
                    mc.removeMediaItem(queueIdx)
                    if (mc.mediaItemCount == 0) {
                        mc.stop()
                        currentMediaId = null
                        isPlaying = false
                        positionMs = 0L
                        durationMs = 0L
                    } else {
                        currentMediaId = mc.currentMediaItem?.mediaId
                    }
                }
            }
            Toast.makeText(context, "Đã xóa khỏi két app", Toast.LENGTH_SHORT).show()
        }
    }

    val remainingSleepSec = ((sleepTimerEndEpochMs - nowEpochMs) / 1000L).coerceAtLeast(0L)
    val sleepBadgeText = when {
        stopAfterCurrentTrack -> "Tắt sau bài này"
        sleepTimerEndEpochMs > nowEpochMs -> "Tắt sau ${formatTime(remainingSleepSec * 1000L)}"
        else -> null
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark),
                title = {
                    Column {
                        Text(
                            text = when (selectedTab) {
                                AppTab.LIBRARY -> "LocalMusic"
                                AppTab.NOW_PLAYING -> "Đang phát"
                                AppTab.RECAP -> "BXH & Recap"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextPrimary
                        )
                        val subtitle = when (selectedTab) {
                            AppTab.LIBRARY -> "${tracks.size} bài • ${formatSize(totalVaultBytes)} trong két kín"
                            AppTab.NOW_PLAYING -> sleepBadgeText ?: "Phát nền sạch quảng cáo"
                            AppTab.RECAP -> recapSummary.periodTitle
                        }
                        Text(text = subtitle, fontSize = 12.sp, color = TextMuted)
                    }
                },
                actions = {
                    when (selectedTab) {
                        AppTab.LIBRARY -> {
                            IconButton(
                                enabled = !isEnriching && tracks.isNotEmpty(),
                                onClick = {
                                    val targets = tracks.filter { tr ->
                                        tr.artist.isBlank() ||
                                            tr.artist.equals("Không rõ nghệ sĩ", ignoreCase = true) ||
                                            vault.coverFile(tr)?.exists() != true ||
                                            vault.lyricsFile(tr)?.exists() != true
                                    }
                                    startEnrichBatch(targets, forceRefresh = false)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Tự điền bìa và lời cho các bài thiếu",
                                    tint = if (isEnriching || tracks.isEmpty()) TextMuted else AccentGreen
                                )
                            }
                        }
                        AppTab.NOW_PLAYING -> {
                            IconButton(
                                onClick = {
                                    if (controller == null) {
                                        Toast.makeText(context, "Hãy phát một bài trước khi hẹn giờ", Toast.LENGTH_SHORT).show()
                                    } else {
                                        showSleepDialog = true
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = "Hẹn giờ tắt",
                                    tint = if (sleepBadgeText != null) AccentGreen else TextPrimary
                                )
                            }
                        }
                        AppTab.RECAP -> Unit
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == AppTab.LIBRARY) {
                FloatingActionButton(
                    onClick = { importLauncher.launch(arrayOf("audio/*")) },
                    containerColor = AccentGreen,
                    contentColor = BgDark
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Nạp nhạc vào két")
                }
            }
        },
        bottomBar = {
            Column {
                if (selectedTab != AppTab.NOW_PLAYING && currentTrack != null) {
                    MiniPlayerBar(
                        track = currentTrack,
                        vault = vault,
                        coverTick = coverRefreshTick,
                        isPlaying = isPlaying,
                        onOpen = { selectedTab = AppTab.NOW_PLAYING },
                        onTogglePlay = {
                            val mc = controller ?: return@MiniPlayerBar
                            if (mc.isPlaying) mc.pause() else mc.play()
                        },
                        onNext = { controller?.seekToNextMediaItem() }
                    )
                }
                NavigationBar(containerColor = SurfaceDark) {
                    AppTab.entries.forEach { tab ->
                        val active = selectedTab == tab
                        NavigationBarItem(
                            selected = active,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BgDark,
                                selectedTextColor = AccentGreen,
                                indicatorColor = AccentGreen,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                AppTab.LIBRARY -> LibraryTabContent(
                    tracks = tracks,
                    filteredTracks = filteredTracks,
                    vault = vault,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    currentMediaId = currentMediaId,
                    isImporting = isImporting,
                    isEnriching = isEnriching,
                    enrichDone = enrichDone,
                    enrichTotal = enrichTotal,
                    coverTick = coverRefreshTick,
                    onCancelEnrich = { enrichJob?.cancel() },
                    onImportClick = { importLauncher.launch(arrayOf("audio/*")) },
                    onPlayTrack = { track ->
                        val fullIndex = tracks.indexOfFirst { it.id == track.id }
                        if (fullIndex >= 0) playAt(fullIndex)
                    },
                    onRefreshTrack = { track ->
                        startEnrichBatch(listOf(track), forceRefresh = true)
                    },
                    onDeleteTrack = { trackToDelete = it }
                )

                AppTab.NOW_PLAYING -> NowPlayingTabContent(
                    track = currentTrack,
                    vault = vault,
                    coverTick = coverRefreshTick,
                    lyricsRaw = currentLyricsRaw,
                    showLyrics = showLyrics,
                    onToggleLyrics = { showLyrics = !showLyrics },
                    isPlaying = isPlaying,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    isDraggingSlider = isDraggingSlider,
                    sliderDragValue = sliderDragValue,
                    sleepBadgeText = sleepBadgeText,
                    isEnriching = isEnriching,
                    onDragStartOrChange = {
                        isDraggingSlider = true
                        sliderDragValue = it
                    },
                    onDragFinish = {
                        val target = sliderDragValue.toLong()
                        controller?.seekTo(target)
                        positionMs = target
                        isDraggingSlider = false
                    },
                    onSeekTo = { targetMs ->
                        controller?.seekTo(targetMs)
                        positionMs = targetMs
                    },
                    onTogglePlay = {
                        val mc = controller ?: return@NowPlayingTabContent
                        if (mc.isPlaying) mc.pause() else mc.play()
                    },
                    onPrev = { controller?.seekToPreviousMediaItem() },
                    onNext = { controller?.seekToNextMediaItem() },
                    onToggleShuffle = {
                        val mc = controller ?: return@NowPlayingTabContent
                        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
                    },
                    onCycleRepeat = {
                        val mc = controller ?: return@NowPlayingTabContent
                        mc.repeatMode = when (mc.repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                    },
                    onRefreshMetadata = {
                        currentTrack?.let { startEnrichBatch(listOf(it), forceRefresh = true) }
                    },
                    onOpenSleepTimer = { showSleepDialog = true },
                    onGoToLibrary = { selectedTab = AppTab.LIBRARY }
                )

                AppTab.RECAP -> RecapTabContent(
                    recap = recapSummary,
                    vault = vault,
                    vaultTracks = tracks,
                    coverTick = coverRefreshTick,
                    statsPeriod = statsPeriod,
                    selectedMonth = selectedMonth,
                    selectedYear = selectedYear,
                    isExporting = isExportingRecap,
                    onSelectPeriod = { statsPeriod = it },
                    onChangeMonth = { delta ->
                        val next = selectedMonth.plusMonths(delta.toLong())
                        if (next <= YearMonth.now()) selectedMonth = next
                    },
                    onChangeYear = { delta ->
                        val next = selectedYear + delta
                        if (next <= LocalDate.now().year) selectedYear = next
                    },
                    onExportCard = {
                        scope.launch {
                            isExportingRecap = true
                            val result = withContext(Dispatchers.IO) {
                                RecapCardExporter.exportToGallery(context, recapSummary, vault)
                            }
                            isExportingRecap = false
                            result.onSuccess { info ->
                                Toast.makeText(
                                    context,
                                    "Đã lưu ảnh Recap tại ${info.displayPath}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure {
                                Toast.makeText(context, "Không thể xuất ảnh Recap", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onBackupJson = {
                        val name = "localmusic_backup_${LocalDate.now()}.json"
                        exportBackupLauncher.launch(name)
                    },
                    onRestoreJson = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onPlayStatTrack = { stat ->
                        val idx = tracks.indexOfFirst { it.id == stat.trackId }
                        if (idx >= 0) {
                            playAt(idx, openPlayer = true)
                        } else {
                            Toast.makeText(context, "Bài này đã bị xóa khỏi két", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    trackToDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { trackToDelete = null },
            containerColor = SurfaceDark,
            title = { Text("Xóa khỏi két?", color = TextPrimary) },
            text = {
                Text(
                    "Bài \"${pending.title}\" sẽ bị xóa khỏi bộ nhớ riêng của app. Lịch sử Recap các tháng cũ vẫn được giữ lại.",
                    color = TextMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        trackToDelete = null
                        confirmDelete(pending)
                    }
                ) { Text("Xóa", color = DangerRed) }
            },
            dismissButton = {
                TextButton(onClick = { trackToDelete = null }) {
                    Text("Hủy", color = TextPrimary)
                }
            }
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = SurfaceDark,
            title = { Text("Hẹn giờ tắt nhạc", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val options = listOf(15, 30, 45, 60)
                    options.forEach { min ->
                        TextButton(
                            onClick = {
                                MusicPlaybackService.setStopAfterCurrentTrack(false)
                                MusicPlaybackService.setSleepTimerMinutes(min)
                                showSleepDialog = false
                                Toast.makeText(context, "Sẽ tắt nhạc sau $min phút", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Sau $min phút",
                                color = TextPrimary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            MusicPlaybackService.setStopAfterCurrentTrack(true)
                            showSleepDialog = false
                            Toast.makeText(context, "Sẽ dừng sau khi hết bài hiện tại", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Dừng sau khi hết bài hiện tại",
                            color = AccentGreen,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (sleepBadgeText != null) {
                        HorizontalDivider(color = DividerDark, modifier = Modifier.padding(vertical = 4.dp))
                        TextButton(
                            onClick = {
                                MusicPlaybackService.cancelSleepTimer()
                                showSleepDialog = false
                                Toast.makeText(context, "Đã hủy hẹn giờ tắt", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Hủy hẹn giờ hiện tại",
                                color = DangerRed,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepDialog = false }) {
                    Text("Đóng", color = TextMuted)
                }
            }
        )
    }
}

@Composable
private fun LibraryTabContent(
    tracks: List<Track>,
    filteredTracks: List<Track>,
    vault: MusicVault,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    currentMediaId: String?,
    isImporting: Boolean,
    isEnriching: Boolean,
    enrichDone: Int,
    enrichTotal: Int,
    coverTick: Int,
    onCancelEnrich: () -> Unit,
    onImportClick: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onRefreshTrack: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (isImporting) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = AccentGreen,
                trackColor = CardDark
            )
        }

        if (isEnriching && enrichTotal > 0) {
            Surface(color = CardHighlight, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = AccentGreen
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Đang tự tìm bìa & lời ($enrichDone/$enrichTotal)...",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelEnrich) {
                        Text("Dừng", color = DangerRed, fontSize = 12.sp)
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = AccentGreen,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Két nhạc đang trống",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Chọn các file nhạc để chép thẳng vào bộ nhớ riêng của app. App sẽ tự kéo tên chuẩn, ảnh bìa và lời bài hát.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onImportClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentGreen,
                            contentColor = BgDark
                        )
                    ) {
                        Text("Nạp nhạc vào két", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Tìm bài hát hoặc nghệ sĩ...", color = TextMuted, fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = TextMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGreen,
                    unfocusedBorderColor = DividerDark,
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )

            if (filteredTracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Không tìm thấy bài phù hợp", color = TextMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredTracks, key = { it.id }) { track ->
                        val isCurrent = track.id == currentMediaId
                        var menuExpanded by remember { mutableStateOf(false) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) CardHighlight else CardDark)
                                .clickable { onPlayTrack(track) }
                                .padding(10.dp)
                        ) {
                            TrackCover(
                                coverFile = vault.coverFile(track),
                                sizeDp = 50,
                                refreshTick = coverTick
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = if (isCurrent) AccentGreen else TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${track.artist} • ${formatTime(track.durationMs)}",
                                        color = TextMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!track.lyricsFileName.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(AccentSoft)
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text("LRC", color = AccentGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Tùy chọn bài hát",
                                        tint = TextMuted
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = SurfaceDark
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Phát ngay", color = TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onPlayTrack(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Tìm lại bìa & lời", color = TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onRefreshTrack(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Xóa khỏi két", color = DangerRed) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteTrack(track)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingTabContent(
    track: Track?,
    vault: MusicVault,
    coverTick: Int,
    lyricsRaw: String?,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    positionMs: Long,
    durationMs: Long,
    isDraggingSlider: Boolean,
    sliderDragValue: Float,
    sleepBadgeText: String?,
    isEnriching: Boolean,
    onDragStartOrChange: (Float) -> Unit,
    onDragFinish: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRefreshMetadata: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onGoToLibrary: () -> Unit
) {
    if (track == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = AccentGreen,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Chưa có bài nào đang phát", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onGoToLibrary,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = BgDark)
                ) {
                    Text("Chọn bài từ thư viện", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    val syncedLines = remember(lyricsRaw) {
        lyricsRaw?.let { MetadataFetcher.parseLrc(it) }.orEmpty()
    }
    val activeLyricIndex = remember(syncedLines, positionMs) {
        if (syncedLines.isEmpty()) -1
        else syncedLines.indexOfLast { it.timeMs <= positionMs }
    }
    val lyricListState = rememberLazyListState()

    LaunchedEffect(activeLyricIndex, showLyrics) {
        if (showLyrics && activeLyricIndex >= 0 && activeLyricIndex < syncedLines.size) {
            lyricListState.animateScrollToItem((activeLyricIndex - 1).coerceAtLeast(0))
        }
    }

    val effectiveDuration = if (durationMs > 0L) durationMs else track.durationMs
    val maxRange = effectiveDuration.coerceAtLeast(1L).toFloat()
    val shownPosition = if (isDraggingSlider) sliderDragValue else positionMs.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Khu vực Ảnh bìa / Lời bài hát
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (!showLyrics) {
                TrackCover(
                    coverFile = vault.coverFile(track),
                    sizeDp = 300,
                    refreshTick = coverTick,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                )
            } else {
                Surface(
                    color = CardDark,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    when {
                        syncedLines.isNotEmpty() -> {
                            LazyColumn(
                                state = lyricListState,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(syncedLines) { idx, line ->
                                    val isCurrentLine = idx == activeLyricIndex
                                    Text(
                                        text = line.text,
                                        color = if (isCurrentLine) AccentGreen else TextMuted,
                                        fontSize = if (isCurrentLine) 19.sp else 15.sp,
                                        fontWeight = if (isCurrentLine) FontWeight.Bold else FontWeight.Normal,
                                        lineHeight = 25.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSeekTo(line.timeMs) }
                                            .padding(vertical = 4.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                        !lyricsRaw.isNullOrBlank() -> {
                            Text(
                                text = lyricsRaw,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                lineHeight = 24.sp,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp)
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = TextMuted, modifier = Modifier.size(44.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Chưa có lời bài hát", color = TextMuted, fontSize = 14.sp)
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    enabled = !isEnriching,
                                    onClick = onRefreshMetadata
                                ) {
                                    Text("Tìm bìa & lời ngay", color = AccentGreen)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = track.title,
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = track.artist,
            color = TextMuted,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Thanh tua nhạc
        Slider(
            value = shownPosition.coerceIn(0f, maxRange),
            onValueChange = onDragStartOrChange,
            onValueChangeFinished = onDragFinish,
            valueRange = 0f..maxRange,
            colors = SliderDefaults.colors(
                thumbColor = AccentGreen,
                activeTrackColor = AccentGreen,
                inactiveTrackColor = DividerDark
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatTime(shownPosition.toLong()), color = TextMuted, fontSize = 12.sp)
            Text(formatTime(effectiveDuration), color = TextMuted, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Hàng điều khiển chính
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Trộn bài",
                    tint = if (shuffleEnabled) AccentGreen else TextMuted
                )
            }
            IconButton(onClick = onPrev) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Bài trước",
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            FilledIconButton(
                onClick = onTogglePlay,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = AccentGreen,
                    contentColor = BgDark
                ),
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Tạm dừng" else "Phát",
                    modifier = Modifier.size(36.dp)
                )
            }
            IconButton(onClick = onNext) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Bài kế tiếp",
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = "Lặp lại",
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) AccentGreen else TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Hàng nút phụ: Bìa/Lời, Tìm lại metadata, Hẹn giờ tắt
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TextButton(onClick = onToggleLyrics) {
                Icon(
                    imageVector = if (showLyrics) Icons.Rounded.Image else Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = AccentGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (showLyrics) "Xem bìa" else "Lời nhạc", color = TextPrimary, fontSize = 13.sp)
            }
            TextButton(
                enabled = !isEnriching,
                onClick = onRefreshMetadata
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (isEnriching) TextMuted else AccentGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tìm bìa/lời", color = if (isEnriching) TextMuted else TextPrimary, fontSize = 13.sp)
            }
            TextButton(onClick = onOpenSleepTimer) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = if (sleepBadgeText != null) AccentGreen else TextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (sleepBadgeText != null) "Hẹn bật" else "Hẹn tắt", color = TextPrimary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun RecapTabContent(
    recap: RecapSummary,
    vault: MusicVault,
    vaultTracks: List<Track>,
    coverTick: Int,
    statsPeriod: StatsPeriod,
    selectedMonth: YearMonth,
    selectedYear: Int,
    isExporting: Boolean,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onChangeMonth: (Int) -> Unit,
    onChangeYear: (Int) -> Unit,
    onExportCard: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onPlayStatTrack: (TrackStat) -> Unit
) {
    val tracksById = remember(vaultTracks) { vaultTracks.associateBy { it.id } }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StatsPeriod.entries) { period ->
                    FilterChip(
                        selected = statsPeriod == period,
                        onClick = { onSelectPeriod(period) },
                        label = { Text(period.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentGreen,
                            selectedLabelColor = BgDark,
                            containerColor = CardDark,
                            labelColor = TextPrimary
                        )
                    )
                }
            }
        }

        if (statsPeriod == StatsPeriod.MONTH || statsPeriod == StatsPeriod.YEAR) {
            item {
                val canGoNext = if (statsPeriod == StatsPeriod.MONTH) {
                    selectedMonth < YearMonth.now()
                } else {
                    selectedYear < LocalDate.now().year
                }
                Surface(color = CardDark, shape = RoundedCornerShape(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (statsPeriod == StatsPeriod.MONTH) onChangeMonth(-1) else onChangeYear(-1)
                        }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Trước", tint = TextPrimary)
                        }
                        Text(
                            text = if (statsPeriod == StatsPeriod.MONTH) {
                                String.format(Locale.US, "Tháng %02d/%d", selectedMonth.monthValue, selectedMonth.year)
                            } else {
                                "Năm $selectedYear"
                            },
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        IconButton(
                            enabled = canGoNext,
                            onClick = {
                                if (statsPeriod == StatsPeriod.MONTH) onChangeMonth(1) else onChangeYear(1)
                            }
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Sau",
                                tint = if (canGoNext) TextPrimary else DividerDark
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox("THỜI GIAN NGHE", formatListenDuration(recap.totalListenedMs), Modifier.weight(1f))
                    StatBox("LƯỢT NGHE HỢP LỆ", "${recap.totalValidPlays} lượt", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox("CHUỖI NGHE LIÊN TIẾP", "${recap.longestStreakDays} ngày", Modifier.weight(1f))
                    StatBox("GIỜ ĐỈNH NHẤT", recap.peakHourLabel, Modifier.weight(1f))
                }
                Text(
                    text = "Chỉ tính 1 lượt hợp lệ khi nghe ≥ 30 giây hoặc ≥ 50% thời lượng bài (${recap.uniqueTracks} bài khác nhau).",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !isExporting,
                    onClick = onExportCard,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = BgDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = BgDark)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Xuất ảnh thẻ Recap 9:16 vào Thư viện", fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onBackupJson, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sao lưu JSON", color = TextPrimary, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onRestoreJson, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Khôi phục JSON", color = TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Text(
                text = "TOP BÀI HÁT NGHE NHIỀU NHẤT",
                color = AccentGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (recap.topTracks.isEmpty()) {
            item {
                Surface(color = CardDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Chưa có lượt nghe hợp lệ trong giai đoạn này. Cứ nghe nhạc như bình thường, hệ thống sẽ tự thống kê ở nền.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            itemsIndexed(recap.topTracks.take(20), key = { _, stat -> stat.trackId }) { idx, stat ->
                val liveTrack = tracksById[stat.trackId]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardDark)
                        .clickable { onPlayStatTrack(stat) }
                        .padding(10.dp)
                ) {
                    Text(
                        text = "#${idx + 1}",
                        color = if (idx < 3) AccentGreen else TextMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(34.dp)
                    )
                    TrackCover(
                        coverFile = liveTrack?.let { vault.coverFile(it) },
                        sizeDp = 44,
                        refreshTick = coverTick
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stat.title,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (stat.isInVault) stat.artist else "${stat.artist} • Đã xóa khỏi két",
                            color = TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${stat.playCount} lượt", color = AccentGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(formatListenDuration(stat.totalListenedMs), color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }

        if (recap.topArtists.isNotEmpty()) {
            item {
                Text(
                    text = "TOP NGHỆ SĨ",
                    color = AccentGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            itemsIndexed(recap.topArtists.take(10)) { idx, artist ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "${idx + 1}.",
                        color = if (idx < 3) AccentGreen else TextMuted,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp)
                    )
                    Text(
                        text = artist.artist,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${artist.playCount} lượt • ${formatListenDuration(artist.totalListenedMs)}",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    track: Track,
    vault: MusicVault,
    coverTick: Int,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        color = CardDark,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
    ) {
        Column {
            HorizontalDivider(color = DividerDark, thickness = 1.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                TrackCover(coverFile = vault.coverFile(track), sizeDp = 42, refreshTick = coverTick)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Tạm dừng" else "Phát",
                        tint = AccentGreen
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Bài tiếp theo", tint = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = CardDark, shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, color = TextMuted, fontSize = 10.sp, letterSpacing = 0.5.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrackCover(
    coverFile: File?,
    sizeDp: Int,
    refreshTick: Int,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = coverFile?.absolutePath,
        key2 = refreshTick,
        key3 = coverFile?.exists()
    ) {
        value = coverFile?.takeIf { it.exists() }?.let { file ->
            withContext(Dispatchers.IO) {
                decodeSampledBitmap(file, sizeDp * 3)
            }
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(DividerDark),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = AccentGreen,
                modifier = Modifier.size((sizeDp * 0.45f).dp)
            )
        }
    }
}

private fun decodeSampledBitmap(file: File, reqPx: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var inSampleSize = 1
        while (bounds.outHeight / inSampleSize > reqPx || bounds.outWidth / inSampleSize > reqPx) {
            inSampleSize *= 2
        }
        BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            .let { BitmapFactory.decodeFile(file.absolutePath, it) }
    }.getOrNull()
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}

private fun formatListenDuration(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L -> "${hours}g ${minutes}p"
        totalMinutes > 0L -> "$totalMinutes phút"
        else -> "${(ms / 1000L).coerceAtLeast(0L)} giây"
    }
}

private fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
