package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.LocalTrackEntity
import com.example.data.repository.LocalMusicRepository
import com.example.util.LocalMusicPlaybackState
import com.example.util.LocalMusicPlayerController
import com.example.util.MusicRepeatMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LocalMusicUiState(
    val allTracks: List<LocalTrackEntity> = emptyList(),
    val filteredTracks: List<LocalTrackEntity> = emptyList(),
    val selectedCategory: String = "ALL",
    val currentTrack: LocalTrackEntity? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.ALL,
    val isImporting: Boolean = false,
    val statusMessage: String? = null
)

class LocalMusicViewModel(
    private val localMusicRepository: LocalMusicRepository,
    private val playerController: LocalMusicPlayerController
) : ViewModel() {

    private val _isImporting = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LocalMusicUiState> = combine(
        localMusicRepository.allTracks,
        playerController.playbackState,
        _isImporting,
        _statusMessage
    ) { tracks, playback, importing, message ->
        val category = playback.selectedCategory
        val filtered = if (category.equals("ALL", ignoreCase = true)) {
            tracks
        } else {
            tracks.filter { it.moodCategory.equals(category, ignoreCase = true) }
        }
        LocalMusicUiState(
            allTracks = tracks,
            filteredTracks = filtered,
            selectedCategory = category,
            currentTrack = playback.currentTrack,
            isPlaying = playback.isPlaying,
            currentPositionMs = playback.currentPositionMs,
            durationMs = playback.durationMs,
            isShuffleEnabled = playback.isShuffleEnabled,
            repeatMode = playback.repeatMode,
            isImporting = importing,
            statusMessage = message ?: playback.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LocalMusicUiState()
    )

    init {
        viewModelScope.launch {
            localMusicRepository.allTracks.collect { tracks ->
                playerController.updateLibrary(tracks)
            }
        }
    }

    fun importAudioUris(
        context: Context,
        uris: List<Uri>,
        defaultCategory: String = "FOCUS",
        autoPlayFirst: Boolean = true
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            try {
                val imported = localMusicRepository.importAudioUris(context, uris, defaultCategory)
                if (imported.isNotEmpty()) {
                    _statusMessage.value = if (imported.size == 1) {
                        "Added \"${imported.first().title}\""
                    } else {
                        "Added ${imported.size} tracks to library"
                    }
                    if (autoPlayFirst && playerController.playbackState.value.currentTrack == null) {
                        playerController.playTrack(imported.first(), imported)
                    }
                }
            } catch (e: Exception) {
                _statusMessage.value = "Could not import audio: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun playTrack(track: LocalTrackEntity) {
        val queue = uiState.value.filteredTracks.ifEmpty { uiState.value.allTracks }
        playerController.playTrack(track, queue)
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun setCategoryFilter(category: String) = playerController.setCategoryFilter(category)
    fun stopAndClear() = playerController.stopAndClear()

    fun cycleTrackCategory(track: LocalTrackEntity) {
        val nextCategory = when (track.moodCategory.uppercase()) {
            "FOCUS" -> "WORKOUT"
            "WORKOUT" -> "RELAX"
            else -> "FOCUS"
        }
        viewModelScope.launch {
            localMusicRepository.updateTrackCategory(track.id, nextCategory)
        }
    }

    fun removeTrack(trackId: String) {
        viewModelScope.launch {
            localMusicRepository.removeTrack(trackId)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
        playerController.clearError()
    }
}

class LocalMusicViewModelFactory(
    private val localMusicRepository: LocalMusicRepository,
    private val playerController: LocalMusicPlayerController
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LocalMusicViewModel::class.java)) {
            return LocalMusicViewModel(localMusicRepository, playerController) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
