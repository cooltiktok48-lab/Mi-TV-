package com.micinematic.launcher.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.media.ActiveMediaSnapshot
import com.micinematic.launcher.media.LocalAudioPlayer
import com.micinematic.launcher.media.LocalAudioState
import com.micinematic.launcher.media.TvMediaSessionBridge
import kotlinx.coroutines.delay

/**
 * Full-screen music player. Shows the real track from the active media session (or the
 * launcher's own player for music files stored on the TV). When nothing is available it says
 * so and offers the fix, instead of pretending to play.
 */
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
    onOpenAllApps: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var maxVolume by remember {
        mutableIntStateOf(audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1))
    }
    var currentVolume by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    var showLocalLibrary by remember { mutableStateOf(false) }
    var noticeBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        mediaBridge.refresh()
        maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    LaunchedEffect(localAudioState.isPlaying) {
        while (localAudioState.isPlaying) {
            localAudioPlayer.pollPosition()
            delay(500L)
        }
    }

    val nowPlaying = resolveNowPlaying(mediaState, localAudioState)
    val positionMs = rememberLivePositionMs(mediaState, localAudioState, nowPlaying)
    val volumeFraction = (currentVolume.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)

    fun adjustVolume(deltaSteps: Int) {
        val next = (currentVolume + deltaSteps).coerceIn(0, maxVolume)
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0) }
        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    fun openAccess() {
        mediaBridge.openNotificationAccessSettings()
            .onSuccess { hint -> noticeBanner = hint }
            .onFailure { err -> noticeBanner = err.message }
    }

    fun openLocalLibrary() {
        if (!hasAudioPermission) {
            onRequestAudioPermission()
        } else {
            onScanLocalAudio()
            showLocalLibrary = true
        }
    }

    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(nowPlaying == null) {
        delay(200L)
        runCatching { primaryFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B12))
    ) {
        // Backdrop: the track's own artwork, heavily blurred, when the app provides one.
        val art = nowPlaying?.artwork
        if (art != null) {
            // Pre-blurred once (Android 9/10 has no live blur), so it never flickers.
            val img = remember(art) {
                com.micinematic.launcher.data.WallpaperImages.blurSmall(art, 96, 54, 3).asImageBitmap()
            }
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            BlurredWallpaperLayer()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.18f),
                            Color(0xCC0A0E17),
                            Color(0xF205070C)
                        )
                    )
                )
        )

        TvIconButton(
            icon = Icons.Rounded.Home,
            contentDescription = "Back to Home",
            sizeDp = 40.dp,
            iconSizeDp = 20.dp,
            containerColor = Color(0x55000000),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 24.dp, end = 40.dp),
            onClick = onClose
        )

        if (nowPlaying == null) {
            // Honest empty / permission state.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 40.dp)
            ) {
                Icon(
                    imageVector = if (mediaState.permissionGranted) Icons.Rounded.MusicOff else Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = when {
                        mediaState.permissionGranted -> "Nothing is playing"
                        mediaState.accessBlockedByLowRam -> if (mediaState.systemMusicActive) "Music is playing" else "Song details aren't available on this TV"
                        else -> "Allow Notification Access"
                    },
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (mediaState.permissionGranted) {
                        "Start a song in YouTube Music, Spotify or another music app and it will appear here with its artwork and controls."
                    } else if (mediaState.accessBlockedByLowRam) {
                        mediaState.statusExplanation
                    } else {
                        "Android only lets a launcher see the song playing in another app after you allow Notification Access for MI CINEMATIC LAUNCHER. Nothing else is read or stored."
                    },
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!mediaState.permissionGranted && mediaState.accessBlockedByLowRam) {
                        TvGlassButton(
                            label = "Previous",
                            accentColor = accentColor,
                            onClick = { mediaBridge.skipPrevious() }
                        )
                        TvGlassButton(
                            label = "Play / Pause",
                            selected = true,
                            accentColor = accentColor,
                            modifier = Modifier.focusRequester(primaryFocus),
                            onClick = { mediaBridge.togglePlayPause() }
                        )
                        TvGlassButton(
                            label = "Next",
                            accentColor = accentColor,
                            onClick = { mediaBridge.skipNext() }
                        )
                    } else if (!mediaState.permissionGranted) {
                        TvGlassButton(
                            label = "Open Notification Access",
                            selected = true,
                            accentColor = accentColor,
                            modifier = Modifier.focusRequester(primaryFocus),
                            onClick = { openAccess() }
                        )
                        TvGlassButton(
                            label = "Music on this TV",
                            accentColor = accentColor,
                            onClick = { openLocalLibrary() }
                        )
                    } else {
                        TvGlassButton(
                            label = "Music on this TV",
                            selected = true,
                            accentColor = accentColor,
                            modifier = Modifier.focusRequester(primaryFocus),
                            onClick = { openLocalLibrary() }
                        )
                        TvGlassButton(
                            label = "Open an app",
                            accentColor = accentColor,
                            onClick = {
                                onClose()
                                onOpenAllApps()
                            }
                        )
                    }
                }
                noticeBanner?.let { msg ->
                    Text(text = msg, color = Color(0xFFFDE68A), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        } else {
            // Album art on top, song title and artist BELOW it (as requested).
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 36.dp)
                    .widthIn(max = 560.dp)
            ) {
                TrackArtwork(artwork = nowPlaying.artwork, size = 230.dp, corner = 24.dp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = nowPlaying.title,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                val sub = listOf(nowPlaying.artist, nowPlaying.album).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        color = Color(0xFFCBD5E1),
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = listOf(
                        if (nowPlaying.isPlaying) "Playing" else "Paused",
                        nowPlaying.sourceLabel
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    color = if (nowPlaying.isPlaying) Color(0xFF4ADE80) else Color(0xFFFDE68A),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 120.dp, vertical = 22.dp)
            ) {
                if (showLocalLibrary && localAudioState.tracks.isNotEmpty()) {
                    LocalTrackStrip(localAudioState, localAudioPlayer, accentColor)
                }

                if (nowPlaying.durationMs > 0L) {
                    SeekRow(
                        positionMs = positionMs,
                        durationMs = nowPlaying.durationMs,
                        canSeek = nowPlaying.canSeek,
                        onSeekBy = { delta ->
                            if (nowPlaying.isLocal) localAudioPlayer.seekBy(delta)
                            else mediaBridge.seekTo((positionMs + delta).coerceIn(0L, nowPlaying.durationMs))
                        }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    TvIconButton(
                        icon = Icons.Rounded.LibraryMusic,
                        contentDescription = "Music on this TV",
                        sizeDp = 40.dp,
                        iconSizeDp = 18.dp,
                        containerColor = Color(0x2EFFFFFF),
                        selected = showLocalLibrary
                    ) {
                        if (showLocalLibrary) showLocalLibrary = false else openLocalLibrary()
                    }
                    TvIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous Track",
                        sizeDp = 48.dp,
                        iconSizeDp = 24.dp,
                        containerColor = Color(0x38FFFFFF)
                    ) {
                        if (nowPlaying.isLocal) localAudioPlayer.skipPrevious() else mediaBridge.skipPrevious()
                    }
                    TvIconButton(
                        icon = if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (nowPlaying.isPlaying) "Pause" else "Play",
                        sizeDp = 64.dp,
                        iconSizeDp = 32.dp,
                        containerColor = Color.White,
                        focusedContainerColor = Color(0xFF7DD3FC),
                        iconTint = Color(0xFF090D16),
                        focusedIconTint = Color(0xFF090D16),
                        modifier = Modifier.focusRequester(primaryFocus)
                    ) {
                        if (nowPlaying.isLocal) localAudioPlayer.togglePlayPause() else mediaBridge.togglePlayPause()
                    }
                    TvIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next Track",
                        sizeDp = 48.dp,
                        iconSizeDp = 24.dp,
                        containerColor = Color(0x38FFFFFF)
                    ) {
                        if (nowPlaying.isLocal) localAudioPlayer.skipNext() else mediaBridge.skipNext()
                    }
                    TvIconButton(
                        icon = Icons.Rounded.VolumeDown,
                        contentDescription = "Volume down",
                        sizeDp = 40.dp,
                        iconSizeDp = 18.dp,
                        containerColor = Color(0x2EFFFFFF)
                    ) { adjustVolume(-1) }
                    Text(
                        text = "${(volumeFraction * 100).toInt()}%",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp
                    )
                    TvIconButton(
                        icon = Icons.Rounded.VolumeUp,
                        contentDescription = "Volume up",
                        sizeDp = 40.dp,
                        iconSizeDp = 18.dp,
                        containerColor = Color(0x2EFFFFFF)
                    ) { adjustVolume(1) }
                }
            }
        }

        // Local library also reachable from the empty state.
        if (nowPlaying == null && showLocalLibrary) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 80.dp, vertical = 28.dp)
            ) {
                if (localAudioState.tracks.isEmpty()) {
                    Text(
                        text = "No music files were found on this TV's storage.",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                } else {
                    LocalTrackStrip(localAudioState, localAudioPlayer, accentColor)
                }
            }
        }
    }
}

@Composable
private fun LocalTrackStrip(
    localAudioState: LocalAudioState,
    localAudioPlayer: LocalAudioPlayer,
    accentColor: Color
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        itemsIndexed(localAudioState.tracks.take(50)) { idx, track ->
            TvGlassButton(
                label = if (track.artist.isNotBlank()) "${track.title} · ${track.artist}" else track.title,
                selected = idx == localAudioState.currentIndex && (localAudioState.isPlaying || localAudioState.positionMs > 0L),
                accentColor = accentColor
            ) {
                localAudioPlayer.playTrackAt(idx)
            }
        }
    }
}

@Composable
private fun SeekRow(
    positionMs: Long,
    durationMs: Long,
    canSeek: Boolean,
    onSeekBy: (Long) -> Unit
) {
    val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth(0.85f)
    ) {
        Text(formatTrackTime(positionMs), color = Color(0xFFCBD5E1), fontSize = 11.sp)
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .height(18.dp)
                .then(
                    if (canSeek) {
                        Modifier
                            .onFocusChanged { focused = it.isFocused }
                            .onKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                                when (event.key) {
                                    Key.DirectionLeft -> { onSeekBy(-10_000L); true }
                                    Key.DirectionRight -> { onSeekBy(10_000L); true }
                                    else -> false
                                }
                            }
                            .focusable()
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (focused) 6.dp else 4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .border(
                        width = if (focused) 1.dp else 0.dp,
                        color = if (focused) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(99.dp)
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(if (focused) 6.dp else 4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White)
            )
        }
        Text(formatTrackTime(durationMs), color = Color(0xFFCBD5E1), fontSize = 11.sp)
    }
    if (focused) {
        Text("◀ ▶ to seek 10 seconds", color = Color(0x99CBD5E1), fontSize = 10.sp)
    }
}
