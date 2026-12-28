package com.localmusic.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal object Palette {
    val Bg = Color(0xFF181825)
    val Surface = Color(0xFF1E1E2E)
    val Card = Color(0xFF252538)
    val CardHighlight = Color(0xFF2B3338)
    val Divider = Color(0xFF313244)
    val Accent = Color(0xFFA6E3A1)
    val AccentSoft = Color(0x28A6E3A1)
    val Danger = Color(0xFFF38BA8)
    val TextPrimary = Color(0xFFCDD6F4)
    val TextMuted = Color(0xFF9399B2)
}

@Composable
internal fun PlaylistsTabContent(
    playlists: List<Playlist>,
    selectedPlaylistId: String?,
    vaultTracks: List<Track>,
    vault: MusicVault,
    coverTick: Int,
    currentMediaId: String?,
    onSelectPlaylist: (String?) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylistClick: (Playlist) -> Unit,
    onDeletePlaylistClick: (Playlist) -> Unit,
    onAddTracksClick: (Playlist) -> Unit,
    onPlayPlaylist: (Playlist, Int, Boolean?) -> Unit,
    onMoveTrackInPlaylist: (String, Int, Int) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit
) {
    val tracksById = remember(vaultTracks) { vaultTracks.associateBy { it.id } }
    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    if (selectedPlaylist != null) {
        val resolvedTracks = remember(selectedPlaylist.trackIds, tracksById) {
            selectedPlaylist.trackIds.mapNotNull { tracksById[it] }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = Palette.Card, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onSelectPlaylist(null) }) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowBack,
                                contentDescription = "Quay lại danh sách",
                                tint = Palette.TextPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlaylist.name,
                                color = Palette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${resolvedTracks.size} bài hát",
                                color = Palette.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { onRenamePlaylistClick(selectedPlaylist) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Đổi tên danh sách",
                                tint = Palette.TextMuted
                            )
                        }
                        IconButton(onClick = { onDeletePlaylistClick(selectedPlaylist) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Xóa danh sách",
                                tint = Palette.Danger
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            enabled = resolvedTracks.isNotEmpty(),
                            onClick = { onPlayPlaylist(selectedPlaylist, 0, false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Palette.Accent,
                                contentColor = Palette.Bg
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Phát", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            enabled = resolvedTracks.isNotEmpty(),
                            onClick = { onPlayPlaylist(selectedPlaylist, 0, true) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = if (resolvedTracks.isNotEmpty()) Palette.Accent else Palette.TextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Trộn bài", color = Palette.TextPrimary, fontSize = 13.sp)
                        }
                        OutlinedButton(onClick = { onAddTracksClick(selectedPlaylist) }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Thêm bài",
                                tint = Palette.Accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (resolvedTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = Palette.Accent,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Danh sách này chưa có bài nào",
                            color = Palette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onAddTracksClick(selectedPlaylist) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Palette.Accent,
                                contentColor = Palette.Bg
                            )
                        ) {
                            Text("Thêm bài từ thư viện", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(resolvedTracks, key = { _, item -> item.id }) { idx, track ->
                        val isCurrent = track.id == currentMediaId
                        var menuExpanded by remember { mutableStateOf(false) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) Palette.CardHighlight else Palette.Card)
                                .clickable { onPlayPlaylist(selectedPlaylist, idx, null) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            SharedTrackCover(
                                coverFile = vault.coverFile(track),
                                sizeDp = 46,
                                refreshTick = coverTick
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = if (isCurrent) Palette.Accent else Palette.TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} • ${formatClockTime(track.durationMs)}",
                                    color = Palette.TextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                enabled = idx > 0,
                                onClick = { onMoveTrackInPlaylist(selectedPlaylist.id, idx, idx - 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Đưa lên",
                                    tint = if (idx > 0) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                enabled = idx < resolvedTracks.lastIndex,
                                onClick = { onMoveTrackInPlaylist(selectedPlaylist.id, idx, idx + 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Đưa xuống",
                                    tint = if (idx < resolvedTracks.lastIndex) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Tùy chọn",
                                        tint = Palette.TextMuted
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = Palette.Surface
                                ) {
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
                                        text = { Text("Gỡ khỏi danh sách", color = Palette.Danger) },
                                        onClick = {
                                            menuExpanded = false
                                            onRemoveTrackFromPlaylist(selectedPlaylist.id, track.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Màn hình danh sách các Playlist
    if (playlists.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = Palette.Accent,
                    modifier = Modifier.size(62.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Chưa có danh sách phát",
                    color = Palette.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Gom các bài cùng gu (chill, chạy bộ, học bài...) để nghe theo thứ tự hoặc trộn bài không lặp.",
                    color = Palette.TextMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onCreatePlaylistClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Palette.Accent,
                        contentColor = Palette.Bg
                    )
                ) {
                    Text("Tạo danh sách đầu tiên", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(playlists, key = { it.id }) { pl ->
                val validTracks = pl.trackIds.mapNotNull { tracksById[it] }
                val firstCover = validTracks.firstOrNull { vault.coverFile(it)?.exists() == true }
                    ?.let { vault.coverFile(it) }
                var menuExpanded by remember { mutableStateOf(false) }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Palette.Card)
                        .clickable { onSelectPlaylist(pl.id) }
                        .padding(12.dp)
                ) {
                    SharedTrackCover(
                        coverFile = firstCover,
                        sizeDp = 54,
                        refreshTick = coverTick
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pl.name,
                            color = Palette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${validTracks.size} bài hát",
                            color = Palette.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                    if (validTracks.isNotEmpty()) {
                        IconButton(onClick = { onPlayPlaylist(pl, 0, null) }) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Phát danh sách",
                                tint = Palette.Accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Tùy chọn danh sách",
                                tint = Palette.TextMuted
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = Palette.Surface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Thêm bài hát", color = Palette.TextPrimary) },
                                onClick = {
                                    menuExpanded = false
                                    onAddTracksClick(pl)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Đổi tên", color = Palette.TextPrimary) },
                                onClick = {
                                    menuExpanded = false
                                    onRenamePlaylistClick(pl)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Xóa danh sách", color = Palette.Danger) },
                                onClick = {
                                    menuExpanded = false
                                    onDeletePlaylistClick(pl)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QueuePanelContent(
    queueItems: List<QueueEntry>,
    currentQueueIndex: Int,
    vaultTracks: List<Track>,
    vault: MusicVault,
    coverTick: Int,
    shuffleEnabled: Boolean,
    onJumpTo: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearUpcoming: () -> Unit
) {
    val tracksById = remember(vaultTracks) { vaultTracks.associateBy { it.id } }

    Surface(
        color = Palette.Card,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = Palette.Accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hàng chờ (${queueItems.size} bài)",
                        color = Palette.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    if (shuffleEnabled) {
                        Text(
                            text = "Trộn ngẫu nhiên chống lặp 2 bài liên tiếp",
                            color = Palette.Accent,
                            fontSize = 11.sp
                        )
                    }
                }
                if (queueItems.size > 1 && currentQueueIndex < queueItems.lastIndex) {
                    TextButton(onClick = onClearUpcoming) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = Palette.Danger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Dọn sau", color = Palette.Danger, fontSize = 12.sp)
                    }
                }
            }

            HorizontalDivider(color = Palette.Divider, thickness = 1.dp)

            if (queueItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Hàng chờ đang trống", color = Palette.TextMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(queueItems, key = { _, entry -> entry.uid }) { idx, entry ->
                        val isCurrent = idx == currentQueueIndex
                        val coverFile = tracksById[entry.mediaId]?.let { vault.coverFile(it) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCurrent) Palette.CardHighlight else Palette.Surface)
                                .clickable { onJumpTo(idx) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            SharedTrackCover(
                                coverFile = coverFile,
                                sizeDp = 40,
                                refreshTick = coverTick
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    color = if (isCurrent) Palette.Accent else Palette.TextPrimary,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isCurrent) "Đang phát • ${entry.artist}" else entry.artist,
                                    color = if (isCurrent) Palette.Accent else Palette.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                enabled = idx > 0,
                                onClick = { onMoveItem(idx, idx - 1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Lên",
                                    tint = if (idx > 0) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                enabled = idx < queueItems.lastIndex,
                                onClick = { onMoveItem(idx, idx + 1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Xuống",
                                    tint = if (idx < queueItems.lastIndex) Palette.TextMuted else Palette.Divider,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveItem(idx) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Bỏ khỏi hàng chờ",
                                    tint = Palette.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreateRenamePlaylistDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text(dialogTitle, color = Palette.TextPrimary) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Ví dụ: Đêm khuya chill", color = Palette.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Palette.Accent,
                    unfocusedBorderColor = Palette.Divider,
                    focusedTextColor = Palette.TextPrimary,
                    unfocusedTextColor = Palette.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim()) }
            ) {
                Text(
                    confirmLabel,
                    color = if (name.trim().isNotEmpty()) Palette.Accent else Palette.TextMuted
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = Palette.TextMuted)
            }
        }
    )
}

@Composable
internal fun AddToPlaylistDialog(
    track: Track,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onTogglePlaylist: (String) -> Unit,
    onCreateNewWithTrack: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = {
            Column {
                Text("Thêm vào danh sách phát", color = Palette.TextPrimary, fontSize = 18.sp)
                Text(
                    text = track.title,
                    color = Palette.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (playlists.isEmpty()) {
                    Text(
                        text = "Bạn chưa có danh sách nào. Bấm tạo mới bên dưới để thêm bài ngay.",
                        color = Palette.TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            val included = track.id in pl.trackIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (included) Palette.AccentSoft else Palette.Card)
                                    .clickable { onTogglePlaylist(pl.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (included) Icons.Rounded.Check else Icons.Rounded.PlaylistAdd,
                                    contentDescription = null,
                                    tint = if (included) Palette.Accent else Palette.TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        color = Palette.TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pl.trackIds.size} bài",
                                        color = Palette.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onCreateNewWithTrack,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tạo danh sách mới & thêm bài", color = Palette.Accent, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Xong", color = Palette.TextPrimary)
            }
        }
    )
}

@Composable
internal fun AddTracksToPlaylistDialog(
    playlist: Playlist,
    allTracks: List<Track>,
    vault: MusicVault,
    coverTick: Int,
    onDismiss: () -> Unit,
    onToggleTrack: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(allTracks, filter) {
        val q = filter.trim()
        if (q.isEmpty()) allTracks
        else allTracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text("Chọn bài cho \"${playlist.name}\"", color = Palette.TextPrimary, fontSize = 17.sp) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Lọc tên bài / ca sĩ...", color = Palette.TextMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Palette.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = "Không có bài hát phù hợp",
                        color = Palette.TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.id }) { track ->
                            val checked = track.id in playlist.trackIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (checked) Palette.CardHighlight else Palette.Card)
                                    .clickable { onToggleTrack(track.id) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                SharedTrackCover(
                                    coverFile = vault.coverFile(track),
                                    sizeDp = 38,
                                    refreshTick = coverTick
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        color = Palette.TextPrimary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        color = Palette.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleTrack(track.id) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Palette.Accent,
                                        checkmarkColor = Palette.Bg,
                                        uncheckedColor = Palette.TextMuted
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Xong", color = Palette.Accent)
            }
        }
    )
}

@Composable
internal fun TrackEditDialog(
    track: Track,
    vault: MusicVault,
    coverTick: Int,
    isApplyingLink: Boolean,
    onDismiss: () -> Unit,
    onSaveText: (String, String) -> Unit,
    onPickCoverImage: () -> Unit,
    onApplyLink: (String) -> Unit
) {
    var title by remember(track.id, track.title) { mutableStateOf(track.title) }
    var artist by remember(track.id, track.artist) { mutableStateOf(track.artist) }
    var linkUrl by remember(track.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Surface,
        title = { Text("Sửa thông tin & ảnh bìa", color = Palette.TextPrimary, fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SharedTrackCover(
                        coverFile = vault.coverFile(track),
                        sizeDp = 64,
                        refreshTick = coverTick
                    )
                    OutlinedButton(
                        onClick = onPickCoverImage,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = Palette.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chọn ảnh bìa", color = Palette.TextPrimary, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên bài hát", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedLabelColor = Palette.Accent,
                        unfocusedLabelColor = Palette.TextMuted,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Nghệ sĩ", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedLabelColor = Palette.Accent,
                        unfocusedLabelColor = Palette.TextMuted,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = Palette.Divider)

                Text(
                    text = "Lấy tự động từ link YouTube / SoundCloud",
                    color = Palette.Accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it },
                    placeholder = { Text("Dán link youtube.com, youtu.be, soundcloud.com...", color = Palette.TextMuted, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = Palette.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Palette.Accent,
                        unfocusedBorderColor = Palette.Divider,
                        focusedTextColor = Palette.TextPrimary,
                        unfocusedTextColor = Palette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = linkUrl.isNotBlank() && !isApplyingLink,
                    onClick = { onApplyLink(linkUrl.trim()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Palette.CardHighlight,
                        contentColor = Palette.Accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isApplyingLink) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Palette.Accent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Kéo tên, tác giả & ảnh bìa HD", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().isNotEmpty(),
                onClick = { onSaveText(title.trim(), artist.trim().ifBlank { "Không rõ nghệ sĩ" }) }
            ) {
                Text("Lưu", color = Palette.Accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = Palette.TextMuted)
            }
        }
    )
}

@Composable
internal fun SharedTrackCover(
    coverFile: File?,
    sizeDp: Int,
    refreshTick: Int,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = coverFile?.absolutePath,
        key2 = refreshTick,
        key3 = coverFile?.lastModified()
    ) {
        value = coverFile?.takeIf { it.exists() }?.let { file ->
            withContext(Dispatchers.IO) {
                decodeCoverBitmap(file, sizeDp * 3)
            }
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.Divider),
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
                tint = Palette.Accent,
                modifier = Modifier.size((sizeDp * 0.45f).dp)
            )
        }
    }
}

private fun decodeCoverBitmap(file: File, reqPx: Int): Bitmap? {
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

internal fun formatClockTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}

internal fun formatListenText(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L -> "${hours}g ${minutes}p"
        totalMinutes > 0L -> "$totalMinutes phút"
        else -> "${(ms / 1000L).coerceAtLeast(0L)} giây"
    }
}

internal fun formatBytesText(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
