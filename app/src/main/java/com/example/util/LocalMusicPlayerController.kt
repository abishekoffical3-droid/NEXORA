package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import com.example.data.local.entity.LocalTrackEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MusicRepeatMode {
    OFF, ALL, ONE
}

data class LocalMusicPlaybackState(
    val currentTrack: LocalTrackEntity? = null,
    val queue: List<LocalTrackEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.ALL,
    val selectedCategory: String = "ALL",
    val errorMessage: String? = null
)

/**
 * Pure playback queue & formatting helper functions (fully unit-testable on JVM).
 */
object MusicQueueNavigator {
    fun nextTrackIndex(
        currentIndex: Int,
        queueSize: Int,
        isShuffleEnabled: Boolean,
        repeatMode: MusicRepeatMode,
        randomSeed: Int = 0
    ): Int {
        if (queueSize <= 0) return -1
        if (repeatMode == MusicRepeatMode.ONE && currentIndex in 0 until queueSize) {
            return currentIndex
        }
        if (isShuffleEnabled && queueSize > 1) {
            val candidate = ((randomSeed % queueSize) + queueSize) % queueSize
            return if (candidate == currentIndex) (currentIndex + 1) % queueSize else candidate
        }
        val next = currentIndex + 1
        return when {
            next < queueSize -> next
            repeatMode == MusicRepeatMode.ALL -> 0
            else -> -1
        }
    }

    fun previousTrackIndex(
        currentIndex: Int,
        queueSize: Int,
        currentPositionMs: Long,
        repeatMode: MusicRepeatMode
    ): Int {
        if (queueSize <= 0) return -1
        if (currentPositionMs > 3000L && currentIndex in 0 until queueSize) {
            return currentIndex
        }
        val prev = currentIndex - 1
        return when {
            prev >= 0 -> prev
            repeatMode == MusicRepeatMode.ALL -> queueSize - 1
            else -> 0
        }
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }
}

/**
 * Singleton offline audio playback engine for user-selected device tracks.
 * Built on native Android MediaPlayer + AudioFocus for minimal RAM/CPU overhead on Android 8+ devices.
 */
class LocalMusicPlayerController private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _playbackState = MutableStateFlow(LocalMusicPlaybackState())
    val playbackState: StateFlow<LocalMusicPlaybackState> = _playbackState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false
    private var activeAllTracks: List<LocalTrackEntity> = emptyList()

    var onServiceStateSync: ((LocalMusicPlaybackState) -> Unit)? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_playbackState.value.isPlaying) {
                    resumeOnFocusGain = true
                    pause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try {
                    mediaPlayer?.setVolume(0.25f, 0.25f)
                } catch (_: Exception) {
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try {
                    mediaPlayer?.setVolume(1.0f, 1.0f)
                } catch (_: Exception) {
                }
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    resume()
                }
            }
        }
    }

    companion object {
        @Volatile
        private var instance: LocalMusicPlayerController? = null

        fun getInstance(context: Context): LocalMusicPlayerController {
            return instance ?: synchronized(this) {
                instance ?: LocalMusicPlayerController(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }

    fun updateLibrary(tracks: List<LocalTrackEntity>) {
        activeAllTracks = tracks
        val selectedCat = _playbackState.value.selectedCategory
        val filtered = filterTracks(tracks, selectedCat)
        val current = _playbackState.value.currentTrack
        val stillPresent = current != null && tracks.any { it.id == current.id }

        if (current != null && !stillPresent) {
            stopAndClear()
        }

        _playbackState.update { state ->
            state.copy(
                queue = filtered,
                currentTrack = if (stillPresent) tracks.find { it.id == current!!.id } else state.currentTrack
            )
        }
        onServiceStateSync?.invoke(_playbackState.value)
    }

    fun setCategoryFilter(category: String) {
        val filtered = filterTracks(activeAllTracks, category)
        _playbackState.update {
            it.copy(
                selectedCategory = category,
                queue = filtered
            )
        }
        onServiceStateSync?.invoke(_playbackState.value)
    }

    private fun filterTracks(tracks: List<LocalTrackEntity>, category: String): List<LocalTrackEntity> {
        return if (category.equals("ALL", ignoreCase = true)) {
            tracks
        } else {
            tracks.filter { it.moodCategory.equals(category, ignoreCase = true) }
        }
    }

    fun playTrack(track: LocalTrackEntity, queueOverride: List<LocalTrackEntity>? = null) {
        val targetQueue = queueOverride ?: _playbackState.value.queue.ifEmpty { listOf(track) }
        if (!requestAudioFocus()) {
            _playbackState.update { it.copy(errorMessage = "Audio focus unavailable right now.") }
            return
        }

        releaseMediaPlayer()
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(appContext, Uri.parse(track.uriString))
                setOnPreparedListener { prepared ->
                    prepared.start()
                    val realDuration = prepared.duration.toLong().coerceAtLeast(track.durationMs)
                    _playbackState.update {
                        it.copy(
                            currentTrack = track,
                            queue = targetQueue,
                            isPlaying = true,
                            currentPositionMs = 0L,
                            durationMs = realDuration,
                            errorMessage = null
                        )
                    }
                    startProgressTicker()
                    LocalMusicService.startOrUpdate(appContext)
                    onServiceStateSync?.invoke(_playbackState.value)
                }
                setOnCompletionListener {
                    handleTrackCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            errorMessage = "Could not play \"${track.title}\". File may have been moved."
                        )
                    }
                    stopProgressTicker()
                    LocalMusicService.startOrUpdate(appContext)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            releaseMediaPlayer()
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Unable to open audio file: ${e.localizedMessage ?: "Permission missing"}"
                )
            }
        }
    }

    fun togglePlayPause() {
        val state = _playbackState.value
        if (state.currentTrack == null) {
            val first = state.queue.firstOrNull() ?: activeAllTracks.firstOrNull()
            if (first != null) {
                playTrack(first)
            }
            return
        }

        if (state.isPlaying) {
            pause()
        } else {
            resume()
        }
    }

    fun pause() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Exception) {
        }
        stopProgressTicker()
        _playbackState.update { it.copy(isPlaying = false) }
        LocalMusicService.startOrUpdate(appContext)
        onServiceStateSync?.invoke(_playbackState.value)
    }

    fun resume() {
        val current = _playbackState.value.currentTrack ?: return
        val player = mediaPlayer
        if (player == null) {
            playTrack(current)
            return
        }
        if (!requestAudioFocus()) return
        try {
            player.start()
            _playbackState.update { it.copy(isPlaying = true, errorMessage = null) }
            startProgressTicker()
            LocalMusicService.startOrUpdate(appContext)
            onServiceStateSync?.invoke(_playbackState.value)
        } catch (_: Exception) {
            playTrack(current)
        }
    }

    fun seekTo(positionMs: Long) {
        val state = _playbackState.value
        val clamped = positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(1L))
        try {
            mediaPlayer?.seekTo(clamped.toInt())
            _playbackState.update { it.copy(currentPositionMs = clamped) }
            onServiceStateSync?.invoke(_playbackState.value)
        } catch (_: Exception) {
        }
    }

    fun skipNext() {
        val state = _playbackState.value
        val queue = state.queue
        if (queue.isEmpty()) return
        val currentIndex = queue.indexOfFirst { it.id == state.currentTrack?.id }
        val nextIndex = MusicQueueNavigator.nextTrackIndex(
            currentIndex = currentIndex,
            queueSize = queue.size,
            isShuffleEnabled = state.isShuffleEnabled,
            repeatMode = if (state.repeatMode == MusicRepeatMode.OFF) MusicRepeatMode.ALL else state.repeatMode,
            randomSeed = System.nanoTime().toInt()
        )
        if (nextIndex in queue.indices) {
            playTrack(queue[nextIndex], queue)
        }
    }

    fun skipPrevious() {
        val state = _playbackState.value
        val queue = state.queue
        if (queue.isEmpty()) return
        val currentIndex = queue.indexOfFirst { it.id == state.currentTrack?.id }
        if (state.currentPositionMs > 3000L && mediaPlayer != null) {
            seekTo(0L)
            return
        }
        val prevIndex = MusicQueueNavigator.previousTrackIndex(
            currentIndex = currentIndex,
            queueSize = queue.size,
            currentPositionMs = state.currentPositionMs,
            repeatMode = if (state.repeatMode == MusicRepeatMode.OFF) MusicRepeatMode.ALL else state.repeatMode
        )
        if (prevIndex in queue.indices) {
            playTrack(queue[prevIndex], queue)
        }
    }

    fun toggleShuffle() {
        _playbackState.update { it.copy(isShuffleEnabled = !it.isShuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _playbackState.update { state ->
            val next = when (state.repeatMode) {
                MusicRepeatMode.OFF -> MusicRepeatMode.ALL
                MusicRepeatMode.ALL -> MusicRepeatMode.ONE
                MusicRepeatMode.ONE -> MusicRepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    fun stopAndClear() {
        stopProgressTicker()
        releaseMediaPlayer()
        abandonAudioFocus()
        _playbackState.update {
            it.copy(
                currentTrack = null,
                isPlaying = false,
                currentPositionMs = 0L,
                durationMs = 0L
            )
        }
        LocalMusicService.stop(appContext)
        onServiceStateSync?.invoke(_playbackState.value)
    }

    private fun handleTrackCompleted() {
        val state = _playbackState.value
        val queue = state.queue
        if (queue.isEmpty()) {
            pause()
            return
        }
        val currentIndex = queue.indexOfFirst { it.id == state.currentTrack?.id }
        val nextIndex = MusicQueueNavigator.nextTrackIndex(
            currentIndex = currentIndex,
            queueSize = queue.size,
            isShuffleEnabled = state.isShuffleEnabled,
            repeatMode = state.repeatMode,
            randomSeed = System.nanoTime().toInt()
        )
        if (nextIndex in queue.indices) {
            playTrack(queue[nextIndex], queue)
        } else {
            stopProgressTicker()
            _playbackState.update { it.copy(isPlaying = false, currentPositionMs = 0L) }
            try {
                mediaPlayer?.seekTo(0)
            } catch (_: Exception) {
            }
            LocalMusicService.startOrUpdate(appContext)
            onServiceStateSync?.invoke(_playbackState.value)
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null) {
                    try {
                        if (player.isPlaying) {
                            val pos = player.currentPosition.toLong().coerceAtLeast(0L)
                            val dur = player.duration.toLong().coerceAtLeast(_playbackState.value.durationMs)
                            _playbackState.update {
                                it.copy(currentPositionMs = pos, durationMs = dur)
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
                delay(500L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
                .also { focusRequest = it }
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(audioFocusListener)
        }
    }
}
