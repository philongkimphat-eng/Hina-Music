package com.localmusic.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

data class QueueEntry(
    val uid: String,
    val mediaId: String,
    val title: String,
    val artist: String,
    val artworkUri: String?
)

class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var listeningStats: ListeningStats
    private val statsExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    // Quản lý hàng chờ & thứ tự gốc khi bật/tắt ngẫu nhiên
    private val originalOrder = mutableListOf<MediaItem>()
    private var isMutatingQueue = false
    private var lastObservedIndex = -1
    private val updatedMetadataById = mutableMapOf<String, MediaItem>()

    // Trạng thái phiên nghe hiện tại
    private var activeTrackId: String? = null
    private var activeTitle: String = ""
    private var activeArtist: String = ""
    private var activeDurationMs: Long = 0L
    private var accumulatedListenedMs: Long = 0L
    private var playSegmentStartRealtimeMs: Long = -1L

    private val sleepRunnable = Runnable {
        _sleepTimerEndEpochMs.value = 0L
        mediaSession?.player?.let { player ->
            player.pause()
            flushActiveSession(player)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = mediaSession?.player ?: return
            if (isPlaying) {
                if (activeTrackId == null) {
                    player.currentMediaItem?.let { item ->
                        beginSession(item, player, startClock = true)
                        lastObservedIndex = player.currentMediaItemIndex
                        syncQueueState(player)
                        return
                    }
                }
                if (playSegmentStartRealtimeMs < 0L && activeTrackId != null) {
                    playSegmentStartRealtimeMs = SystemClock.elapsedRealtime()
                }
                refreshDurationIfMissing(player)
            } else {
                pauseClock()
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            val player = mediaSession?.player ?: return
            if (!isMutatingQueue) {
                syncQueueState(player)
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatModeState.value = repeatMode
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = mediaSession?.player ?: return
            val prevTrackId = activeTrackId
            val prevIdx = lastObservedIndex
            flushActiveSession(player)

            val shouldStopAfter = _stopAfterCurrentTrack.value && (
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                )

            if (shouldStopAfter) {
                _stopAfterCurrentTrack.value = false
                player.pause()
                player.seekTo(0L)
                if (mediaItem != null) {
                    beginSession(mediaItem, player, startClock = false)
                }
                lastObservedIndex = player.currentMediaItemIndex
                syncQueueState(player)
                return
            }

            val count = player.mediaItemCount
            val currentIdx = player.currentMediaItemIndex

            // Chốt chặn phụ: không phát 2 bài trùng nhau liên tiếp khi tự chuyển vòng ở chế độ ngẫu nhiên
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                _customShuffleEnabled.value &&
                prevTrackId != null &&
                mediaItem != null &&
                mediaItem.mediaId == prevTrackId &&
                count >= 2
            ) {
                val altIdx = (0 until count).firstOrNull { idx ->
                    idx != currentIdx && player.getMediaItemAt(idx).mediaId != prevTrackId
                }
                if (altIdx != null) {
                    player.seekToDefaultPosition(altIdx)
                    return
                }
            }

            // Khi lặp tất cả quay lại đầu vòng trong chế độ ngẫu nhiên, xáo mới phần còn lại mà không ngắt bài đang phát
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                _customShuffleEnabled.value &&
                player.repeatMode == Player.REPEAT_MODE_ALL &&
                currentIdx == 0 &&
                prevIdx >= count - 1 &&
                count >= 3 &&
                mediaItem != null
            ) {
                val remaining = (1 until count).map { player.getMediaItemAt(it) }
                val reshuffled = ShuffleHelper.buildUpcomingShuffled(
                    currentItem = mediaItem,
                    remainingItems = remaining,
                    keySelector = { it.mediaId }
                )
                isMutatingQueue = true
                try {
                    player.removeMediaItems(1, count)
                    player.addMediaItems(1, reshuffled)
                } finally {
                    isMutatingQueue = false
                }
            }

            lastObservedIndex = player.currentMediaItemIndex
            if (mediaItem != null) {
                beginSession(mediaItem, player, startClock = player.isPlaying)
            }
            syncQueueState(player)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = mediaSession?.player ?: return
            when (playbackState) {
                Player.STATE_READY -> refreshDurationIfMissing(player)
                Player.STATE_ENDED -> {
                    flushActiveSession(player)
                    _stopAfterCurrentTrack.value = false
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        listeningStats = ListeningStats(this)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.shuffleModeEnabled = false
        player.repeatMode = _repeatModeState.value
        player.addListener(playerListener)

        val sessionIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            if (player != null) {
                flushActiveSession(player)
            }
            stopSelf()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(sleepRunnable)
        _sleepTimerEndEpochMs.value = 0L
        _stopAfterCurrentTrack.value = false

        mediaSession?.run {
            flushActiveSession(player)
            player.removeListener(playerListener)
            player.release()
            release()
            mediaSession = null
        }

        originalOrder.clear()
        updatedMetadataById.clear()
        _queueItems.value = emptyList()
        _currentQueueIndex.value = -1

        if (activeInstance === this) {
            activeInstance = null
        }
        statsExecutor.shutdown()
        super.onDestroy()
    }

    // ---------- Điều khiển hàng chờ, trộn bài & lặp ----------

    private fun applyPlayTracks(items: List<MediaItem>, startIndex: Int, shuffleOverride: Boolean?) {
        val player = mediaSession?.player ?: return
        if (items.isEmpty()) return

        val safeStart = startIndex.coerceIn(0, items.lastIndex)
        val useShuffle = shuffleOverride ?: _customShuffleEnabled.value
        _customShuffleEnabled.value = useShuffle

        originalOrder.clear()
        originalOrder.addAll(items)
        items.forEach { updatedMetadataById.remove(it.mediaId) }

        val finalQueue: List<MediaItem>
        val finalStartIndex: Int
        if (useShuffle && items.size >= 2) {
            val picked = items[safeStart]
            val rest = items.filterIndexed { idx, _ -> idx != safeStart }
            val shuffledRest = ShuffleHelper.buildUpcomingShuffled(
                currentItem = picked,
                remainingItems = rest,
                keySelector = { it.mediaId }
            )
            finalQueue = listOf(picked) + shuffledRest
            finalStartIndex = 0
        } else {
            finalQueue = items
            finalStartIndex = safeStart
        }

        isMutatingQueue = true
        try {
            player.shuffleModeEnabled = false
            player.setMediaItems(finalQueue, finalStartIndex, 0L)
            player.prepare()
            player.play()
        } finally {
            isMutatingQueue = false
        }
        lastObservedIndex = finalStartIndex
        syncQueueState(player)
    }

    private fun applyPlayNext(item: MediaItem) {
        val player = mediaSession?.player ?: return
        if (player.mediaItemCount == 0) {
            applyPlayTracks(listOf(item), 0, _customShuffleEnabled.value)
            return
        }

        val currentIdx = player.currentMediaItemIndex.coerceIn(0, player.mediaItemCount - 1)
        val currentMediaId = player.getMediaItemAt(currentIdx).mediaId
        val insertIdx = (currentIdx + 1).coerceIn(0, player.mediaItemCount)

        if (originalOrder.isEmpty()) {
            originalOrder.addAll(snapshotQueue(player))
        }
        val origCurrentIdx = originalOrder.indexOfFirst { it.mediaId == currentMediaId }
        if (origCurrentIdx >= 0) {
            originalOrder.add(origCurrentIdx + 1, item)
        } else {
            originalOrder.add(item)
        }

        isMutatingQueue = true
        try {
            player.addMediaItem(insertIdx, item)
        } finally {
            isMutatingQueue = false
        }
        syncQueueState(player)
    }

    private fun applyAddToQueue(item: MediaItem) {
        val player = mediaSession?.player ?: return
        if (player.mediaItemCount == 0) {
            applyPlayTracks(listOf(item), 0, _customShuffleEnabled.value)
            return
        }

        if (originalOrder.isEmpty()) {
            originalOrder.addAll(snapshotQueue(player))
        }
        originalOrder.add(item)

        isMutatingQueue = true
        try {
            player.addMediaItem(item)
        } finally {
            isMutatingQueue = false
        }
        syncQueueState(player)
    }

    private fun applyRemoveQueueItem(index: Int) {
        val player = mediaSession?.player ?: return
        val count = player.mediaItemCount
        if (index !in 0 until count) return

        val removedId = player.getMediaItemAt(index).mediaId
        if (count == 1) {
            flushActiveSession(player)
            isMutatingQueue = true
            try {
                player.clearMediaItems()
                player.stop()
                originalOrder.clear()
                updatedMetadataById.clear()
            } finally {
                isMutatingQueue = false
            }
            lastObservedIndex = -1
            syncQueueState(player)
            return
        }

        isMutatingQueue = true
        try {
            player.removeMediaItem(index)
            if (!_customShuffleEnabled.value && index in originalOrder.indices &&
                originalOrder[index].mediaId == removedId
            ) {
                originalOrder.removeAt(index)
            } else {
                val origIdx = originalOrder.indexOfLast { it.mediaId == removedId }
                if (origIdx >= 0) originalOrder.removeAt(origIdx)
            }
        } finally {
            isMutatingQueue = false
        }
        lastObservedIndex = player.currentMediaItemIndex
        syncQueueState(player)
    }

    private fun applyMoveQueueItem(fromIndex: Int, toIndex: Int) {
        val player = mediaSession?.player ?: return
        val count = player.mediaItemCount
        if (fromIndex !in 0 until count || toIndex !in 0 until count || fromIndex == toIndex) return

        isMutatingQueue = true
        try {
            player.moveMediaItem(fromIndex, toIndex)
            if (!_customShuffleEnabled.value &&
                fromIndex in originalOrder.indices &&
                toIndex in originalOrder.indices
            ) {
                val moved = originalOrder.removeAt(fromIndex)
                originalOrder.add(toIndex, moved)
            }
        } finally {
            isMutatingQueue = false
        }
        lastObservedIndex = player.currentMediaItemIndex
        syncQueueState(player)
    }

    private fun applyJumpToQueueIndex(index: Int) {
        val player = mediaSession?.player ?: return
        if (index !in 0 until player.mediaItemCount) return
        player.seekToDefaultPosition(index)
        player.prepare()
        player.play()
        lastObservedIndex = index
        syncQueueState(player)
    }

    private fun applyClearUpcomingQueue() {
        val player = mediaSession?.player ?: return
        val count = player.mediaItemCount
        if (count <= 1) return
        val currentIdx = player.currentMediaItemIndex.coerceIn(0, count - 1)
        if (currentIdx >= count - 1) return

        isMutatingQueue = true
        try {
            player.removeMediaItems(currentIdx + 1, count)
            val kept = snapshotQueue(player)
            originalOrder.clear()
            originalOrder.addAll(kept)
        } finally {
            isMutatingQueue = false
        }
        syncQueueState(player)
    }

    private fun applySetCustomShuffle(enabled: Boolean) {
        val player = mediaSession?.player ?: run {
            _customShuffleEnabled.value = enabled
            return
        }
        player.shuffleModeEnabled = false
        _customShuffleEnabled.value = enabled

        val count = player.mediaItemCount
        if (count <= 1) {
            syncQueueState(player)
            return
        }

        val currentQueue = snapshotQueue(player)
        val currentIdx = player.currentMediaItemIndex.coerceIn(0, currentQueue.lastIndex)
        val currentItem = currentQueue[currentIdx]

        if (enabled) {
            if (originalOrder.isEmpty()) {
                originalOrder.addAll(currentQueue)
            }
            val remaining = currentQueue.filterIndexed { i, _ -> i != currentIdx }
            val shuffledRemaining = ShuffleHelper.buildUpcomingShuffled(
                currentItem = currentItem,
                remainingItems = remaining,
                keySelector = { it.mediaId }
            )
            isMutatingQueue = true
            try {
                if (currentIdx > 0) player.removeMediaItems(0, currentIdx)
                if (player.mediaItemCount > 1) player.removeMediaItems(1, player.mediaItemCount)
                if (shuffledRemaining.isNotEmpty()) player.addMediaItems(1, shuffledRemaining)
            } finally {
                isMutatingQueue = false
            }
        } else {
            val restored = reconcileOriginalOrder(currentQueue)
            val matchIdx = restored.indexOfFirst { it.mediaId == currentItem.mediaId }
            if (matchIdx >= 0) {
                val before = restored.subList(0, matchIdx).toList()
                val after = restored.subList(matchIdx + 1, restored.size).toList()
                isMutatingQueue = true
                try {
                    if (currentIdx > 0) player.removeMediaItems(0, currentIdx)
                    if (player.mediaItemCount > 1) player.removeMediaItems(1, player.mediaItemCount)
                    if (before.isNotEmpty()) player.addMediaItems(0, before)
                    if (after.isNotEmpty()) player.addMediaItems(before.size + 1, after)
                } finally {
                    isMutatingQueue = false
                }
            }
        }

        lastObservedIndex = player.currentMediaItemIndex
        syncQueueState(player)
    }

    private fun applySetRepeatMode(mode: Int) {
        _repeatModeState.value = mode
        mediaSession?.player?.repeatMode = mode
    }

    private fun applyUpdateTrack(item: MediaItem) {
        val player = mediaSession?.player ?: return
        updatedMetadataById[item.mediaId] = item
        for (i in originalOrder.indices) {
            if (originalOrder[i].mediaId == item.mediaId) {
                originalOrder[i] = item
            }
        }
        val currentIdx = player.currentMediaItemIndex
        isMutatingQueue = true
        try {
            for (i in 0 until player.mediaItemCount) {
                if (player.getMediaItemAt(i).mediaId == item.mediaId && i != currentIdx) {
                    player.replaceMediaItem(i, item)
                }
            }
        } finally {
            isMutatingQueue = false
        }
        if (activeTrackId == item.mediaId) {
            activeTitle = item.mediaMetadata.title?.toString().orEmpty().ifBlank { activeTitle }
            activeArtist = item.mediaMetadata.artist?.toString().orEmpty().ifBlank { activeArtist }
        }
        syncQueueState(player)
    }

    private fun applyRemoveTrackById(trackId: String) {
        val player = mediaSession?.player ?: return
        originalOrder.removeAll { it.mediaId == trackId }
        updatedMetadataById.remove(trackId)

        val currentIdx = player.currentMediaItemIndex
        if (currentIdx in 0 until player.mediaItemCount &&
            player.getMediaItemAt(currentIdx).mediaId == trackId &&
            player.mediaItemCount == 1
        ) {
            flushActiveSession(player)
        }

        isMutatingQueue = true
        try {
            for (i in player.mediaItemCount - 1 downTo 0) {
                if (player.getMediaItemAt(i).mediaId == trackId) {
                    player.removeMediaItem(i)
                }
            }
            if (player.mediaItemCount == 0) {
                player.stop()
            }
        } finally {
            isMutatingQueue = false
        }
        lastObservedIndex = if (player.mediaItemCount > 0) player.currentMediaItemIndex else -1
        syncQueueState(player)
    }

    private fun snapshotQueue(player: Player): List<MediaItem> {
        return List(player.mediaItemCount) { i -> player.getMediaItemAt(i) }
    }

    private fun reconcileOriginalOrder(currentQueue: List<MediaItem>): List<MediaItem> {
        val remainingCounts = currentQueue.groupingBy { it.mediaId }.eachCount().toMutableMap()
        val reconciled = mutableListOf<MediaItem>()

        for (item in originalOrder) {
            val left = remainingCounts[item.mediaId] ?: 0
            if (left > 0) {
                reconciled.add(item)
                remainingCounts[item.mediaId] = left - 1
            }
        }
        for (item in currentQueue) {
            val left = remainingCounts[item.mediaId] ?: 0
            if (left > 0) {
                reconciled.add(item)
                remainingCounts[item.mediaId] = left - 1
            }
        }
        originalOrder.clear()
        originalOrder.addAll(reconciled)
        return reconciled
    }

    private fun syncQueueState(player: Player) {
        val count = player.mediaItemCount
        if (count == 0) {
            _queueItems.value = emptyList()
            _currentQueueIndex.value = -1
            return
        }
        val entries = List(count) { i ->
            val rawItem = player.getMediaItemAt(i)
            val item = updatedMetadataById[rawItem.mediaId] ?: rawItem
            QueueEntry(
                uid = "$i:${item.mediaId}",
                mediaId = item.mediaId,
                title = item.mediaMetadata.title?.toString().orEmpty().ifBlank { "Bản nhạc" },
                artist = item.mediaMetadata.artist?.toString().orEmpty().ifBlank { "Không rõ nghệ sĩ" },
                artworkUri = item.mediaMetadata.artworkUri?.toString()
            )
        }
        _queueItems.value = entries
        _currentQueueIndex.value = player.currentMediaItemIndex.coerceIn(0, entries.lastIndex)
    }

    // ---------- Đếm lượt nghe chuẩn & hẹn giờ tắt ----------

    private fun beginSession(item: MediaItem, player: Player, startClock: Boolean) {
        activeTrackId = item.mediaId.takeIf { it.isNotBlank() }
        activeTitle = item.mediaMetadata.title?.toString().orEmpty().ifBlank { "Bản nhạc" }
        activeArtist = item.mediaMetadata.artist?.toString().orEmpty().ifBlank { "Không rõ nghệ sĩ" }
        activeDurationMs = if (
            player.currentMediaItem?.mediaId == activeTrackId && player.duration > 0L
        ) {
            player.duration
        } else {
            0L
        }
        accumulatedListenedMs = 0L
        playSegmentStartRealtimeMs = if (startClock && activeTrackId != null) {
            SystemClock.elapsedRealtime()
        } else {
            -1L
        }
    }

    private fun pauseClock() {
        if (playSegmentStartRealtimeMs >= 0L) {
            val elapsed = (SystemClock.elapsedRealtime() - playSegmentStartRealtimeMs)
                .coerceAtLeast(0L)
            accumulatedListenedMs += elapsed
            playSegmentStartRealtimeMs = -1L
        }
    }

    private fun refreshDurationIfMissing(player: Player) {
        val id = activeTrackId ?: return
        if (activeDurationMs <= 0L &&
            player.currentMediaItem?.mediaId == id &&
            player.duration > 0L
        ) {
            activeDurationMs = player.duration
        }
    }

    private fun flushActiveSession(player: Player) {
        pauseClock()
        val trackId = activeTrackId ?: return
        val totalListened = accumulatedListenedMs
        val durationToLog = if (
            activeDurationMs <= 0L &&
            player.currentMediaItem?.mediaId == trackId &&
            player.duration > 0L
        ) {
            player.duration
        } else {
            activeDurationMs
        }
        val titleSnapshot = activeTitle
        val artistSnapshot = activeArtist
        val loggedAtMs = System.currentTimeMillis()

        activeTrackId = null
        activeTitle = ""
        activeArtist = ""
        activeDurationMs = 0L
        accumulatedListenedMs = 0L
        playSegmentStartRealtimeMs = -1L

        if (!ListeningStats.isValidPlay(totalListened, durationToLog)) return

        statsExecutor.execute {
            val saved = listeningStats.recordPlay(
                trackId = trackId,
                title = titleSnapshot,
                artist = artistSnapshot,
                listenedMs = totalListened,
                trackDurationMs = durationToLog,
                timestampMs = loggedAtMs
            )
            if (saved) {
                _statsVersion.value += 1
            }
        }
    }

    private fun applySleepTimer(minutes: Int) {
        mainHandler.removeCallbacks(sleepRunnable)
        if (minutes <= 0) {
            _sleepTimerEndEpochMs.value = 0L
            return
        }
        val delayMs = minutes * 60_000L
        _sleepTimerEndEpochMs.value = System.currentTimeMillis() + delayMs
        mainHandler.postDelayed(sleepRunnable, delayMs)
    }

    private fun clearSleepTimer() {
        mainHandler.removeCallbacks(sleepRunnable)
        _sleepTimerEndEpochMs.value = 0L
        _stopAfterCurrentTrack.value = false
    }

    companion object {
        @Volatile
        private var activeInstance: MusicPlaybackService? = null

        private val _sleepTimerEndEpochMs = MutableStateFlow(0L)
        val sleepTimerEndEpochMs: StateFlow<Long> = _sleepTimerEndEpochMs.asStateFlow()

        private val _stopAfterCurrentTrack = MutableStateFlow(false)
        val stopAfterCurrentTrack: StateFlow<Boolean> = _stopAfterCurrentTrack.asStateFlow()

        private val _statsVersion = MutableStateFlow(0)
        val statsVersion: StateFlow<Int> = _statsVersion.asStateFlow()

        private val _queueItems = MutableStateFlow<List<QueueEntry>>(emptyList())
        val queueItems: StateFlow<List<QueueEntry>> = _queueItems.asStateFlow()

        private val _currentQueueIndex = MutableStateFlow(-1)
        val currentQueueIndex: StateFlow<Int> = _currentQueueIndex.asStateFlow()

        private val _customShuffleEnabled = MutableStateFlow(false)
        val customShuffleEnabled: StateFlow<Boolean> = _customShuffleEnabled.asStateFlow()

        private val _repeatModeState = MutableStateFlow(Player.REPEAT_MODE_OFF)
        val repeatModeState: StateFlow<Int> = _repeatModeState.asStateFlow()

        private inline fun runOnServiceMain(crossinline block: (MusicPlaybackService) -> Unit) {
            val service = activeInstance ?: return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                block(service)
            } else {
                service.mainHandler.post { block(service) }
            }
        }

        fun playTracks(items: List<MediaItem>, startIndex: Int, shuffleOverride: Boolean? = null) {
            runOnServiceMain { it.applyPlayTracks(items, startIndex, shuffleOverride) }
        }

        fun playNext(item: MediaItem) {
            runOnServiceMain { it.applyPlayNext(item) }
        }

        fun addToQueue(item: MediaItem) {
            runOnServiceMain { it.applyAddToQueue(item) }
        }

        fun removeQueueItem(index: Int) {
            runOnServiceMain { it.applyRemoveQueueItem(index) }
        }

        fun moveQueueItem(fromIndex: Int, toIndex: Int) {
            runOnServiceMain { it.applyMoveQueueItem(fromIndex, toIndex) }
        }

        fun jumpToQueueIndex(index: Int) {
            runOnServiceMain { it.applyJumpToQueueIndex(index) }
        }

        fun clearUpcomingQueue() {
            runOnServiceMain { it.applyClearUpcomingQueue() }
        }

        fun setCustomShuffle(enabled: Boolean) {
            if (activeInstance == null) {
                _customShuffleEnabled.value = enabled
                return
            }
            runOnServiceMain { it.applySetCustomShuffle(enabled) }
        }

        fun toggleCustomShuffle() {
            setCustomShuffle(!_customShuffleEnabled.value)
        }

        fun setRepeatMode(mode: Int) {
            if (activeInstance == null) {
                _repeatModeState.value = mode
                return
            }
            runOnServiceMain { it.applySetRepeatMode(mode) }
        }

        fun cycleRepeatMode() {
            val next = when (_repeatModeState.value) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            setRepeatMode(next)
        }

        fun updateTrackInQueue(item: MediaItem) {
            runOnServiceMain { it.applyUpdateTrack(item) }
        }

        fun removeTrackById(trackId: String) {
            runOnServiceMain { it.applyRemoveTrackById(trackId) }
        }

        fun setSleepTimerMinutes(minutes: Int) {
            runOnServiceMain { it.applySleepTimer(minutes) }
        }

        fun setStopAfterCurrentTrack(enabled: Boolean) {
            if (enabled) {
                runOnServiceMain { service ->
                    service.mainHandler.removeCallbacks(service.sleepRunnable)
                }
                _sleepTimerEndEpochMs.value = 0L
            }
            _stopAfterCurrentTrack.value = enabled
        }

        fun cancelSleepTimer() {
            runOnServiceMain { it.clearSleepTimer() }
            _sleepTimerEndEpochMs.value = 0L
            _stopAfterCurrentTrack.value = false
        }
    }
}
