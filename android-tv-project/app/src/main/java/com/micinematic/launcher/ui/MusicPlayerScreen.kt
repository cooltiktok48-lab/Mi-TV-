package com.micinematic.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.media.ActiveMediaSnapshot
import com.micinematic.launcher.media.LocalAudioPlayer
import com.micinematic.launcher.media.LocalAudioState
import com.micinematic.launcher.media.TvMediaSessionBridge
import kotlinx.coroutines.delay

@Composable
fun MusicPlayerScreen(
    mediaState: ActiveMediaSnapshot,
    localAudioState: LocalAudioState,
    hasAudioPermission: Boolean,
    mediaBridge: TvMediaSessionBridge,
    localAudioPlayer: LocalAudioPlayer,
    accentColor: Color,
    onRequestAudioPermission: () -> Unit,
    onScanLocalAudio: () -> Unit,
    onClose: () -> Unit
) {
    LaunchedEffect(localAudioState.isPlaying) {
        while (localAudioState.isPlaying) {
            localAudioPlayer.pollPosition()
            delay(500L)
        }
    }

    val usingExternalSession = mediaState.hasActiveSession
    val title = if (usingExternalSession) mediaState.title
    else localAudioState.currentTrack?.title ?: "Music Player"
    val artist = if (usingExternalSession) mediaState.artist.ifBlank { mediaState.sourcePackage.orEmpty() }
    else localAudioState.currentTrack?.artist ?: "No Active Session"
    val album = if (usingExternalSession) mediaState.album
    else localAudioState.currentTrack?.album ?: ""
    val isPlaying = if (usingExternalSession) mediaState.isPlaying else localAudioState.isPlaying
    val posMs = if (usingExternalSession) mediaState.positionMs else localAudioState.positionMs
    val durMs = if (usingExternalSession) mediaState.durationMs else localAudioState.durationMs
    val progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF05070C))) {
        // Cinematic Blurred Backdrop
        if (usingExternalSession && mediaState.artwork != null) {
            Image(
                bitmap = mediaState.artwork.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(42.dp)
            )
        } else {
            AsyncImage(
                model = "file:///android_asset/wallpapers/album_cover_nocturne.jpg",
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(34.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xB805070C), Color(0xCC05070C), Color(0xF205070C))
                    )
                )
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp)
        ) {
            // Top Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (usingExternalSession) "Now Playing · ${mediaState.sourcePackage ?: "Media Session"}"
                    else "Cinematic Music Player",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvGlassButton("Notification Access", accentColor = accentColor) {
                        mediaBridge.openNotificationAccessSettings()
                    }
                    TvGlassButton("Refresh Session", accentColor = accentColor) {
                        mediaBridge.startObserving()
                    }
                    if (!hasAudioPermission) {
                        TvGlassButton("Scan Local Music", accentColor = accentColor, onClick = onRequestAudioPermission)
                    } else {
                        TvGlassButton("Refresh Local Audio", accentColor = accentColor, onClick = onScanLocalAudio)
                    }
                    TvGlassButton("Back to Launcher", selected = true, accentColor = accentColor, onClick = onClose)
                }
            }

            // Center Stage: Large Album Artwork + Track Info + Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(42.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(250.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF0E1525))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
                ) {
                    if (usingExternalSession && mediaState.artwork != null) {
                        Image(
                            bitmap = mediaState.artwork.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = "file:///android_asset/wallpapers/album_cover_nocturne.jpg",
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (album.isNotBlank()) "$artist · $album" else artist,
                        color = Color(0xCCCBD5E1),
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!usingExternalSession && localAudioState.currentTrack == null) {
                        Text(
                            text = mediaState.statusExplanation.ifBlank {
                                "Start playback in Spotify, YouTube Music, or Plexamp after granting Notification Access — or scan local audio files stored on your TV."
                            },
                            color = Color(0xFF93C5FD),
                            fontSize = 13.sp
                        )
                    }

                    // Progress Bar
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color(0x2EFFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(accentColor)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(formatMs(posMs), color = Color(0x99CBD5E1), fontSize = 12.sp)
                            Text(if (isPlaying) "Playing" else "Paused", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                            Text(formatMs(durMs), color = Color(0x99CBD5E1), fontSize = 12.sp)
                        }
                    }

                    // Remote Transport Controls
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvGlassButton("Previous", accentColor = accentColor) {
                            if (usingExternalSession) mediaBridge.skipPrevious()
                            else localAudioPlayer.skipPrevious()
                        }
                        TvGlassButton("-10s", accentColor = accentColor) {
                            if (usingExternalSession && mediaState.canSeek) {
                                mediaBridge.seekTo((posMs - 10_000L).coerceAtLeast(0L))
                            } else {
                                localAudioPlayer.seekBy(-10_000L)
                            }
                        }
                        TvGlassButton(
                            label = if (isPlaying) "Pause" else "Play",
                            selected = true,
                            accentColor = accentColor
                        ) {
                            if (usingExternalSession) mediaBridge.togglePlayPause()
                            else localAudioPlayer.togglePlayPause()
                        }
                        TvGlassButton("+10s", accentColor = accentColor) {
                            if (usingExternalSession && mediaState.canSeek) {
                                mediaBridge.seekTo((posMs + 10_000L).coerceAtMost(durMs.coerceAtLeast(1L)))
                            } else {
                                localAudioPlayer.seekBy(10_000L)
                            }
                        }
                        TvGlassButton("Next", accentColor = accentColor) {
                            if (usingExternalSession) mediaBridge.skipNext()
                            else localAudioPlayer.skipNext()
                        }
                    }
                }
            }

            // Local Audio Queue Strip (when local audio files exist on TV/USB)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (localAudioState.tracks.isEmpty()) "Local TV Audio Library (0 tracks scanned)"
                    else "Local TV Audio Library (${localAudioState.tracks.size} tracks)",
                    color = Color(0x99CBD5E1),
                    fontSize = 12.sp
                )
                if (localAudioState.tracks.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(localAudioState.tracks.take(25)) { idx, track ->
                            TvGlassButton(
                                label = "${track.title} · ${track.artist}",
                                selected = !usingExternalSession && idx == localAudioState.currentIndex,
                                accentColor = accentColor
                            ) {
                                localAudioPlayer.playTrackAt(idx)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
