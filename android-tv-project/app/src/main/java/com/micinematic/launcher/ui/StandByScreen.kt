package com.micinematic.launcher.ui

import android.media.MediaPlayer
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.micinematic.launcher.data.AerialVideo
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.system.WeatherNow
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/**
 * What shows when the TV is idle, on top of the wallpaper:
 * STANDBY: a large 12-hour clock (Digital, Big Digital or Analog) that drifts slightly every
 * minute so nothing burns in; AERIAL: one of Apple's aerial videos, the next one starts when it
 * ends; WALLPAPER: nothing (just the wallpaper, as before).
 */
@Composable
fun IdleOverlay(profile: LauncherProfileConfig, weather: WeatherNow?) {
    when (profile.idleMode) {
        "STANDBY" -> StandByClock(profile, weather)
        "AERIAL" -> AerialPlayer(profile)
        else -> Unit
    }
}

@Composable
private fun StandByClock(p: LauncherProfileConfig, weather: WeatherNow?) {
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Calendar.getInstance()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val minute = now.get(Calendar.MINUTE)
    val drift = remember(minute) { Offset(((minute * 37) % 41 - 20).toFloat(), ((minute * 23) % 31 - 15).toFloat()) }
    val color = Color(p.standbyColor)
    Box(
        modifier = Modifier.fillMaxSize().background(if (p.standbyOnWallpaper) Color(0x8C000000) else Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(drift.x.dp, drift.y.dp)
        ) {
            val h = now.get(Calendar.HOUR).let { if (it == 0) 12 else it }
            val m = minute.toString().padStart(2, '0')
            val ampm = if (now.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"
            val shadow = TextStyle(shadow = Shadow(Color(0x99000000), Offset(0f, 2f), 18f))
            when (p.standbyStyle) {
                "ANALOG" -> AnalogClock(now, color)
                "BIG" -> Row(verticalAlignment = Alignment.Bottom) {
                    Text("$h:$m", color = color, fontSize = 190.sp, fontWeight = FontWeight.Bold, style = shadow)
                    Text(ampm, color = color.copy(alpha = 0.7f), fontSize = 40.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 40.dp, start = 8.dp))
                }
                else -> Row(verticalAlignment = Alignment.Bottom) {
                    Text("$h:$m", color = color, fontSize = 120.sp, fontWeight = FontWeight.Light, style = shadow)
                    Text(ampm, color = color.copy(alpha = 0.7f), fontSize = 30.sp, modifier = Modifier.padding(bottom = 26.dp, start = 8.dp))
                }
            }
            if (p.standbyShowWeather && weather != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(weatherIcon(weather.code, weather.isDay), null, tint = color.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
                    Text(
                        "${weather.temp(p.weatherFahrenheit)}  ${weather.summary}",
                        color = color.copy(alpha = 0.85f), fontSize = 22.sp, style = shadow
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalogClock(now: Calendar, color: Color) {
    val h = now.get(Calendar.HOUR) + now.get(Calendar.MINUTE) / 60f
    val m = now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f
    val s = now.get(Calendar.SECOND).toFloat()
    Canvas(Modifier.size(300.dp)) {
        val r = size.minDimension / 2f
        val c = center
        drawCircle(Color(0x33000000), r)
        drawCircle(color.copy(alpha = 0.6f), r, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0 - 90.0)
            val o = Offset(c.x + (r * 0.86f) * cos(a).toFloat(), c.y + (r * 0.86f) * sin(a).toFloat())
            val i2 = Offset(c.x + (r * 0.94f) * cos(a).toFloat(), c.y + (r * 0.94f) * sin(a).toFloat())
            drawLine(color, o, i2, 4.dp.toPx(), StrokeCap.Round)
        }
        fun hand(turns: Float, len: Float, w: Float, col: Color) {
            val a = Math.toRadians(turns * 360.0 - 90.0)
            drawLine(col, c, Offset(c.x + len * cos(a).toFloat(), c.y + len * sin(a).toFloat()), w, StrokeCap.Round)
        }
        hand(h / 12f, r * 0.5f, 9.dp.toPx(), color)
        hand(m / 60f, r * 0.75f, 6.dp.toPx(), color)
        hand(s / 60f, r * 0.82f, 2.dp.toPx(), Color(0xFFFF9F0A))
        drawCircle(color, 7.dp.toPx(), c)
    }
}

@Composable
private fun AerialPlayer(p: LauncherProfileConfig) {
    var video by remember { mutableStateOf(AerialVideo.pick(p.aerialCategory)) }
    var playing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var showName by remember { mutableStateOf(false) }
    LaunchedEffect(video, playing) {
        if (playing && p.aerialShowPlace) { showName = true; delay(8000); showName = false }
    }
    if (failed) return
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setOnPreparedListener { mp: MediaPlayer ->
                        mp.setVolume(0f, 0f)
                        mp.isLooping = false
                        playing = true
                        start()
                    }
                    setOnCompletionListener { video = AerialVideo.pick(p.aerialCategory, exclude = video.url) }
                    setOnErrorListener { _, _, _ -> failed = true; true }
                    setVideoPath(video.url)
                }
            },
            update = { v ->
                if (v.tag != video.url) {
                    if (v.tag != null) { playing = false; v.setVideoPath(video.url) }
                    v.tag = video.url
                }
            },
            onRelease = { v -> runCatching { v.stopPlayback() } },
            modifier = Modifier.fillMaxSize()
        )
        AnimatedVisibility(
            visible = showName,
            enter = fadeIn(tween(800)), exit = fadeOut(tween(800)),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 55.dp, bottom = 44.dp)
        ) {
            Text(
                video.place, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                style = TextStyle(shadow = Shadow(Color(0xB3000000), Offset(0f, 2f), 12f))
            )
        }
    }
}
