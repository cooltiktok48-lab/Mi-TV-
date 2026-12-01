package com.micinematic.launcher.ui

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.system.QuickSettingsBridge
import kotlinx.coroutines.delay

/**
 * Glass control-center panel that slides in from the right. Every tile does something real:
 * Wi-Fi / Bluetooth open the TV's own screens (a launcher can't toggle them on Android 9/10).
 */
@Composable
fun ControlCenterPanel(
    time: String,
    quickSettings: QuickSettingsBridge,
    onOpenLauncherSettings: () -> Unit,
    onOpenWallpapers: () -> Unit,
    onNextWallpaper: () -> Unit,
    onOpenRecents: () -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)
    val colors = LocalLauncherColors.current
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var wifi by remember { mutableStateOf(quickSettings.wifiStatus()) }
    var bt by remember { mutableStateOf(quickSettings.bluetoothStatus()) }
    LaunchedEffect(Unit) {
        while (true) {
            wifi = quickSettings.wifiStatus(); bt = quickSettings.bluetoothStatus()
            vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(2000)
        }
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { first.requestFocus() } }

    fun go(r: Result<Unit>) { r.onFailure { onMessage(it.message ?: "Not available on this TV") } }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxHeight()
            .width(330.dp)
            .liquidGlass(RoundedCornerShape(30.dp), strong = true)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(time, color = colors.text, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).tvFocusable(shape = CircleShape, onClick = onClose)
            ) { Icon(Icons.Rounded.Close, "Close", tint = colors.text, modifier = Modifier.size(18.dp)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CcTile(Icons.Rounded.Wifi, "Wi-Fi", wifi, Color(0xFF0A84FF), Modifier.weight(1f).focusRequester(first)) {
                go(quickSettings.openWifiSettings())
            }
            CcTile(Icons.Rounded.Bluetooth, "Bluetooth", bt, Color(0xFF0A84FF), Modifier.weight(1f)) {
                go(quickSettings.openBluetoothSettings())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CcTile(Icons.Rounded.Settings, "Settings", "Launcher", Color(0xFF8E8E93), Modifier.weight(1f), onClick = onOpenLauncherSettings)
            CcTile(Icons.Rounded.Tv, "TV Settings", "Opens TV settings", Color(0xFF636366), Modifier.weight(1f)) {
                go(quickSettings.openAndroidSystemSettings())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CcTile(Icons.Rounded.Wallpaper, "Wallpaper", "Next", Color(0xFFFF9F0A), Modifier.weight(1f), onClick = onNextWallpaper)
            CcTile(Icons.Rounded.Collections, "Wallpapers", "Choose", Color(0xFFFF375F), Modifier.weight(1f), onClick = onOpenWallpapers)
        }
        CcTile(Icons.Rounded.ViewCarousel, "Recent Apps", "Switch or close apps", Color(0xFF30D158), Modifier.fillMaxWidth(), onClick = onOpenRecents)
        // Volume: real STREAM_MUSIC volume.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.glassTint).padding(10.dp)
        ) {
            RoundCc(Icons.Rounded.VolumeDown, "Volume down") {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
            Box(modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(colors.divider)) {
                Box(
                    modifier = Modifier.fillMaxHeight().fillMaxWidth((vol.toFloat() / maxVol).coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(4.dp)).background(colors.text)
                )
            }
            RoundCc(Icons.Rounded.VolumeUp, "Volume up") {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
        }
    }
}

@Composable
private fun CcTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalLauncherColors.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .tvFocusable(shape = shape, onClick = onClick)
            .clip(shape)
            .background(colors.glassTint)
            .padding(10.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(CircleShape).background(iconBg)) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Column {
            Text(title, color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.subtext, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RoundCc(icon: ImageVector, description: String, onClick: () -> Unit) {
    val colors = LocalLauncherColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(34.dp).tvFocusable(shape = CircleShape, onClick = onClick)
    ) { Icon(icon, description, tint = colors.text, modifier = Modifier.size(20.dp)) }
}
