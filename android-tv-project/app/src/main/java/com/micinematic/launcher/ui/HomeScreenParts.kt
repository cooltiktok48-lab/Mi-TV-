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
    val isLocal: Boolean
)

fun resolveNowPlaying(media: ActiveMediaSnapshot, local: LocalAudioState): NowPlaying? {
    val localTrack = local.currentTrack
    val localStarted = localTrack != null && (local.isPlaying || local.positionMs > 0L)
    val useLocal = localStarted && (local.isPlaying || !media.hasActiveSession)
    if (useLocal && localTrack != null) {
        return NowPlaying(
            title = localTrack.title,
            artist = localTrack.artist,
            album = localTrack.album,
            artwork = null,
            isPlaying = local.isPlaying,
            durationMs = local.durationMs,
            canSeek = local.durationMs > 0L,
            sourceLabel = "Music on this TV",
            isLocal = true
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
            isLocal = false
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

