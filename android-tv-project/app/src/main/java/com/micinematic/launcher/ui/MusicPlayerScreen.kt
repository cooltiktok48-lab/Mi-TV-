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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

/**
 * Full-Screen Golden/Yellow Atmospheric Glass Music Player
 * (Exact visual match to Photo 1: `Screenshot_2026-11-30-04-28-41-49...jpg`).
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
    var liked by remember { mutableStateOf(true) }
    var shuffleOn by remember { mutableStateOf(false) }
    var repeatOn by remember { mutableStateOf(false) }
    var showQueueStrip by remember { mutableStateOf(false) }
    var noticeBanner by remember { mutableStateOf<String?>(null) }

    val goldAccent = Color(0xFFEAB308)
    val warmBronze = Color(0xFF8C6927)

    LaunchedEffect(Unit) {
        mediaBridge.startObserving()
        maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    LaunchedEffect(localAudioState.isPlaying) {
        while (localAudioState.isPlaying) {
            localAudioPlayer.pollPosition()
            delay(500L)
        }
    }

    val usingExternalSession = mediaState.hasActiveSession
    val title = when {
        usingExternalSession && mediaState.title.isNotBlank() -> mediaState.title
        localAudioState.currentTrack != null -> localAudioState.currentTrack!!.title
        else -> "Seven Words"
    }
    val artist = when {
        usingExternalSession && mediaState.artist.isNotBlank() -> mediaState.artist
        localAudioState.currentTrack != null -> localAudioState.currentTrack!!.artist
        else -> "James Lewis Robert"
    }
    val album = when {
        usingExternalSession && mediaState.album.isNotBlank() -> mediaState.album
        localAudioState.currentTrack != null -> localAudioState.currentTrack!!.album
        else -> "Seven Words"
    }
    val sourceBadge = when {
        usingExternalSession -> mediaState.sourcePackage?.substringAfterLast('.')?.replaceFirstChar { it.uppercase() } ?: "Spotify"
        localAudioState.currentTrack != null -> "Local TV"
        else -> "Spotify"
    }
    val isPlaying = if (usingExternalSession) mediaState.isPlaying else localAudioState.isPlaying
    val posMs = if (usingExternalSession && mediaState.durationMs > 0L) mediaState.positionMs
    else if (localAudioState.durationMs > 0L) localAudioState.positionMs
    else 41_000L
    val durMs = if (usingExternalSession && mediaState.durationMs > 0L) mediaState.durationMs
    else if (localAudioState.durationMs > 0L) localAudioState.durationMs
    else 172_000L
    val progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0.24f
    val volumeFraction = (currentVolume.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    val volumePct = (volumeFraction * 100).toInt()

    fun adjustVolume(deltaSteps: Int) {
        val next = (currentVolume + deltaSteps).coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A140B))
    ) {
        // Warm Golden-Yellow Atmospheric Blurred Backdrop (Photo 1)
        if (usingExternalSession && mediaState.artwork != null) {
            Image(
                bitmap = mediaState.artwork.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(52.dp)
            )
        } else {
            AsyncImage(
                model = "file:///android_asset/wallpapers/album_golden_bloom.jpg",
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(48.dp)
            )
        }

        // Rich Golden-Amber Multi-Layer Gradient Scrim (Photo 1 exact palette)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xB89A7432),
                            Color(0xCC58411A),
                            Color(0xEB1C150A)
                        )
                    )
                )
        )

        // LEFT VERTICAL FLOATING GLASS SIDEBAR PILL STRIP (Photo 1)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
        ) {
            // Top "Playing" Mini Album Capsule
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .width(56.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x45EAB308))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(vertical = 10.dp, horizontal = 6.dp)
            ) {
                Text(
                    text = "Playing",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                ) {
                    if (usingExternalSession && mediaState.artwork != null) {
                        Image(
                            bitmap = mediaState.artwork.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = "file:///android_asset/wallpapers/album_golden_bloom.jpg",
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // 4 Vertical Rounded-Square Glass Icon Buttons (Photo 1)
            TvIconButton(
                icon = Icons.Rounded.GridView,
                contentDescription = "All Apps",
                sizeDp = 52.dp,
                iconSizeDp = 20.dp,
                shape = RoundedCornerShape(16.dp),
                containerColor = Color(0x33FFFFFF),
                focusedContainerColor = goldAccent
            ) {
                onClose()
                onOpenAllApps()
            }
            TvIconButton(
                icon = Icons.Rounded.QueueMusic,
                contentDescription = "Toggle Queue",
                sizeDp = 52.dp,
                iconSizeDp = 20.dp,
                shape = RoundedCornerShape(16.dp),
                containerColor = Color(0x33FFFFFF),
                focusedContainerColor = goldAccent,
                selected = showQueueStrip
            ) {
                showQueueStrip = !showQueueStrip
            }
            TvIconButton(
                icon = Icons.Rounded.LibraryMusic,
                contentDescription = "Scan Local Audio",
                sizeDp = 52.dp,
                iconSizeDp = 20.dp,
                shape = RoundedCornerShape(16.dp),
                containerColor = Color(0x33FFFFFF),
                focusedContainerColor = goldAccent
            ) {
                if (!hasAudioPermission) onRequestAudioPermission() else onScanLocalAudio()
                showQueueStrip = true
            }
            TvIconButton(
                icon = Icons.Rounded.NotificationsActive,
                contentDescription = "Notification Access for Music",
                sizeDp = 52.dp,
                iconSizeDp = 20.dp,
                shape = RoundedCornerShape(16.dp),
                containerColor = if (mediaState.permissionGranted) Color(0x33FFFFFF) else Color(0x55F59E0B),
                focusedContainerColor = goldAccent
            ) {
                mediaBridge.openNotificationAccessSettings()
                    .onSuccess { hint -> noticeBanner = hint }
                    .onFailure { err -> noticeBanner = err.message }
            }
        }

        // TOP-RIGHT CIRCULAR DARK-GLASS HOME BUTTON (Photo 1)
        TvIconButton(
            icon = Icons.Rounded.Home,
            contentDescription = "Back to Home",
            sizeDp = 42.dp,
            iconSizeDp = 20.dp,
            containerColor = Color(0x55000000),
            focusedContainerColor = goldAccent,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 24.dp, end = 28.dp),
            onClick = onClose
        )

        // RIGHT-EDGE FLOATING SHUFFLE/QUEUE PILL (Photo 1)
        TvIconButton(
            icon = Icons.Rounded.RepeatOne,
            contentDescription = "Refresh Session",
            sizeDp = 36.dp,
            iconSizeDp = 16.dp,
            shape = RoundedCornerShape(12.dp),
            containerColor = Color(0x44000000),
            focusedContainerColor = goldAccent,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 20.dp)
        ) {
            mediaBridge.startObserving()
        }

        // CENTER STAGE: ALBUM ARTWORK + SONG INFO + 4 CIRCULAR ACTION ICONS (Photo 1)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(48.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = 96.dp, end = 64.dp, bottom = 84.dp)
        ) {
            // Album Cover with Source Pill & Stacked Card Left Shadow (Photo 1)
            Box(contentAlignment = Alignment.CenterStart) {
                // Source pill ("Spotify") at top-left
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-44).dp, y = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x991E2418))
                        .border(1.dp, Color(0x5510B981), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = sourceBadge,
                        color = Color(0xFF4ADE80),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Stacked left backing card shadow
                Box(
                    modifier = Modifier
                        .offset(x = (-14).dp)
                        .size(width = 236.dp, height = 228.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0x44000000))
                )

                // Main Square Rounded Album Cover
                Box(
                    modifier = Modifier
                        .size(264.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF281F10))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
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
                            model = "file:///android_asset/wallpapers/album_golden_bloom.jpg",
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Right-Center Song Title, Artist · Album, and 4 Circular Action Icons (Photo 1)
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (album.isNotBlank()) "$artist · $album" else artist,
                    color = Color(0xFFD6C7B2),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                // 4 Circular Dark-Glass Action Icons (Heart, Playlist, Folder, Notification Access)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvIconButton(
                        icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite Track",
                        sizeDp = 36.dp,
                        iconSizeDp = 17.dp,
                        containerColor = Color(0x4D000000),
                        focusedContainerColor = goldAccent,
                        iconTint = if (liked) goldAccent else Color.White
                    ) { liked = !liked }

                    TvIconButton(
                        icon = Icons.Rounded.PlaylistPlay,
                        contentDescription = "Show Queue",
                        sizeDp = 36.dp,
                        iconSizeDp = 18.dp,
                        containerColor = Color(0x4D000000),
                        focusedContainerColor = goldAccent,
                        selected = showQueueStrip
                    ) { showQueueStrip = !showQueueStrip }

                    TvIconButton(
                        icon = Icons.Rounded.FolderOpen,
                        contentDescription = "Scan Local Audio",
                        sizeDp = 36.dp,
                        iconSizeDp = 17.dp,
                        containerColor = Color(0x4D000000),
                        focusedContainerColor = goldAccent
                    ) {
                        if (!hasAudioPermission) onRequestAudioPermission() else onScanLocalAudio()
                    }

                    TvIconButton(
                        icon = Icons.Rounded.NotificationsActive,
                        contentDescription = "Grant Notification Access",
                        sizeDp = 36.dp,
                        iconSizeDp = 17.dp,
                        containerColor = if (mediaState.permissionGranted) Color(0x4D000000) else Color(0x88D97706),
                        focusedContainerColor = goldAccent,
                        iconTint = if (mediaState.permissionGranted) Color(0xFF4ADE80) else Color.White
                    ) {
                        mediaBridge.openNotificationAccessSettings()
                            .onSuccess { hint -> noticeBanner = hint }
                            .onFailure { err -> noticeBanner = err.message }
                    }
                }

                if (!mediaState.permissionGranted) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TvGlassButton(
                        label = "🔔 Grant Notification Access for Live Song Sync",
                        selected = true,
                        accentColor = warmBronze
                    ) {
                        mediaBridge.openNotificationAccessSettings()
                            .onSuccess { hint -> noticeBanner = hint }
                            .onFailure { err -> noticeBanner = err.message }
                    }
                }

                noticeBanner?.let { msg ->
                    Text(
                        text = msg,
                        color = Color(0xFFFDE68A),
                        fontSize = 11.sp,
                        maxLines = 2
                    )
                }
            }
        }

        // BOTTOM TRANSPORT & GOLDEN SEEK + VOLUME SECTION (Exact match to Photo 1)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 140.dp, vertical = 22.dp)
        ) {
            if (showQueueStrip && localAudioState.tracks.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(localAudioState.tracks.take(20)) { idx, track ->
                        TvGlassButton(
                            label = "${track.title} · ${track.artist}",
                            selected = !usingExternalSession && idx == localAudioState.currentIndex,
                            accentColor = warmBronze
                        ) {
                            localAudioPlayer.playTrackAt(idx)
                        }
                    }
                }
            }

            // 1. Golden Seek Bar Row (0:41  [━━━━━────────]  2:52)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(0.78f)
            ) {
                Text(
                    text = formatMs(posMs),
                    color = Color(0xFFD6C7B2),
                    fontSize = 11.sp
                )
                var seekFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (seekFocused) 7.dp else 4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .onFocusChanged { seekFocused = it.isFocused }
                        .focusable()
                        .clickable {
                            if (usingExternalSession && mediaState.canSeek) {
                                mediaBridge.seekTo((posMs + 15_000L).coerceAtMost(durMs))
                            } else {
                                localAudioPlayer.seekBy(15_000L)
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFFD97706), Color(0xFFFACC15))
                                )
                            )
                    )
                }
                Text(
                    text = formatMs(durMs),
                    color = Color(0xFFD6C7B2),
                    fontSize = 11.sp
                )
            }

            // 2. 5 Centered Circular Frosted-Glass Transport Buttons (Shuffle, Prev, Hero Play/Pause, Next, Repeat)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvIconButton(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    sizeDp = 38.dp,
                    iconSizeDp = 17.dp,
                    containerColor = Color(0x2EFFFFFF),
                    focusedContainerColor = goldAccent,
                    selected = shuffleOn
                ) { shuffleOn = !shuffleOn }

                TvIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous Track",
                    sizeDp = 46.dp,
                    iconSizeDp = 22.dp,
                    containerColor = Color(0x38FFFFFF),
                    focusedContainerColor = goldAccent
                ) {
                    if (usingExternalSession || localAudioState.tracks.isEmpty()) mediaBridge.skipPrevious()
                    else localAudioPlayer.skipPrevious()
                }

                // Large Hero Circular Play/Pause Button (66.dp warm golden glass circle from Photo 1)
                TvIconButton(
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    sizeDp = 66.dp,
                    iconSizeDp = 30.dp,
                    containerColor = Color(0x59A17C38),
                    focusedContainerColor = goldAccent
                ) {
                    if (usingExternalSession || localAudioState.tracks.isEmpty()) mediaBridge.togglePlayPause()
                    else localAudioPlayer.togglePlayPause()
                }

                TvIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next Track",
                    sizeDp = 46.dp,
                    iconSizeDp = 22.dp,
                    containerColor = Color(0x38FFFFFF),
                    focusedContainerColor = goldAccent
                ) {
                    if (usingExternalSession || localAudioState.tracks.isEmpty()) mediaBridge.skipNext()
                    else localAudioPlayer.skipNext()
                }

                TvIconButton(
                    icon = Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    sizeDp = 38.dp,
                    iconSizeDp = 17.dp,
                    containerColor = Color(0x2EFFFFFF),
                    focusedContainerColor = goldAccent,
                    selected = repeatOn
                ) { repeatOn = !repeatOn }
            }

            // 3. Bottom Golden Volume Slider Bar (55%  [━━━━━━●─────]  🔊)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(0.58f)
            ) {
                Text(
                    text = "$volumePct%",
                    color = Color(0xFFD6C7B2),
                    fontSize = 11.sp
                )
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clickable {
                            val nextStep = if (volumePct >= 90) -3 else 2
                            adjustVolume(nextStep)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(volumeFraction)
                            .height(3.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(goldAccent)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(volumeFraction.coerceAtLeast(0.03f))
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFDE047))
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                    }
                }
                TvIconButton(
                    icon = Icons.Rounded.VolumeUp,
                    contentDescription = "Adjust Volume",
                    sizeDp = 36.dp,
                    iconSizeDp = 17.dp,
                    containerColor = Color(0x33FFFFFF),
                    focusedContainerColor = goldAccent
                ) {
                    val nextStep = if (volumePct >= 90) -4 else 2
                    adjustVolume(nextStep)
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
