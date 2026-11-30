package com.micinematic.launcher.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.media.ActiveMediaSnapshot
import com.micinematic.launcher.media.LocalAudioState
import kotlinx.coroutines.delay

/**
 * The one track the launcher shows as "now playing". Built only from a real media session
 * (another app) or from the launcher's own local-file player when the user started it.
 */
data class NowPlaying(
    val title: String,
    val artist: String,
    val album: String,
    val artwork: Bitmap?,
    val isPlaying: Boolean,
    val durationMs: Long,
    val canSeek: Boolean,
    val sourceLabel: String,
    val isLocal: Boolean,
    val upNextTitle: String,
    val upNextSubtitle: String,
    val upNextArtwork: Bitmap?
)

fun resolveNowPlaying(media: ActiveMediaSnapshot, local: LocalAudioState): NowPlaying? {
    val localTrack = local.currentTrack
    val localStarted = localTrack != null && (local.isPlaying || local.positionMs > 0L)
    val useLocal = localStarted && (local.isPlaying || !media.hasActiveSession)
    if (useLocal && localTrack != null) {
        val next = if (local.tracks.size > 1) local.tracks.getOrNull(local.currentIndex + 1) else null
        return NowPlaying(
            title = localTrack.title,
            artist = localTrack.artist,
            album = localTrack.album,
            artwork = null,
            isPlaying = local.isPlaying,
            durationMs = local.durationMs,
            canSeek = local.durationMs > 0L,
            sourceLabel = "Music on this TV",
            isLocal = true,
            upNextTitle = next?.title.orEmpty(),
            upNextSubtitle = next?.artist.orEmpty(),
            upNextArtwork = null
        )
    }
    if (media.hasActiveSession && media.title.isNotBlank()) {
        return NowPlaying(
            title = media.title,
            artist = media.artist,
            album = media.album,
            artwork = media.artwork,
            isPlaying = media.isPlaying,
            durationMs = media.durationMs,
            canSeek = media.canSeek,
            sourceLabel = media.sourceAppLabel,
            isLocal = false,
            upNextTitle = media.upNextTitle,
            upNextSubtitle = media.upNextSubtitle,
            upNextArtwork = media.upNextArtwork
        )
    }
    return null
}

/** Position that keeps moving while a track plays, re-read once a second. */
@Composable
fun rememberLivePositionMs(media: ActiveMediaSnapshot, local: LocalAudioState, nowPlaying: NowPlaying?): Long {
    var tick by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(nowPlaying?.isPlaying, nowPlaying?.title) {
        while (nowPlaying?.isPlaying == true) {
            tick = SystemClock.elapsedRealtime()
            delay(1000L)
        }
    }
    if (nowPlaying == null) return 0L
    return if (nowPlaying.isLocal) local.positionMs else media.livePositionMs(tick)
}

fun formatTrackTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    else "$m:${s.toString().padStart(2, '0')}"
}

/** Album art from the session, or a plain music-note tile when the app supplies none. */
@Composable
fun TrackArtwork(artwork: Bitmap?, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(listOf(Color(0xFF1E2638), Color(0xFF0B101B)))
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(corner))
    ) {
        if (artwork != null) {
            val img = remember(artwork) { artwork.asImageBitmap() }
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(size * 0.42f)
            )
        }
    }
}

private val glassShape = RoundedCornerShape(22.dp)

private fun Modifier.frostedGlass(focused: Boolean = false): Modifier = this
    .clip(glassShape)
    .background(
        Brush.linearGradient(
            listOf(
                Color(0xB3182133),
                Color(0xC70E1422),
                Color(0xD10A0F1A)
            )
        )
    )
    .border(
        width = if (focused) 2.dp else 1.dp,
        brush = if (focused) Brush.linearGradient(listOf(Color.White, Color(0xFF7DD3FC)))
        else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f))),
        shape = glassShape
    )

/**
 * Compact frosted-glass music card for the Home screen.
 * Shows the real track, or an honest permission / nothing-playing state.
 */
@Composable
fun HomeMusicCard(
    media: ActiveMediaSnapshot,
    local: LocalAudioState,
    modifier: Modifier = Modifier,
    onOpenPlayer: () -> Unit,
    onGrantAccess: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val nowPlaying = resolveNowPlaying(media, local)
    val positionMs = rememberLivePositionMs(media, local, nowPlaying)

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        if (nowPlaying == null) {
            HomeMusicEmptyCard(
                permissionGranted = media.permissionGranted,
                onGrantAccess = onGrantAccess,
                onOpenPlayer = onOpenPlayer
            )
            return@Column
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .frostedGlass()
                .padding(16.dp)
        ) {
            // Artwork + title row opens the full-screen player.
            var headFocused by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (headFocused) Color(0x33FFFFFF) else Color.Transparent)
                    .border(
                        width = if (headFocused) 2.dp else 0.dp,
                        color = if (headFocused) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .onFocusChanged { headFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onOpenPlayer)
                    .padding(4.dp)
            ) {
                TrackArtwork(artwork = nowPlaying.artwork, size = 64.dp, corner = 12.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = nowPlaying.title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (nowPlaying.artist.isNotBlank()) {
                        Text(
                            text = nowPlaying.artist,
                            color = Color(0xFFB6C2D9),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (nowPlaying.sourceLabel.isNotBlank()) {
                        Text(
                            text = if (nowPlaying.isPlaying) nowPlaying.sourceLabel else "${nowPlaying.sourceLabel} · Paused",
                            color = Color(0x99CBD5E1),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Progress appears only when the app reports a duration.
            if (nowPlaying.durationMs > 0L) {
                val progress = (positionMs.toFloat() / nowPlaying.durationMs.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxWidth().height(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(3.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White)
                        )
                        Box(modifier = Modifier.fillMaxWidth(progress.coerceAtLeast(0.02f))) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(formatTrackTime(positionMs), color = Color(0xFFB6C2D9), fontSize = 10.sp)
                        Text(formatTrackTime(nowPlaying.durationMs), color = Color(0xFFB6C2D9), fontSize = 10.sp)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth()
            ) {
                TvIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    sizeDp = 38.dp,
                    iconSizeDp = 22.dp,
                    containerColor = Color.Transparent,
                    onClick = onPrevious
                )
                TvIconButton(
                    icon = if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (nowPlaying.isPlaying) "Pause" else "Play",
                    sizeDp = 46.dp,
                    iconSizeDp = 26.dp,
                    containerColor = Color.White,
                    focusedContainerColor = Color(0xFF7DD3FC),
                    iconTint = Color(0xFF090D16),
                    focusedIconTint = Color(0xFF090D16),
                    onClick = onPlayPause
                )
                TvIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    sizeDp = 38.dp,
                    iconSizeDp = 22.dp,
                    containerColor = Color.Transparent,
                    onClick = onNext
                )
            }
        }

        // "Up Next" only when the playing app exposes its queue.
        if (nowPlaying.upNextTitle.isNotBlank()) {
            var upFocused by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .frostedGlass(upFocused)
                    .onFocusChanged { upFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onNext)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                TrackArtwork(artwork = nowPlaying.upNextArtwork, size = 40.dp, corner = 8.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Up Next", color = Color(0xFFCBD5E1), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = nowPlaying.upNextTitle,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (nowPlaying.upNextSubtitle.isNotBlank()) {
                        Text(
                            text = nowPlaying.upNextSubtitle,
                            color = Color(0xFFB6C2D9),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Skip to next",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeMusicEmptyCard(
    permissionGranted: Boolean,
    onGrantAccess: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlass(focused)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = if (permissionGranted) onOpenPlayer else onGrantAccess)
            .padding(14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (permissionGranted) Color(0x33FFFFFF) else Color(0x44F59E0B))
        ) {
            Icon(
                imageVector = if (permissionGranted) Icons.Rounded.MusicNote else Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = if (permissionGranted) Color.White else Color(0xFFFDE68A),
                modifier = Modifier.size(24.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (permissionGranted) "Nothing playing" else "Show what's playing",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (permissionGranted) "Start a song in YouTube Music, Spotify or another music app."
                else "Press OK to allow Notification Access, then come back.",
                color = Color(0xFFB6C2D9),
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
