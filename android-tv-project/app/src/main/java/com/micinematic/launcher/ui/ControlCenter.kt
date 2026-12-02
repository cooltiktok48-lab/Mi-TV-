package com.micinematic.launcher.ui

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.system.QuickSettingsBridge
import com.micinematic.launcher.system.RadioBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Control Center like the reference: a narrow glass column at the top right over a dimmed
 * Home. Wi-Fi and Bluetooth tiles really switch the radios where Android allows it (Android 9);
 * where it doesn't, OK opens the TV's own screen and says why.
 */
@Composable
fun ControlCenterPanel(
    profile: LauncherProfileConfig,
    time: String,
    quickSettings: QuickSettingsBridge,
    radio: RadioBridge,
    onOpenLauncherSettings: () -> Unit,
    onOpenWifiPage: () -> Unit,
    onOpenBluetoothPage: () -> Unit,
    onNextWallpaper: () -> Unit,
    onOpenRecents: () -> Unit,
    onStartStandby: () -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var wifiOn by remember { mutableStateOf(radio.isWifiOn()) }
    var ssid by remember { mutableStateOf(radio.connectedSsid()) }
    var btOn by remember { mutableStateOf(radio.isBtOn()) }
    var btDevice by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        while (true) {
            wifiOn = radio.isWifiOn(); ssid = radio.connectedSsid()
            btOn = radio.isBtOn()
            btDevice = withContext(Dispatchers.IO) { radio.connectedDeviceName() }
            vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(1500)
        }
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { first.requestFocus() } }

    fun go(r: Result<Unit>) { r.onFailure { onMessage(it.message ?: "Not available on this TV") } }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .width(300.dp)
            .glassShadow(30.dp)
            .liquidGlass(RoundedCornerShape(30.dp), strong = true)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(40.dp).padding(start = 8.dp)) {
            Text(time, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).tvFocusable(shape = CircleShape, onClick = onOpenLauncherSettings)
                    .clip(CircleShape).background(Color(0xF2FFFFFF))
            ) { Icon(Icons.Rounded.Settings, "Settings", tint = Color(0xFF111111), modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(8.dp))
            Avatar(profile, 34.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillTile(
                icon = if (wifiOn) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                title = "Wi-Fi",
                subtitle = if (!wifiOn) "Off" else ssid ?: "On",
                active = wifiOn,
                modifier = Modifier.weight(1f).focusRequester(first),
                onLongClick = onOpenWifiPage
            ) {
                if (!radio.hasWifi) { onMessage("This TV has no Wi-Fi"); return@PillTile }
                if (radio.setWifiOn(!wifiOn)) {
                    onMessage(if (wifiOn) "Turning Wi-Fi off…" else "Turning Wi-Fi on…")
                    scope.launch { delay(700); tick++ }
                } else {
                    onMessage("Android 10 doesn't let apps switch Wi-Fi. Opening Wi-Fi settings…")
                    go(quickSettings.openWifiSettings())
                }
            }
            PillTile(
                icon = if (btOn) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                title = "Bluetooth",
                subtitle = if (!btOn) "Off" else btDevice ?: "On",
                active = btOn,
                modifier = Modifier.weight(1f),
                onLongClick = onOpenBluetoothPage
            ) {
                if (!radio.hasBluetooth) { onMessage("This TV has no Bluetooth"); return@PillTile }
                if (radio.setBtOn(!btOn)) {
                    onMessage(if (btOn) "Turning Bluetooth off…" else "Turning Bluetooth on…")
                    scope.launch { delay(900); tick++ }
                } else {
                    onMessage("This TV didn't allow it. Opening Bluetooth settings…")
                    go(quickSettings.openBluetoothSettings())
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SquareTile(Icons.Rounded.Tv, "TV Settings", Modifier.weight(1f)) { go(quickSettings.openAndroidSystemSettings()) }
            SquareTile(Icons.Rounded.ViewCarousel, "Recents", Modifier.weight(1f), onClick = onOpenRecents)
            SquareTile(Icons.Rounded.Bedtime, "StandBy", Modifier.weight(1f), onClick = onStartStandby)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SquareTile(Icons.Rounded.Wallpaper, "Next Wallpaper", Modifier.weight(1f), onClick = onNextWallpaper)
            SquareTile(Icons.Rounded.CleaningServices, "Clean Up", Modifier.weight(1f)) {
                scope.launch {
                    val freed = withContext(Dispatchers.IO) { radio.cleanMemory() }
                    onMessage(if (freed > 8L * 1024 * 1024) "Freed ${RadioBridge.mb(freed)} of memory" else "Memory is already tidy")
                }
            }
            val muted = vol == 0
            SquareTile(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, if (muted) "Unmute" else "Mute", Modifier.weight(1f)) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (muted) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE, 0)
                vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
        }
        VolumeSlider(vol, maxVol) { delta ->
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (delta > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
            vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        }
        Text(
            "OK switches · hold OK for more",
            color = Color(0x73FFFFFF), fontSize = 10.sp, modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PillTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    val fg = if (focused) Color(0xFF111111) else Color.White
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(54.dp)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { ev ->
                if (focused && onLongClick != null && ev.type == KeyEventType.KeyUp && ev.key == Key.Menu) { onLongClick(); true } else false
            }
            .clip(shape)
            .background(
                if (focused) Brush.verticalGradient(listOf(Color.White, Color.White))
                else Brush.verticalGradient(listOf(Color(0x5A121218), Color(0x47121218)))
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 8.dp, end = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(38.dp).clip(CircleShape)
                .background(if (active) Color(0xFF0A84FF) else if (focused) Color(0x1F000000) else Color(0x33FFFFFF))
        ) { Icon(icon, null, tint = if (active) Color.White else fg, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = if (focused) Color(0x99111111) else Color(0x99FFFFFF), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SquareTile(icon: ImageVector, title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    val fg = if (focused) Color(0xFF111111) else Color.White
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(76.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(
                if (focused) Brush.verticalGradient(listOf(Color.White, Color.White))
                else Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x1CFFFFFF)))
            )
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(7.dp))
        Text(title, color = fg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun VolumeSlider(vol: Int, maxVol: Int, onStep: (Int) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { ev ->
                if (!focused || ev.type != KeyEventType.KeyDown) false
                else when (ev.key) {
                    Key.DirectionLeft -> { onStep(-1); true }
                    Key.DirectionRight -> { onStep(1); true }
                    else -> false
                }
            }
            .clip(shape)
            .background(if (focused) Color.White else Color(0x33FFFFFF))
            .clickable(onClick = { onStep(1) })
            .padding(horizontal = 14.dp)
    ) {
        val fg = if (focused) Color(0xFF111111) else Color.White
        Icon(Icons.Rounded.VolumeDown, null, tint = fg, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (focused) Color(0x33111111) else Color(0x4DFFFFFF))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((vol.toFloat() / maxVol).coerceIn(0f, 1f)).clip(RoundedCornerShape(3.dp)).background(fg))
        }
        Text("$vol", color = fg, fontSize = 11.sp)
    }
}
