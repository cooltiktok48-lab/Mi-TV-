package com.micinematic.launcher.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.micinematic.launcher.data.DeviceAudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocalAudioState(
    val tracks: List<DeviceAudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null
) {
    val currentTrack: DeviceAudioTrack?
        get() = tracks.getOrNull(currentIndex)
}

class LocalAudioPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private val _state = MutableStateFlow(LocalAudioState())
    val state: StateFlow<LocalAudioState> = _state.asStateFlow()

    fun setTracks(tracks: List<DeviceAudioTrack>) {
        val current = _state.value
        val nextIdx = if (tracks.isNotEmpty() && current.currentIndex !in tracks.indices) 0 else current.currentIndex
        _state.value = current.copy(tracks = tracks, currentIndex = nextIdx)
    }

    fun playTrackAt(index: Int) {
        val list = _state.value.tracks
        val track = list.getOrNull(index) ?: return
        releasePlayer()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, track.uri)
                setOnPreparedListener {
                    it.start()
                    _state.value = _state.value.copy(
                        currentIndex = index,
                        isPlaying = true,
                        durationMs = it.duration.toLong().coerceAtLeast(track.durationMs),
                        positionMs = 0L,
                        error = null
                    )
                }
                setOnCompletionListener {
                    skipNext()
                }
                prepareAsync()
            }
            player = mp
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isPlaying = false,
                error = "Could not play ${track.title}: ${err.message}"
            )
        }
    }

    fun togglePlayPause() {
        val mp = player
        if (mp == null) {
            if (_state.value.tracks.isNotEmpty()) {
                playTrackAt(_state.value.currentIndex.coerceAtLeast(0))
            }
            return
        }
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                _state.value = _state.value.copy(isPlaying = false, positionMs = mp.currentPosition.toLong())
            } else {
                mp.start()
                _state.value = _state.value.copy(isPlaying = true)
            }
        }
    }

    fun skipNext() {
        val size = _state.value.tracks.size
        if (size == 0) return
        val next = (_state.value.currentIndex + 1) % size
        playTrackAt(next)
    }

    fun skipPrevious() {
        val size = _state.value.tracks.size
        if (size == 0) return
        val prev = (_state.value.currentIndex - 1 + size) % size
        playTrackAt(prev)
    }

    fun seekBy(deltaMs: Long) {
        val mp = player ?: return
        runCatching {
            val target = (mp.currentPosition + deltaMs).coerceIn(0L, mp.duration.toLong().coerceAtLeast(1L))
            mp.seekTo(target.toInt())
            _state.value = _state.value.copy(positionMs = target)
        }
    }

    fun pollPosition() {
        val mp = player ?: return
        runCatching {
            if (mp.isPlaying) {
                _state.value = _state.value.copy(
                    positionMs = mp.currentPosition.toLong(),
                    durationMs = mp.duration.toLong().coerceAtLeast(_state.value.durationMs)
                )
            }
        }
    }

    private fun releasePlayer() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
    }

    fun release() {
        releasePlayer()
    }
}
