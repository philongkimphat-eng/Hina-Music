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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var listeningStats: ListeningStats
    private val statsExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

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

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = mediaSession?.player ?: return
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
                return
            }

            if (mediaItem != null) {
                beginSession(mediaItem, player, startClock = player.isPlaying)
            }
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

        if (activeInstance === this) {
            activeInstance = null
        }
        statsExecutor.shutdown()
        super.onDestroy()
    }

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

        // Xóa trạng thái phiên cũ ngay để không ghi trùng lượt nghe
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

        fun setSleepTimerMinutes(minutes: Int) {
            activeInstance?.applySleepTimer(minutes)
        }

        fun setStopAfterCurrentTrack(enabled: Boolean) {
            if (enabled) {
                activeInstance?.let { service ->
                    service.mainHandler.removeCallbacks(service.sleepRunnable)
                }
                _sleepTimerEndEpochMs.value = 0L
            }
            _stopAfterCurrentTrack.value = enabled
        }

        fun cancelSleepTimer() {
            activeInstance?.clearSleepTimer()
            _sleepTimerEndEpochMs.value = 0L
            _stopAfterCurrentTrack.value = false
        }
    }
}
