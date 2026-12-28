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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val BgDark = Color(0xFF181825)
private val SurfaceDark = Color(0xFF1E1E2E)
private val CardDark = Color(0xFF252538)
private val AccentGreen = Color(0xFFA6E3A1)
private val TextPrimary = Color(0xFFCDD6F4)
private val TextMuted = Color(0xFF9399B2)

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
                LocalMusicScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalMusicScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vault = remember { MusicVault(context) }

    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var isImporting by remember { mutableStateOf(false) }
    var trackToDelete by remember { mutableStateOf<Track?>(null) }

    var controller by remember { mutableStateOf<MediaController?>(null) }
    var currentMediaId by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragValue by remember { mutableFloatStateOf(0f) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Vẫn phát nhạc bình thường nếu từ chối quyền thông báo */ }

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

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            val (count, updated) = withContext(Dispatchers.IO) { vault.importUris(uris) }
            tracks = updated
            isImporting = false
            Toast.makeText(
                context,
                if (count > 0) "Đã nạp $count bài vào két app" else "Không thể nạp file đã chọn",
                Toast.LENGTH_SHORT
            ).show()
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

    LaunchedEffect(controller, isPlaying, isDraggingSlider) {
        val mc = controller ?: return@LaunchedEffect
        while (true) {
            if (!isDraggingSlider) {
                positionMs = mc.currentPosition.coerceAtLeast(0L)
                val dur = mc.duration
                if (dur > 0L) durationMs = dur
            }
            delay(500L)
        }
    }

    val currentTrack = remember(tracks, currentMediaId) {
        tracks.firstOrNull { it.id == currentMediaId }
    }
    val totalVaultBytes = remember(tracks) { tracks.sumOf { it.sizeBytes } }

    fun playAt(index: Int) {
        val mc = controller ?: return
        if (index !in tracks.indices) return
        val items = tracks.map { it.toMediaItem(vault) }
        mc.setMediaItems(items, index, 0L)
        mc.prepare()
        mc.play()
        currentMediaId = tracks[index].id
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

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark),
                title = {
                    Column {
                        Text(
                            text = "LocalMusic",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${tracks.size} bài • ${formatSize(totalVaultBytes)} trong két kín",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { importLauncher.launch(arrayOf("audio/*")) },
                containerColor = AccentGreen,
                contentColor = BgDark
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Nạp nhạc vào két")
            }
        },
        bottomBar = {
            if (currentTrack != null) {
                val effectiveDuration = if (durationMs > 0L) durationMs else currentTrack.durationMs
                val maxRange = effectiveDuration.coerceAtLeast(1L).toFloat()
                val shownPosition = if (isDraggingSlider) sliderDragValue else positionMs.toFloat()

                Surface(color = SurfaceDark, tonalElevation = 6.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        HorizontalDivider(color = CardDark, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TrackCover(
                                coverFile = vault.coverFile(currentTrack),
                                sizeDp = 44
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentTrack.title,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentTrack.artist,
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { controller?.seekToPreviousMediaItem() }) {
                                Icon(
                                    Icons.Rounded.SkipPrevious,
                                    contentDescription = "Bài trước",
                                    tint = TextPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    val mc = controller ?: return@IconButton
                                    if (mc.isPlaying) mc.pause() else mc.play()
                                }
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Tạm dừng" else "Phát",
                                    tint = AccentGreen,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            IconButton(onClick = { controller?.seekToNextMediaItem() }) {
                                Icon(
                                    Icons.Rounded.SkipNext,
                                    contentDescription = "Bài kế tiếp",
                                    tint = TextPrimary
                                )
                            }
                        }

                        Slider(
                            value = shownPosition.coerceIn(0f, maxRange),
                            onValueChange = {
                                isDraggingSlider = true
                                sliderDragValue = it
                            },
                            onValueChangeFinished = {
                                val target = sliderDragValue.toLong()
                                controller?.seekTo(target)
                                positionMs = target
                                isDraggingSlider = false
                            },
                            valueRange = 0f..maxRange,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentGreen,
                                activeTrackColor = AccentGreen,
                                inactiveTrackColor = Color(0xFF45475A)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatTime(shownPosition.toLong()),
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                            Text(
                                text = formatTime(effectiveDuration),
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isImporting) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = AccentGreen,
                    trackColor = CardDark
                )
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
                            text = "Chọn các file nhạc từ máy để chép thẳng vào bộ nhớ riêng của app. Sau đó bạn có thể xóa file gốc ngoài máy.",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { importLauncher.launch(arrayOf("audio/*")) },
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
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(tracks, key = { _, item -> item.id }) { index, track ->
                        val isCurrent = track.id == currentMediaId
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) Color(0xFF2B3338) else CardDark)
                                .clickable { playAt(index) }
                                .padding(10.dp)
                        ) {
                            TrackCover(
                                coverFile = vault.coverFile(track),
                                sizeDp = 50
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
                                Text(
                                    text = "${track.artist} • ${formatTime(track.durationMs)}",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { trackToDelete = track }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Xóa bài hát",
                                    tint = TextMuted
                                )
                            }
                        }
                    }
                }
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
                    "Bài \"${pending.title}\" sẽ bị xóa vĩnh viễn khỏi bộ nhớ riêng của app.",
                    color = TextMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        trackToDelete = null
                        confirmDelete(pending)
                    }
                ) {
                    Text("Xóa", color = Color(0xFFF38BA8))
                }
            },
            dismissButton = {
                TextButton(onClick = { trackToDelete = null }) {
                    Text("Hủy", color = TextPrimary)
                }
            }
        )
    }
}

@Composable
private fun TrackCover(
    coverFile: File?,
    sizeDp: Int,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = coverFile?.absolutePath) {
        value = coverFile?.takeIf { it.exists() }?.let { file ->
            withContext(Dispatchers.IO) {
                decodeSampledBitmap(file, sizeDp * 3)
            }
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF313244)),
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
                modifier = Modifier.size((sizeDp * 0.5f).dp)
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

private fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
