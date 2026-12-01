package com.micinematic.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.media.ActiveMediaSnapshot

/**
 * Small glass mini-player for the side of Home. It shows only what a real media session
 * reports; with nothing playing it is not shown at all.
 */
@Composable
fun MiniPlayer(
    nowPlaying: NowPlaying?,
    media: ActiveMediaSnapshot,
    size: String,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenAccess: () -> Unit
) {
    val colors = LocalLauncherColors.current
    val width: Dp = when (size) { "LARGE" -> 300.dp; "MEDIUM" -> 250.dp; else -> 210.dp }
    val art: Dp = when (size) { "LARGE" -> 64.dp; "MEDIUM" -> 52.dp; else -> 40.dp }
    val shape = RoundedCornerShape(if (size == "SMALL") 18.dp else 22.dp)

    // Case 1: real track from a media session (or the TV's own music files).
    if (nowPlaying != null) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier
                .width(width)
                .liquidGlass(shape)
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusable(shape = RoundedCornerShape(12.dp), focusScale = 1.03f, onClick = onOpen)
                    .padding(2.dp)
            ) {
                TrackArtwork(artwork = nowPlaying.artwork, size = art, corner = 10.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        nowPlaying.title, color = colors.text, fontSize = if (size == "LARGE") 14.sp else 12.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (nowPlaying.artist.isNotBlank()) {
                        Text(
                            nowPlaying.artist, color = colors.subtext, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (size == "SMALL") {
                    Icon(
                        if (nowPlaying.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                        contentDescription = null, tint = colors.subtext, modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (size != "SMALL") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (size == "LARGE") MiniControl(Icons.Rounded.SkipPrevious, "Previous", onPrevious)
                    MiniControl(if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", onPlayPause)
                    MiniControl(Icons.Rounded.SkipNext, "Next", onNext)
                }
            }
        }
        return
    }

    // Case 2: Android won't give song details on this TV, but audio IS playing: honest status + controls.
    if (media.accessBlockedByLowRam && media.systemMusicActive) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier.liquidGlass(shape).padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
            Text("Music playing", color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            MiniControl(Icons.Rounded.Pause, "Play or pause", onPlayPause)
            MiniControl(Icons.Rounded.SkipNext, "Next", onNext)
        }
        return
    }

    // Case 3: access not allowed yet (and allowed on this TV): a small hint, OK opens the setting.
    if (!media.permissionGranted && !media.accessBlockedByLowRam) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier
                .liquidGlass(shape)
                .tvFocusable(shape = shape, onClick = onOpenAccess)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
            Text("Allow music access", color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
    // Otherwise (nothing playing): show nothing.
}

@Composable
private fun MiniControl(icon: ImageVector, description: String, onClick: () -> Unit) {
    val colors = LocalLauncherColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .tvFocusable(shape = CircleShape, focusScale = 1.15f, onClick = onClick)
    ) {
        Icon(icon, contentDescription = description, tint = colors.text, modifier = Modifier.size(18.dp))
    }
}
