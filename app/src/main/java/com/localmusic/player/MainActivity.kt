package com.localmusic.player

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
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
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private enum class AppTab(val label: String, val icon: ImageVector) {
    LIBRARY("Thư viện", Icons.Rounded.LibraryMusic),
    PLAYLISTS("Danh sách", Icons.Rounded.QueueMusic),
    NOW_PLAYING("Đang phát", Icons.Rounded.GraphicEq),
    RECAP("Recap", Icons.Rounded.BarChart)
}

private enum class PlayerPanelMode(val label: String, val icon: ImageVector) {
    COVER("Đĩa Halo", Icons.Rounded.GraphicEq),
    LYRICS("Lời", Icons.Rounded.Lyrics),
    QUEUE("Hàng chờ", Icons.Rounded.QueueMusic)
}

private const val FILTER_ALL = "__ALL__"
private const val FILTER_FAVORITES = "__FAV__"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Palette.Accent,
                    onPrimary = Palette.Bg,
                    background = Palette.Bg,
                    surface = Palette.Surface,
                    onBackground = Palette.TextPrimary,
                    onSurface = Palette.TextPrimary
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
    val playlistStore = remember { PlaylistStore(context) }
    val stats = remember { ListeningStats(context) }
    val extrasStore = remember { LibraryExtrasStore(context) }

    var selectedTab by remember { mutableStateOf(AppTab.LIBRARY) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }

    // Bộ lọc & thông tin bổ sung (Tim, Theme, Tốc độ, Âm lượng)
    var favorites by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeFilter by remember { mutableStateOf(FILTER_ALL) }
    var sortOption by remember { mutableStateOf(TrackSortOption.RECENT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var playerVolume by remember { mutableFloatStateOf(1.0f) }
    var lastTrackId by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var coverRefreshTick by remember { mutableIntStateOf(0) }

    // Hộp thoại quản lý
    var showControlCenter by remember { mutableStateOf(false) }
    var trackToDelete by remember { mutableStateOf<Track?>(null) }
    var trackIdForEdit by remember { mutableStateOf<String?>(null) }
    var isApplyingLink by remember { mutableStateOf(false) }
    var trackIdForCandidatePicker by remember { mutableStateOf<String?>(null) }
    var candidateList by remember { mutableStateOf<List<TrackCandidate>>(emptyList()) }
    var isSearchingCandidates by remember { mutableStateOf(false) }
    var isApplyingCandidate by remember { mutableStateOf(false) }
    var candidateError by remember { mutableStateOf<String?>(null) }
    var candidateSearchJob by remember { mutableStateOf<Job?>(null) }
    var trackForPlaylistPicker by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingTrackForNewPlaylist by remember { mutableStateOf<Track?>(null) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }
    var playlistIdForTrackPicker by remember { mutableStateOf<String?>(null) }

    // Trạng thái tự tìm bìa & lời
    var enrichJob by remember { mutableStateOf<Job?>(null) }
    var enrichDone by remember { mutableIntStateOf(0) }
    var enrichTotal by remember { mutableIntStateOf(0) }
    var isEnriching by remember { mutableStateOf(false) }

    // Trạng thái phát nhạc
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var currentMediaId by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragValue by remember { mutableFloatStateOf(0f) }

    val queueItems by MusicPlaybackService.queueItems.collectAsState()
    val currentQueueIndex by MusicPlaybackService.currentQueueIndex.collectAsState()
    val shuffleEnabled by MusicPlaybackService.customShuffleEnabled.collectAsState()
    val repeatMode by MusicPlaybackService.repeatModeState.collectAsState()
    val sleepTimerEndEpochMs by MusicPlaybackService.sleepTimerEndEpochMs.collectAsState()
    val stopAfterCurrentTrack by MusicPlaybackService.stopAfterCurrentTrack.collectAsState()
    val statsVersion by MusicPlaybackService.statsVersion.collectAsState()

    var playerPanelMode by remember { mutableStateOf(PlayerPanelMode.COVER) }
    var currentLyricsRaw by remember { mutableStateOf<String?>(null) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // BXH & Recap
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
        val (loadedTracks, loadedPlaylists, loadedExtras) = withContext(Dispatchers.IO) {
            Triple(vault.loadTracks(), playlistStore.loadPlaylists(), extrasStore.load())
        }
        tracks = loadedTracks
        playlists = loadedPlaylists
        favorites = loadedExtras.favorites
        playbackSpeed = loadedExtras.playbackSpeed
        playerVolume = loadedExtras.playerVolume
        lastTrackId = loadedExtras.lastTrackId
        Palette.theme = AppThemePreset.fromId(loadedExtras.themeId)
    }

    fun toggleFavoriteTrack(trackId: String) {
        val next = favorites.toMutableSet().apply {
            if (!add(trackId)) remove(trackId)
        }
        favorites = next
        extrasStore.saveFavorites(next)
    }

    fun runCandidateSearch(track: Track, customQuery: String?) {
        candidateSearchJob?.cancel()
        candidateSearchJob = scope.launch {
            isSearchingCandidates = true
            candidateError = null
            candidateList = emptyList()
            try {
                candidateList = MetadataFetcher.searchCandidates(
                    track = track,
                    customQuery = customQuery,
                    maxResults = 6
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                candidateError = e.message ?: "Không tìm được kết quả — kiểm tra mạng rồi thử lại"
            } finally {
                isSearchingCandidates = false
            }
        }
    }

    fun openCandidatePicker(track: Track) {
        trackIdForCandidatePicker = track.id
        runCandidateSearch(track, customQuery = null)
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
            var genreCount = 0
            var reviewCount = 0
            var skippedLockedCount = 0
            var lastMissHint: String? = null

            try {
                for (item in targets) {
                    val outcome = MetadataFetcher.enrichTrack(vault, item, forceRefresh)
                    enrichDone += 1
                    if (outcome.updated) {
                        updatedCount += 1
                        if (outcome.genreUpdated) genreCount += 1
                        val freshTracks = withContext(Dispatchers.IO) { vault.loadTracks() }
                        tracks = freshTracks
                        coverRefreshTick += 1
                        freshTracks.firstOrNull { it.id == item.id }?.let { updatedTrack ->
                            MusicPlaybackService.updateTrackInQueue(updatedTrack.toMediaItem(vault))
                        }
                    } else if (outcome.skippedLocked) {
                        skippedLockedCount += 1
                    } else if (outcome.needsReview) {
                        reviewCount += 1
                        if (targets.size == 1 && !outcome.debugHint.isNullOrBlank()) {
                            lastMissHint = outcome.debugHint
                        }
                    } else if (targets.size == 1 && !outcome.debugHint.isNullOrBlank()) {
                        lastMissHint = outcome.debugHint
                    }
                    if (targets.size > 1) delay(250L)
                }
                val msg = when {
                    updatedCount > 0 && reviewCount > 0 ->
                        "Đã cập nhật $updatedCount/${targets.size} bài (+$genreCount thể loại), $reviewCount bài cần xem lại"
                    updatedCount > 0 && genreCount > 0 ->
                        "Đã cập nhật $updatedCount/${targets.size} bài (+$genreCount thể loại)"
                    updatedCount > 0 ->
                        "Đã cập nhật bìa/tên/lời cho $updatedCount/${targets.size} bài"
                    reviewCount > 0 ->
                        if (targets.size == 1 && !lastMissHint.isNullOrBlank()) lastMissHint
                        else "Có $reviewCount bài gần giống cần xem lại — mở ⋮ → Tìm lại & chọn kết quả"
                    skippedLockedCount == targets.size ->
                        "Các bài này đang khóa chỉnh tay — mở ⋮ → Tìm lại & chọn kết quả"
                    targets.size == 1 && !lastMissHint.isNullOrBlank() ->
                        lastMissHint
                    else ->
                        "Chưa tìm được bản khớp an toàn — mở ⋮ → Tìm lại & chọn kết quả"
                }
                Toast.makeText(
                    context,
                    msg,
                    if (updatedCount == 0 && (reviewCount > 0 || (targets.size == 1 && !lastMissHint.isNullOrBlank()))) {
                        Toast.LENGTH_LONG
                    } else {
                        Toast.LENGTH_SHORT
                    }
                ).show()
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

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        val targetId = trackIdForEdit ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) { readCompressedCoverBytes(context, uri) }
            if (bytes == null) {
                Toast.makeText(context, "Không thể đọc ảnh đã chọn", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val updatedList = withContext(Dispatchers.IO) {
                vault.updateTrackMetadata(trackId = targetId, coverBytes = bytes)
            }
            tracks = updatedList
            coverRefreshTick += 1
            updatedList.firstOrNull { it.id == targetId }?.let { updatedTrack ->
                MusicPlaybackService.updateTrackInQueue(updatedTrack.toMediaItem(vault))
            }
            Toast.makeText(context, "Đã cập nhật ảnh bìa mới", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(
                context,
                if (result.isSuccess) "Đã sao lưu lịch sử nghe JSON" else "Lỗi khi sao lưu dữ liệu",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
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
        }

        controllerFuture.addListener({
            runCatching { controllerFuture.get() }.onSuccess { mc ->
                activeController = mc
                controller = mc
                mc.addListener(listener)
                mc.setPlaybackSpeed(playbackSpeed)
                mc.volume = playerVolume
                isPlaying = mc.isPlaying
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

    LaunchedEffect(controller, playbackSpeed) {
        controller?.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(controller, playerVolume) {
        controller?.volume = playerVolume
    }

    LaunchedEffect(currentMediaId) {
        if (!currentMediaId.isNullOrBlank()) {
            lastTrackId = currentMediaId
            extrasStore.saveLastTrackId(currentMediaId)
        }
    }

    LaunchedEffect(queueItems, currentQueueIndex) {
        if (currentQueueIndex in queueItems.indices) {
            currentMediaId = queueItems[currentQueueIndex].mediaId
        } else if (queueItems.isEmpty() && controller?.mediaItemCount == 0) {
            currentMediaId = null
            isPlaying = false
            positionMs = 0L
            durationMs = 0L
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
            delay(350L)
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
    val heroFocusTrack = remember(currentTrack, tracks, lastTrackId) {
        currentTrack ?: lastTrackId?.let { id -> tracks.firstOrNull { it.id == id } } ?: tracks.firstOrNull()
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

    val playCountsByTrack = remember(recapSummary.topTracks) {
        recapSummary.topTracks.associate { it.trackId to it.playCount }
    }
    val availableGenres = remember(tracks) {
        tracks.mapNotNull { it.genre?.trim()?.takeIf { g -> g.isNotEmpty() } }
            .groupBy { it.lowercase(Locale.ROOT) }
            .values
            .sortedWith(
                compareByDescending<List<String>> { it.size }
                    .thenBy { it.first().lowercase(Locale.ROOT) }
            )
            .map { it.first() }
    }

    LaunchedEffect(availableGenres, activeFilter) {
        if (activeFilter != FILTER_ALL &&
            activeFilter != FILTER_FAVORITES &&
            availableGenres.none { it.equals(activeFilter, ignoreCase = true) }
        ) {
            activeFilter = FILTER_ALL
        }
    }

    val filteredTracks = remember(tracks, searchQuery, activeFilter, favorites, sortOption, playCountsByTrack) {
        val q = searchQuery.trim()
        val base = tracks.filter { tr ->
            val matchesQuery = q.isEmpty() ||
                tr.title.contains(q, ignoreCase = true) ||
                tr.artist.contains(q, ignoreCase = true) ||
                tr.album?.contains(q, ignoreCase = true) == true ||
                tr.genre?.contains(q, ignoreCase = true) == true
            val matchesFilter = when (activeFilter) {
                FILTER_ALL -> true
                FILTER_FAVORITES -> tr.id in favorites
                else -> tr.genre.equals(activeFilter, ignoreCase = true)
            }
            matchesQuery && matchesFilter
        }
        when (sortOption) {
            TrackSortOption.RECENT -> base
            TrackSortOption.TITLE -> base.sortedBy { it.title.lowercase(Locale.getDefault()) }
            TrackSortOption.DURATION -> base.sortedByDescending { it.durationMs }
            TrackSortOption.MOST_PLAYED -> base.sortedByDescending { playCountsByTrack[it.id] ?: 0 }
        }
    }

    val totalVaultBytes = remember(tracks) { tracks.sumOf { it.sizeBytes } }
    val validFavoriteCount = remember(favorites, tracks) {
        val existingIds = tracks.map { it.id }.toSet()
        favorites.count { it in existingIds }
    }

    fun ensurePlayerReady(): Boolean {
        if (controller == null) {
            Toast.makeText(context, "Trình phát đang khởi động, thử lại sau 1 giây", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    fun playTrackList(
        list: List<Track>,
        startIndex: Int,
        shuffleOverride: Boolean? = null,
        openPlayer: Boolean = false
    ) {
        if (list.isEmpty() || !ensurePlayerReady()) return
        val safeIdx = startIndex.coerceIn(0, list.lastIndex)
        MusicPlaybackService.playTracks(
            items = list.map { it.toMediaItem(vault) },
            startIndex = safeIdx,
            shuffleOverride = shuffleOverride
        )
        currentMediaId = list[safeIdx].id
        if (openPlayer) selectedTab = AppTab.NOW_PLAYING
    }

    fun enqueuePlayNext(track: Track) {
        if (!ensurePlayerReady()) return
        MusicPlaybackService.playNext(track.toMediaItem(vault))
        Toast.makeText(context, "Sẽ phát tiếp theo: ${track.title}", Toast.LENGTH_SHORT).show()
    }

    fun enqueueAddToQueue(track: Track) {
        if (!ensurePlayerReady()) return
        MusicPlaybackService.addToQueue(track.toMediaItem(vault))
        Toast.makeText(context, "Đã thêm vào cuối hàng chờ", Toast.LENGTH_SHORT).show()
    }

    fun confirmDeleteTrack(track: Track) {
        scope.launch {
            val (updatedTracks, updatedPlaylists) = withContext(Dispatchers.IO) {
                vault.deleteTrack(track.id) to playlistStore.removeTrackFromAll(track.id)
            }
            tracks = updatedTracks
            playlists = updatedPlaylists
            if (track.id in favorites) {
                val nextFav = favorites - track.id
                favorites = nextFav
                extrasStore.saveFavorites(nextFav)
            }
            MusicPlaybackService.removeTrackById(track.id)
            Toast.makeText(context, "Đã xóa khỏi két app", Toast.LENGTH_SHORT).show()
        }
    }

    val remainingSleepSec = ((sleepTimerEndEpochMs - nowEpochMs) / 1000L).coerceAtLeast(0L)
    val sleepBadgeText = when {
        stopAfterCurrentTrack -> "Tắt sau bài này"
        sleepTimerEndEpochMs > nowEpochMs -> "Tắt sau ${formatClockTime(remainingSleepSec * 1000L)}"
        else -> null
    }

    Scaffold(
        containerColor = Palette.Bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Surface),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SchaleHaloEmblem(sizeDp = 28)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = when (selectedTab) {
                                        AppTab.LIBRARY -> "LocalMusic"
                                        AppTab.PLAYLISTS -> "Danh sách phát"
                                        AppTab.NOW_PLAYING -> "Đang phát"
                                        AppTab.RECAP -> "BXH & Recap"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    color = Palette.TextPrimary
                                )
                                if (selectedTab == AppTab.LIBRARY) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Palette.AccentSoft)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "OFFLINE",
                                            color = Palette.Accent,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.6.sp
                                        )
                                    }
                                }
                            }
                            val subtitle = when (selectedTab) {
                                AppTab.LIBRARY -> "${tracks.size} bài • ${formatBytesText(totalVaultBytes)} trong két kín"
                                AppTab.PLAYLISTS -> "${playlists.size} danh sách • Bìa collage 2×2"
                                AppTab.NOW_PLAYING -> sleepBadgeText ?: if (shuffleEnabled) {
                                    "Trộn ngẫu nhiên không lặp"
                                } else {
                                    "Phát nền • ${String.format(Locale.US, "%.2g×", playbackSpeed)}"
                                }
                                AppTab.RECAP -> recapSummary.periodTitle
                            }
                            Text(text = subtitle, fontSize = 11.sp, color = Palette.TextMuted)
                        }
                    }
                },
                actions = {
                    if (selectedTab == AppTab.LIBRARY) {
                        IconButton(
                            enabled = !isEnriching && tracks.isNotEmpty(),
                            onClick = {
                                val targets = tracks.filter { tr ->
                                    MetadataFetcher.needsEnrich(
                                        track = tr,
                                        coverExists = vault.coverFile(tr)?.exists() == true,
                                        lyricsExists = vault.lyricsFile(tr)?.exists() == true
                                    )
                                }
                                if (targets.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        "Tất cả bài chưa khóa đều đã đủ bìa, thể loại và lời",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    startEnrichBatch(targets, forceRefresh = false)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Tự điền bìa và lời",
                                tint = if (isEnriching || tracks.isEmpty()) Palette.TextMuted else Palette.Accent
                            )
                        }
                    }
                    IconButton(onClick = { showControlCenter = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Trung tâm điều khiển & Theme",
                            tint = if (sleepBadgeText != null) Palette.Accent else Palette.TextPrimary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            when {
                selectedTab == AppTab.LIBRARY -> {
                    FloatingActionButton(
                        onClick = { importLauncher.launch(arrayOf("audio/*")) },
                        containerColor = Palette.Accent,
                        contentColor = Palette.Bg
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Nạp nhạc vào két")
                    }
                }
                selectedTab == AppTab.PLAYLISTS && selectedPlaylistId == null -> {
                    FloatingActionButton(
                        onClick = {
                            pendingTrackForNewPlaylist = null
                            showCreatePlaylistDialog = true
                        },
                        containerColor = Palette.Accent,
                        contentColor = Palette.Bg
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tạo danh sách mới")
                    }
                }
            }
        },
        bottomBar = {
            Column {
                if (selectedTab != AppTab.NOW_PLAYING && currentTrack != null) {
                    val progress = if (durationMs > 0L) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    MiniPlayerBar(
                        track = currentTrack,
                        vault = vault,
                        coverTick = coverRefreshTick,
                        isPlaying = isPlaying,
                        progress = progress,
                        onOpen = { selectedTab = AppTab.NOW_PLAYING },
                        onTogglePlay = {
                            val mc = controller ?: return@MiniPlayerBar
                            if (mc.isPlaying) mc.pause() else mc.play()
                        },
                        onNext = { controller?.seekToNextMediaItem() }
                    )
                }
                NavigationBar(containerColor = Palette.Surface) {
                    AppTab.entries.forEach { tab ->
                        val active = selectedTab == tab
                        NavigationBarItem(
                            selected = active,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Palette.Bg,
                                selectedTextColor = Palette.Accent,
                                indicatorColor = Palette.Accent,
                                unselectedIconColor = Palette.TextMuted,
                                unselectedTextColor = Palette.TextMuted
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
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.98f, animationSpec = tween(180)))
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "tab_switch"
            ) { tab ->
                when (tab) {
                    AppTab.LIBRARY -> LibraryTabContent(
                        tracks = tracks,
                        filteredTracks = filteredTracks,
                        focusTrack = heroFocusTrack,
                        vault = vault,
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        activeFilter = activeFilter,
                        onFilterChange = { activeFilter = it },
                        availableGenres = availableGenres,
                        favorites = favorites,
                        favoriteCount = validFavoriteCount,
                        sortOption = sortOption,
                        onSortChange = { sortOption = it },
                        currentMediaId = currentMediaId,
                        isPlaying = isPlaying,
                        isImporting = isImporting,
                        isEnriching = isEnriching,
                        enrichDone = enrichDone,
                        enrichTotal = enrichTotal,
                        coverTick = coverRefreshTick,
                        onCancelEnrich = { enrichJob?.cancel() },
                        onImportClick = { importLauncher.launch(arrayOf("audio/*")) },
                        onHeroPlay = {
                            if (currentTrack != null && !isPlaying) {
                                controller?.play()
                            } else {
                                val source = if (filteredTracks.isNotEmpty()) filteredTracks else tracks
                                playTrackList(source, 0, shuffleOverride = false)
                            }
                        },
                        onPlayAllShuffle = {
                            val source = if (filteredTracks.isNotEmpty()) filteredTracks else tracks
                            val startIdx = if (source.size > 1) source.indices.random() else 0
                            playTrackList(source, startIdx, shuffleOverride = true)
                        },
                        onPlayTrack = { track ->
                            val idx = filteredTracks.indexOfFirst { it.id == track.id }
                            if (idx >= 0) {
                                playTrackList(filteredTracks, idx, shuffleOverride = null)
                            } else {
                                val fullIdx = tracks.indexOfFirst { it.id == track.id }
                                if (fullIdx >= 0) playTrackList(tracks, fullIdx, shuffleOverride = null)
                            }
                        },
                        onToggleFavorite = { toggleFavoriteTrack(it.id) },
                        onPlayNext = { enqueuePlayNext(it) },
                        onAddToQueue = { enqueueAddToQueue(it) },
                        onAddToPlaylist = { trackForPlaylistPicker = it },
                        onEditTrack = { trackIdForEdit = it.id },
                        onRefreshTrack = { openCandidatePicker(it) },
                        onDeleteTrack = { trackToDelete = it }
                    )

                    AppTab.PLAYLISTS -> PlaylistsTabContent(
                        playlists = playlists,
                        selectedPlaylistId = selectedPlaylistId,
                        vaultTracks = tracks,
                        vault = vault,
                        coverTick = coverRefreshTick,
                        currentMediaId = currentMediaId,
                        isPlaying = isPlaying,
                        onSelectPlaylist = { selectedPlaylistId = it },
                        onCreatePlaylistClick = {
                            pendingTrackForNewPlaylist = null
                            showCreatePlaylistDialog = true
                        },
                        onRenamePlaylistClick = { playlistToRename = it },
                        onDeletePlaylistClick = { playlistToDelete = it },
                        onAddTracksClick = { playlistIdForTrackPicker = it.id },
                        onPlayPlaylist = { pl, startIdx, shuffleOverride ->
                            val byId = tracks.associateBy { it.id }
                            val resolved = pl.trackIds.mapNotNull { byId[it] }
                            if (resolved.isNotEmpty()) {
                                val chosenStart = if (shuffleOverride == true && resolved.size > 1) {
                                    resolved.indices.random()
                                } else {
                                    startIdx.coerceIn(0, resolved.lastIndex)
                                }
                                playTrackList(resolved, chosenStart, shuffleOverride = shuffleOverride)
                            } else {
                                Toast.makeText(context, "Danh sách đang trống", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onMoveTrackInPlaylist = { plId, fromIdx, toIdx ->
                            scope.launch {
                                playlists = withContext(Dispatchers.IO) {
                                    playlistStore.moveTrack(plId, fromIdx, toIdx)
                                }
                            }
                        },
                        onRemoveTrackFromPlaylist = { plId, trackId ->
                            scope.launch {
                                playlists = withContext(Dispatchers.IO) {
                                    playlistStore.removeTrack(plId, trackId)
                                }
                            }
                        },
                        onPlayNext = { enqueuePlayNext(it) },
                        onAddToQueue = { enqueueAddToQueue(it) }
                    )

                    AppTab.NOW_PLAYING -> NowPlayingTabContent(
                        track = currentTrack,
                        vault = vault,
                        vaultTracks = tracks,
                        coverTick = coverRefreshTick,
                        lyricsRaw = currentLyricsRaw,
                        panelMode = playerPanelMode,
                        onChangePanelMode = { playerPanelMode = it },
                        queueItems = queueItems,
                        currentQueueIndex = currentQueueIndex,
                        isPlaying = isPlaying,
                        isFavorite = currentTrack?.id in favorites,
                        currentGenre = currentTrack?.genre,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        playbackSpeed = playbackSpeed,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isDraggingSlider = isDraggingSlider,
                        sliderDragValue = sliderDragValue,
                        sleepBadgeText = sleepBadgeText,
                        isEnriching = isEnriching,
                        onToggleFavorite = { currentTrack?.let { toggleFavoriteTrack(it.id) } },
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
                        onToggleShuffle = { MusicPlaybackService.toggleCustomShuffle() },
                        onCycleRepeat = { MusicPlaybackService.cycleRepeatMode() },
                        onJumpToQueueIndex = { MusicPlaybackService.jumpToQueueIndex(it) },
                        onMoveQueueItem = { from, to -> MusicPlaybackService.moveQueueItem(from, to) },
                        onRemoveQueueItem = { MusicPlaybackService.removeQueueItem(it) },
                        onClearUpcomingQueue = { MusicPlaybackService.clearUpcomingQueue() },
                        onRefreshMetadata = {
                            currentTrack?.let { openCandidatePicker(it) }
                        },
                        onEditCurrentTrack = {
                            currentTrack?.let { trackIdForEdit = it.id }
                        },
                        onOpenControlCenter = { showControlCenter = true },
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
                                playTrackList(tracks, idx, shuffleOverride = null, openPlayer = true)
                            } else {
                                Toast.makeText(context, "Bài này đã bị xóa khỏi két", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }

    // ---------- Các hộp thoại (Dialogs) ----------

    if (showControlCenter) {
        ControlCenterDialog(
            activeTheme = Palette.theme,
            sleepBadgeText = sleepBadgeText,
            playbackSpeed = playbackSpeed,
            playerVolume = playerVolume,
            onSelectTheme = { preset ->
                Palette.theme = preset
                extrasStore.saveThemeId(preset.id)
            },
            onSetSleepMinutes = { mins ->
                MusicPlaybackService.setStopAfterCurrentTrack(false)
                MusicPlaybackService.setSleepTimerMinutes(mins)
                Toast.makeText(context, "Sẽ tắt nhạc sau $mins phút", Toast.LENGTH_SHORT).show()
            },
            onSetStopAfterCurrent = {
                MusicPlaybackService.setStopAfterCurrentTrack(true)
                Toast.makeText(context, "Sẽ dừng sau khi hết bài hiện tại", Toast.LENGTH_SHORT).show()
            },
            onCancelSleep = {
                MusicPlaybackService.cancelSleepTimer()
                Toast.makeText(context, "Đã tắt hẹn giờ", Toast.LENGTH_SHORT).show()
            },
            onSetPlaybackSpeed = { spd ->
                playbackSpeed = spd
                extrasStore.savePlaybackSpeed(spd)
                controller?.setPlaybackSpeed(spd)
            },
            onVolumeChange = { vol ->
                playerVolume = vol
                controller?.volume = vol
            },
            onVolumeChangeFinished = {
                extrasStore.savePlayerVolume(playerVolume)
            },
            onBackupJson = {
                showControlCenter = false
                exportBackupLauncher.launch("localmusic_backup_${LocalDate.now()}.json")
            },
            onRestoreJson = {
                showControlCenter = false
                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onDismiss = { showControlCenter = false }
        )
    }

    trackToDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { trackToDelete = null },
            containerColor = Palette.Surface,
            title = { Text("Xóa khỏi két?", color = Palette.TextPrimary) },
            text = {
                Text(
                    "Bài \"${pending.title}\" sẽ bị xóa khỏi két app và mọi danh sách phát. Lịch sử Recap các tháng cũ vẫn được giữ lại.",
                    color = Palette.TextMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        trackToDelete = null
                        confirmDeleteTrack(pending)
                    }
                ) { Text("Xóa", color = Palette.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { trackToDelete = null }) {
                    Text("Hủy", color = Palette.TextPrimary)
                }
            }
        )
    }

    trackIdForEdit?.let { editId ->
        val editTrack = tracks.firstOrNull { it.id == editId }
        if (editTrack != null) {
            TrackEditDialog(
                track = editTrack,
                vault = vault,
                coverTick = coverRefreshTick,
                isFavorite = editTrack.id in favorites,
                availableGenres = availableGenres,
                isApplyingLink = isApplyingLink,
                onDismiss = {
                    if (!isApplyingLink) trackIdForEdit = null
                },
                onToggleFavorite = { toggleFavoriteTrack(editTrack.id) },
                onSaveMetadata = { newTitle, newArtist, newAlbum, newGenre, keepLocked ->
                    scope.launch {
                        val updated = withContext(Dispatchers.IO) {
                            vault.updateTrackMetadata(
                                trackId = editTrack.id,
                                newTitle = newTitle,
                                newArtist = newArtist,
                                newAlbum = newAlbum,
                                newGenre = newGenre,
                                clearAlbum = newAlbum == null,
                                clearGenre = newGenre == null,
                                metadataSource = "Thủ công",
                                manualLocked = keepLocked
                            )
                        }
                        tracks = updated
                        updated.firstOrNull { it.id == editTrack.id }?.let { fresh ->
                            MusicPlaybackService.updateTrackInQueue(fresh.toMediaItem(vault))
                        }
                        trackIdForEdit = null
                        Toast.makeText(context, "Đã lưu thông tin bài hát", Toast.LENGTH_SHORT).show()
                    }
                },
                onPickCoverImage = {
                    coverPickerLauncher.launch("image/*")
                },
                onOpenCandidatePicker = {
                    trackIdForEdit = null
                    openCandidatePicker(editTrack)
                },
                onApplyLink = { rawUrl ->
                    scope.launch {
                        isApplyingLink = true
                        val result = MetadataFetcher.applyLinkMetadata(vault, editTrack, rawUrl)
                        isApplyingLink = false
                        result.onSuccess { meta ->
                            val updated = withContext(Dispatchers.IO) { vault.loadTracks() }
                            tracks = updated
                            coverRefreshTick += 1
                            updated.firstOrNull { it.id == editTrack.id }?.let { fresh ->
                                MusicPlaybackService.updateTrackInQueue(fresh.toMediaItem(vault))
                            }
                            val parts = buildList {
                                add("tên")
                                add("ảnh bìa")
                                if (!meta.genre.isNullOrBlank()) add("thể loại")
                                if (meta.lyricsUpdated) add("lời")
                            }.joinToString(", ")
                            Toast.makeText(context, "Đã lấy $parts từ ${meta.sourceName}", Toast.LENGTH_SHORT).show()
                            trackIdForEdit = null
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                err.message ?: "Không lấy được thông tin từ link",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        } else {
            trackIdForEdit = null
        }
    }

    trackIdForCandidatePicker?.let { pickerId ->
        val pickerTrack = tracks.firstOrNull { it.id == pickerId }
        if (pickerTrack != null) {
            CandidatePickerDialog(
                track = pickerTrack,
                candidates = candidateList,
                isSearching = isSearchingCandidates,
                isApplying = isApplyingCandidate,
                errorText = candidateError,
                onDismiss = {
                    if (!isApplyingCandidate) {
                        candidateSearchJob?.cancel()
                        candidateSearchJob = null
                        trackIdForCandidatePicker = null
                        candidateList = emptyList()
                        candidateError = null
                    }
                },
                onSearch = { query ->
                    runCandidateSearch(pickerTrack, query)
                },
                onApply = { candidate, applyTitleArtist, applyCover, applyGenre, fetchLyrics ->
                    scope.launch {
                        isApplyingCandidate = true
                        try {
                            val info = MetadataFetcher.applyCandidate(
                                vault = vault,
                                track = pickerTrack,
                                candidate = candidate,
                                applyTitleArtist = applyTitleArtist,
                                applyCover = applyCover,
                                applyGenre = applyGenre,
                                fetchLyrics = fetchLyrics
                            ).getOrThrow()

                            val updated = withContext(Dispatchers.IO) { vault.loadTracks() }
                            tracks = updated
                            coverRefreshTick += 1
                            updated.firstOrNull { it.id == pickerTrack.id }?.let { fresh ->
                                MusicPlaybackService.updateTrackInQueue(fresh.toMediaItem(vault))
                            }
                            val appliedParts = buildList {
                                if (applyTitleArtist) add("tên/ca sĩ")
                                if (info.coverUpdated) add("bìa")
                                if (applyGenre && !info.genre.isNullOrBlank()) add("thể loại")
                                if (info.lyricsUpdated) add("lời")
                            }
                            val msg = if (appliedParts.isNotEmpty()) {
                                "Đã cập nhật ${appliedParts.joinToString(", ")} (${info.sourceName})"
                            } else {
                                "Đã khóa bài theo ${info.sourceName} (không tải được bìa/lời mới)"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            candidateSearchJob?.cancel()
                            candidateSearchJob = null
                            trackIdForCandidatePicker = null
                            candidateList = emptyList()
                            candidateError = null
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Toast.makeText(
                                context,
                                e.message ?: "Không áp dụng được kết quả đã chọn",
                                Toast.LENGTH_LONG
                            ).show()
                        } finally {
                            isApplyingCandidate = false
                        }
                    }
                }
            )
        } else {
            candidateSearchJob?.cancel()
            candidateSearchJob = null
            trackIdForCandidatePicker = null
        }
    }

    trackForPlaylistPicker?.let { pickedTrack ->
        AddToPlaylistDialog(
            track = pickedTrack,
            playlists = playlists,
            onDismiss = { trackForPlaylistPicker = null },
            onTogglePlaylist = { plId ->
                scope.launch {
                    val (added, updated) = withContext(Dispatchers.IO) {
                        playlistStore.toggleTrack(plId, pickedTrack.id)
                    }
                    playlists = updated
                    Toast.makeText(
                        context,
                        if (added) "Đã thêm vào danh sách" else "Đã gỡ khỏi danh sách",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onCreateNewWithTrack = {
                pendingTrackForNewPlaylist = pickedTrack
                trackForPlaylistPicker = null
                showCreatePlaylistDialog = true
            }
        )
    }

    if (showCreatePlaylistDialog) {
        CreateRenamePlaylistDialog(
            dialogTitle = "Tạo danh sách phát mới",
            confirmLabel = "Tạo",
            initialName = "",
            onDismiss = {
                showCreatePlaylistDialog = false
                pendingTrackForNewPlaylist = null
            },
            onConfirm = { name ->
                val initialIds = listOfNotNull(pendingTrackForNewPlaylist?.id)
                scope.launch {
                    playlists = withContext(Dispatchers.IO) {
                        playlistStore.createPlaylist(name, initialIds)
                    }
                    showCreatePlaylistDialog = false
                    pendingTrackForNewPlaylist = null
                    Toast.makeText(
                        context,
                        if (initialIds.isNotEmpty()) "Đã tạo \"$name\" & thêm bài" else "Đã tạo \"$name\"",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    playlistToRename?.let { targetPl ->
        CreateRenamePlaylistDialog(
            dialogTitle = "Đổi tên danh sách phát",
            confirmLabel = "Lưu",
            initialName = targetPl.name,
            onDismiss = { playlistToRename = null },
            onConfirm = { newName ->
                scope.launch {
                    playlists = withContext(Dispatchers.IO) {
                        playlistStore.renamePlaylist(targetPl.id, newName)
                    }
                    playlistToRename = null
                }
            }
        )
    }

    playlistToDelete?.let { targetPl ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            containerColor = Palette.Surface,
            title = { Text("Xóa danh sách phát?", color = Palette.TextPrimary) },
            text = {
                Text(
                    "Danh sách \"${targetPl.name}\" sẽ bị xóa. Các file nhạc trong két vẫn giữ nguyên.",
                    color = Palette.TextMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val delId = targetPl.id
                        playlistToDelete = null
                        if (selectedPlaylistId == delId) selectedPlaylistId = null
                        scope.launch {
                            playlists = withContext(Dispatchers.IO) {
                                playlistStore.deletePlaylist(delId)
                            }
                            Toast.makeText(context, "Đã xóa danh sách phát", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Xóa", color = Palette.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) {
                    Text("Hủy", color = Palette.TextPrimary)
                }
            }
        )
    }

    playlistIdForTrackPicker?.let { plId ->
        val livePlaylist = playlists.firstOrNull { it.id == plId }
        if (livePlaylist != null) {
            AddTracksToPlaylistDialog(
                playlist = livePlaylist,
                allTracks = tracks,
                vault = vault,
                coverTick = coverRefreshTick,
                onDismiss = { playlistIdForTrackPicker = null },
                onToggleTrack = { trackId ->
                    scope.launch {
                        val (_, updated) = withContext(Dispatchers.IO) {
                            playlistStore.toggleTrack(plId, trackId)
                        }
                        playlists = updated
                    }
                }
            )
        } else {
            playlistIdForTrackPicker = null
        }
    }
}

@Composable
private fun LibraryTabContent(
    tracks: List<Track>,
    filteredTracks: List<Track>,
    focusTrack: Track?,
    vault: MusicVault,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    activeFilter: String,
    onFilterChange: (String) -> Unit,
    availableGenres: List<String>,
    favorites: Set<String>,
    favoriteCount: Int,
    sortOption: TrackSortOption,
    onSortChange: (TrackSortOption) -> Unit,
    currentMediaId: String?,
    isPlaying: Boolean,
    isImporting: Boolean,
    isEnriching: Boolean,
    enrichDone: Int,
    enrichTotal: Int,
    coverTick: Int,
    onCancelEnrich: () -> Unit,
    onImportClick: () -> Unit,
    onHeroPlay: () -> Unit,
    onPlayAllShuffle: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEditTrack: (Track) -> Unit,
    onRefreshTrack: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isImporting) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Palette.Accent,
                trackColor = Palette.Card
            )
        }

        if (isEnriching && enrichTotal > 0) {
            Surface(color = Palette.CardHighlight, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Palette.Accent
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Đang tự tìm bìa & lời ($enrichDone/$enrichTotal)...",
                        color = Palette.TextPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelEnrich) {
                        Text("Dừng", color = Palette.Danger, fontSize = 12.sp)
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
                    SchaleHaloEmblem(sizeDp = 72)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Két nhạc SCHALE đang trống",
                        color = Palette.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Bấm nạp nhiều file nhạc cùng lúc — không cần điền tay từng ô. App sẽ tự dò tên chuẩn, ảnh bìa HD và lời .lrc.",
                        color = Palette.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onImportClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Palette.Accent,
                            contentColor = Palette.Bg
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nạp nhạc vào két", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "hero") {
                    LibraryHeroCard(
                        focusTrack = focusTrack,
                        vault = vault,
                        coverTick = coverTick,
                        totalTracks = tracks.size,
                        favoriteCount = favoriteCount,
                        isPlayingFocus = focusTrack?.id == currentMediaId && isPlaying,
                        onPrimaryPlay = onHeroPlay,
                        onShuffleAll = onPlayAllShuffle
                    )
                }

                item(key = "search_sort") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Tìm bài, nghệ sĩ, album, thể loại...", color = Palette.TextMuted, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.TextMuted) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = Palette.TextMuted)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Palette.Accent,
                                unfocusedBorderColor = Palette.Divider,
                                focusedContainerColor = Palette.Surface,
                                unfocusedContainerColor = Palette.Surface,
                                focusedTextColor = Palette.TextPrimary,
                                unfocusedTextColor = Palette.TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        Box {
                            Surface(
                                color = Palette.Surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Palette.Divider),
                                modifier = Modifier
                                    .height(52.dp)
                                    .clickable { showSortMenu = true }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.Sort, contentDescription = "Sắp xếp", tint = Palette.Accent, modifier = Modifier.size(18.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = Palette.Surface
                            ) {
                                TrackSortOption.entries.forEach { opt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = opt.label,
                                                color = if (opt == sortOption) Palette.Accent else Palette.TextPrimary,
                                                fontWeight = if (opt == sortOption) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSortChange(opt)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "filter_chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = activeFilter == FILTER_ALL,
                                onClick = { onFilterChange(FILTER_ALL) },
                                label = { Text("Tất cả", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Palette.Accent,
                                    selectedLabelColor = Palette.Bg,
                                    containerColor = Palette.Card,
                                    labelColor = Palette.TextPrimary
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = activeFilter == FILTER_FAVORITES,
                                onClick = { onFilterChange(FILTER_FAVORITES) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = if (activeFilter == FILTER_FAVORITES) Palette.Bg else Palette.Danger,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = { Text("Yêu thích ($favoriteCount)", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Palette.Accent,
                                    selectedLabelColor = Palette.Bg,
                                    containerColor = Palette.Card,
                                    labelColor = Palette.TextPrimary
                                )
                            )
                        }
                        items(availableGenres, key = { it }) { genre ->
                            val selected = activeFilter.equals(genre, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onFilterChange(if (selected) FILTER_ALL else genre) },
                                label = { Text(genre, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Palette.Accent,
                                    selectedLabelColor = Palette.Bg,
                                    containerColor = Palette.Card,
                                    labelColor = Palette.TextPrimary
                                )
                            )
                        }
                    }
                }

                if (filteredTracks.isEmpty()) {
                    item(key = "empty_filter") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Không có bài hát khớp bộ lọc hiện tại", color = Palette.TextMuted, fontSize = 14.sp)
                        }
                    }
                } else {
                    items(filteredTracks, key = { it.id }) { track ->
                        val isCurrent = track.id == currentMediaId
                        val isFav = track.id in favorites
                        val genre = track.genre
                        var menuExpanded by remember { mutableStateOf(false) }

                        val heartScale by animateFloatAsState(
                            targetValue = if (isFav) 1.15f else 1.0f,
                            animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
                            label = "heart_scale"
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isCurrent) Palette.CardHighlight else Palette.Card)
                                .border(
                                    width = if (isCurrent) 1.dp else 1.dp,
                                    color = if (isCurrent) Palette.Accent.copy(alpha = 0.55f) else Palette.Divider.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onPlayTrack(track) }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                SharedTrackCover(
                                    coverFile = vault.coverFile(track),
                                    sizeDp = 50,
                                    refreshTick = coverTick
                                )
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.48f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        LiveEqualizerBars(isPlaying = isPlaying, barColor = Palette.Accent)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = if (isCurrent) Palette.Accent else Palette.TextPrimary,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${track.artist} • ${formatClockTime(track.durationMs)}",
                                        color = Palette.TextMuted,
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
                                                .background(Palette.AccentSoft)
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text("LRC", color = Palette.Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (!genre.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Palette.AccentAlt.copy(alpha = 0.16f))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text(genre, color = Palette.AccentAlt, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        }
                                    }
                                }
                            }

                            IconButton(
                                onClick = { onToggleFavorite(track) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Yêu thích",
                                    tint = if (isFav) Palette.Danger else Palette.TextMuted.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .size(19.dp)
                                        .graphicsLayer {
                                            scaleX = heartScale
                                            scaleY = heartScale
                                        }
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Tùy chọn bài hát", tint = Palette.TextMuted)
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = Palette.Surface
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Phát ngay", color = Palette.TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onPlayTrack(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Phát tiếp theo", color = Palette.TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onPlayNext(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Thêm vào hàng chờ", color = Palette.TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onAddToQueue(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Thêm vào danh sách phát", color = Palette.TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onAddToPlaylist(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sửa tên / thể loại / bìa / link YT-SC", color = Palette.Accent) },
                                        onClick = {
                                            menuExpanded = false
                                            onEditTrack(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Tìm lại & chọn kết quả", color = Palette.TextPrimary) },
                                        onClick = {
                                            menuExpanded = false
                                            onRefreshTrack(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Xóa khỏi két", color = Palette.Danger) },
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
    vaultTracks: List<Track>,
    coverTick: Int,
    lyricsRaw: String?,
    panelMode: PlayerPanelMode,
    onChangePanelMode: (PlayerPanelMode) -> Unit,
    queueItems: List<QueueEntry>,
    currentQueueIndex: Int,
    isPlaying: Boolean,
    isFavorite: Boolean,
    currentGenre: String?,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float,
    positionMs: Long,
    durationMs: Long,
    isDraggingSlider: Boolean,
    sliderDragValue: Float,
    sleepBadgeText: String?,
    isEnriching: Boolean,
    onToggleFavorite: () -> Unit,
    onDragStartOrChange: (Float) -> Unit,
    onDragFinish: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearUpcomingQueue: () -> Unit,
    onRefreshMetadata: () -> Unit,
    onEditCurrentTrack: () -> Unit,
    onOpenControlCenter: () -> Unit,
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
                SchaleHaloEmblem(sizeDp = 68)
                Spacer(modifier = Modifier.height(14.dp))
                Text("Chưa có bài nào đang phát", color = Palette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onGoToLibrary,
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Bg)
                ) {
                    Text("Chọn bài từ thư viện", fontWeight = FontWeight.Bold)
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

    LaunchedEffect(activeLyricIndex, panelMode) {
        if (panelMode == PlayerPanelMode.LYRICS && activeLyricIndex >= 0 && activeLyricIndex < syncedLines.size) {
            lyricListState.animateScrollToItem((activeLyricIndex - 1).coerceAtLeast(0))
        }
    }

    val effectiveDuration = if (durationMs > 0L) durationMs else track.durationMs
    val maxRange = effectiveDuration.coerceAtLeast(1L).toFloat()
    val shownPosition = if (isDraggingSlider) sliderDragValue else positionMs.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            PlayerPanelMode.entries.forEach { mode ->
                FilterChip(
                    selected = panelMode == mode,
                    onClick = { onChangePanelMode(mode) },
                    leadingIcon = {
                        Icon(mode.icon, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        val label = if (mode == PlayerPanelMode.QUEUE && queueItems.isNotEmpty()) {
                            "${mode.label} (${queueItems.size})"
                        } else {
                            mode.label
                        }
                        Text(label, fontSize = 12.sp)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Palette.Accent,
                        selectedLabelColor = Palette.Bg,
                        selectedLeadingIconColor = Palette.Bg,
                        containerColor = Palette.Card,
                        labelColor = Palette.TextPrimary,
                        iconColor = Palette.TextMuted
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = panelMode,
                transitionSpec = { fadeIn(tween(200)).togetherWith(fadeOut(tween(150))) },
                label = "player_panel"
            ) { mode ->
                when (mode) {
                    PlayerPanelMode.COVER -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            SpinningHaloDisc(
                                coverFile = vault.coverFile(track),
                                refreshTick = coverTick,
                                isPlaying = isPlaying
                            )
                        }
                    }

                    PlayerPanelMode.LYRICS -> {
                        Surface(
                            color = Palette.Card,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Palette.Divider),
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
                                                color = if (isCurrentLine) Palette.Accent else Palette.TextMuted,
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
                                        color = Palette.TextPrimary,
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
                                        Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = Palette.TextMuted, modifier = Modifier.size(44.dp))
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text("Chưa có lời bài hát", color = Palette.TextMuted, fontSize = 14.sp)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        OutlinedButton(
                                            enabled = !isEnriching,
                                            onClick = onRefreshMetadata,
                                            border = BorderStroke(1.dp, Palette.Accent.copy(alpha = 0.5f))
                                        ) {
                                            Text("Tìm bìa & lời ngay", color = Palette.Accent)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PlayerPanelMode.QUEUE -> {
                        QueuePanelContent(
                            queueItems = queueItems,
                            currentQueueIndex = currentQueueIndex,
                            vaultTracks = vaultTracks,
                            vault = vault,
                            coverTick = coverTick,
                            shuffleEnabled = shuffleEnabled,
                            isPlaying = isPlaying,
                            onJumpTo = onJumpToQueueIndex,
                            onMoveItem = onMoveQueueItem,
                            onRemoveItem = onRemoveQueueItem,
                            onClearUpcoming = onClearUpcomingQueue
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f).clickable { onEditCurrentTrack() }) {
                Text(
                    text = track.title,
                    color = Palette.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = track.artist,
                        color = Palette.TextMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!currentGenre.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Palette.AccentAlt.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(currentGenre, color = Palette.AccentAlt, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Yêu thích",
                    tint = if (isFavorite) Palette.Danger else Palette.TextMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Slider(
            value = shownPosition.coerceIn(0f, maxRange),
            onValueChange = onDragStartOrChange,
            onValueChangeFinished = onDragFinish,
            valueRange = 0f..maxRange,
            colors = SliderDefaults.colors(
                thumbColor = Palette.Accent,
                activeTrackColor = Palette.Accent,
                inactiveTrackColor = Palette.Divider
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatClockTime(shownPosition.toLong()), color = Palette.TextMuted, fontSize = 12.sp)
            Text(formatClockTime(effectiveDuration), color = Palette.TextMuted, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Trộn ngẫu nhiên không lặp",
                    tint = if (shuffleEnabled) Palette.Accent else Palette.TextMuted
                )
            }
            IconButton(onClick = onPrev) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Bài trước", tint = Palette.TextPrimary, modifier = Modifier.size(34.dp))
            }
            FilledIconButton(
                onClick = onTogglePlay,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Palette.Accent,
                    contentColor = Palette.Bg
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
                Icon(Icons.Rounded.SkipNext, contentDescription = "Bài kế tiếp", tint = Palette.TextPrimary, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Chế độ lặp lại",
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) Palette.Accent else Palette.TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TextButton(onClick = onEditCurrentTrack) {
                Icon(Icons.Rounded.Image, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sửa/Link", color = Palette.TextPrimary, fontSize = 11.sp, maxLines = 1)
            }
            TextButton(enabled = !isEnriching, onClick = onRefreshMetadata) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = if (isEnriching) Palette.TextMuted else Palette.Accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tìm lại", color = if (isEnriching) Palette.TextMuted else Palette.TextPrimary, fontSize = 11.sp, maxLines = 1)
            }
            TextButton(onClick = onOpenControlCenter) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = if (playbackSpeed != 1.0f || sleepBadgeText != null) Palette.Accent else Palette.TextMuted, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(String.format(Locale.US, "%.2g×", playbackSpeed), color = Palette.TextPrimary, fontSize = 11.sp, maxLines = 1)
            }
            TextButton(onClick = onOpenControlCenter) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = if (sleepBadgeText != null) Palette.Accent else Palette.TextMuted, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (sleepBadgeText != null) "Hẹn bật" else "Hẹn tắt", color = Palette.TextPrimary, fontSize = 11.sp, maxLines = 1)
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
                            selectedContainerColor = Palette.Accent,
                            selectedLabelColor = Palette.Bg,
                            containerColor = Palette.Card,
                            labelColor = Palette.TextPrimary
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
                Surface(color = Palette.Card, shape = RoundedCornerShape(12.dp)) {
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
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Trước", tint = Palette.TextPrimary)
                        }
                        Text(
                            text = if (statsPeriod == StatsPeriod.MONTH) {
                                String.format(Locale.US, "Tháng %02d/%d", selectedMonth.monthValue, selectedMonth.year)
                            } else {
                                "Năm $selectedYear"
                            },
                            color = Palette.TextPrimary,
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
                                tint = if (canGoNext) Palette.TextPrimary else Palette.Divider
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox("THỜI GIAN NGHE", formatListenText(recap.totalListenedMs), Modifier.weight(1f))
                    StatBox("LƯỢT NGHE HỢP LỆ", "${recap.totalValidPlays} lượt", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox("CHUỖI NGHE LIÊN TIẾP", "${recap.longestStreakDays} ngày", Modifier.weight(1f))
                    StatBox("GIỜ ĐỈNH NHẤT", recap.peakHourLabel, Modifier.weight(1f))
                }
                Text(
                    text = "Tự tính 1 lượt hợp lệ khi nghe ≥ 30 giây hoặc ≥ 50% bài (${recap.uniqueTracks} bài khác nhau) — không thể đảo sai thứ hạng.",
                    color = Palette.TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        if (recap.topTracks.isNotEmpty()) {
            item {
                RecapPodiumCard(
                    topThree = recap.topTracks.take(3),
                    tracksById = tracksById,
                    vault = vault,
                    coverTick = coverTick,
                    onPlayStatTrack = onPlayStatTrack
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !isExporting,
                    onClick = onExportCard,
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Bg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Palette.Bg)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Xuất ảnh thẻ Recap 9:16 vào Thư viện", fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onBackupJson, border = BorderStroke(1.dp, Palette.Divider), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sao lưu JSON", color = Palette.TextPrimary, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onRestoreJson, border = BorderStroke(1.dp, Palette.Divider), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Khôi phục JSON", color = Palette.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        if (recap.topTracks.isEmpty()) {
            item {
                Surface(color = Palette.Card, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Chưa có lượt nghe hợp lệ trong giai đoạn này. Cứ nghe nhạc như bình thường, hệ thống sẽ tự dựng bục Top 1–2–3 ở nền.",
                        color = Palette.TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            val restTracks = recap.topTracks.drop(3).take(17)
            if (restTracks.isNotEmpty()) {
                item {
                    Text(
                        text = "XẾP HẠNG TIẾP THEO (#4+)",
                        color = Palette.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                itemsIndexed(restTracks, key = { _, stat -> stat.trackId }) { offset, stat ->
                    val rank = offset + 4
                    val liveTrack = tracksById[stat.trackId]
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Palette.Card)
                            .clickable { onPlayStatTrack(stat) }
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "#$rank",
                            color = Palette.TextMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(34.dp)
                        )
                        SharedTrackCover(
                            coverFile = liveTrack?.let { vault.coverFile(it) },
                            sizeDp = 44,
                            refreshTick = coverTick
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stat.title, color = Palette.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (stat.isInVault) stat.artist else "${stat.artist} • Đã xóa khỏi két",
                                color = Palette.TextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${stat.playCount} lượt", color = Palette.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(formatListenText(stat.totalListenedMs), color = Palette.TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        if (recap.topArtists.isNotEmpty()) {
            item {
                Text(
                    text = "TOP NGHỆ SĨ",
                    color = Palette.Accent,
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
                        .background(Palette.Card)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "${idx + 1}.",
                        color = if (idx < 3) Palette.Accent else Palette.TextMuted,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp)
                    )
                    Text(
                        text = artist.artist,
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${artist.playCount} lượt • ${formatListenText(artist.totalListenedMs)}",
                        color = Palette.TextMuted,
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
    progress: Float,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        color = Palette.Card,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
    ) {
        Column {
            // Thanh tiến độ mảnh phát sáng ngay mép trên Mini Player
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Palette.Divider)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .background(Brush.horizontalGradient(listOf(Palette.Accent, Palette.AccentAlt)))
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                SharedTrackCover(coverFile = vault.coverFile(track), sizeDp = 42, refreshTick = coverTick)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isPlaying) {
                            LiveEqualizerBars(isPlaying = true, barColor = Palette.Accent)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = track.artist,
                            color = Palette.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Tạm dừng" else "Phát",
                        tint = Palette.Accent
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Bài tiếp theo", tint = Palette.TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = Palette.Card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Palette.Divider.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, color = Palette.TextMuted, fontSize = 10.sp, letterSpacing = 0.5.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = Palette.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun readCompressedCoverBytes(context: Context, uri: Uri): ByteArray? {
    val maxRawBytes = 10 * 1024 * 1024
    val rawBytes = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                total += read
                if (total > maxRawBytes) return null
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
    }.getOrNull() ?: return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    if (rawBytes.size <= 1_200_000) return rawBytes

    var sample = 1
    while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) {
        sample *= 2
    }
    val decoded = BitmapFactory.decodeByteArray(
        rawBytes,
        0,
        rawBytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return null

    return try {
        val out = ByteArrayOutputStream()
        decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
        out.toByteArray()
    } finally {
        decoded.recycle()
    }
}
