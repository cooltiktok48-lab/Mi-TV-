package com.micinematic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.system.WeatherNow
import com.micinematic.launcher.system.fmtTemp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full weather card from the island's weather button (reference frame at 5:03): place, big
 * temperature, condition, high/low, hourly forecast, 5-day forecast with range bars, and tiles
 * for feels like, UV, sunrise, sunset, air quality, rain chance, humidity and wind. Real data
 * from Open-Meteo only; tiles hide when a value isn't available.
 */
@Composable
fun WeatherCard(
    weather: WeatherNow?,
    place: String,
    fahrenheit: Boolean,
    onChangePlace: () -> Unit,
    onRefresh: () -> Unit,
    onToggleUnit: () -> Unit,
    onClose: () -> Unit,
    active: Boolean = true
) {
    val scope = rememberCoroutineScope()
    val ok = remember { OkPressDetector(scope) }
    val req = remember { FocusRequester() }
    val buttons = if (place.isBlank()) listOf("PLACE") else listOf("PLACE", "UNIT", "REFRESH")
    var sel by remember { mutableIntStateOf(0) }
    // Takes the remote back after the city keyboard / list closes.
    LaunchedEffect(active) { if (active) repeat(5) { delay(40); if (runCatching { req.requestFocus() }.isSuccess) return@LaunchedEffect } }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Color(0x66000000))
            .focusRequester(req)
            .focusProperties { canFocus = active }
            .onKeyEvent { ev ->
                if (ok.handle(ev, onClick = {
                        when (buttons.getOrNull(sel)) { "PLACE" -> onChangePlace(); "UNIT" -> onToggleUnit(); "REFRESH" -> onRefresh() }
                    }, onLong = null)) return@onKeyEvent true
                if (ev.isBack()) { if (ev.isUp) onClose(); return@onKeyEvent true }
                when (ev.dpad()) {
                    Dpad.LEFT -> { if (ev.isDown) sel = (sel - 1).coerceAtLeast(0); true }
                    Dpad.RIGHT -> { if (ev.isDown) sel = (sel + 1).coerceAtMost(buttons.lastIndex); true }
                    Dpad.UP, Dpad.DOWN -> true
                    null -> false
                }
            }
            .focusable()
    ) {
        Column(
            modifier = Modifier.width(820.dp)
                .glassShadow(30.dp)
                .liquidGlass(RoundedCornerShape(30.dp), strong = true)
                .padding(22.dp)
        ) {
            if (weather == null) {
                Text("Weather", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (place.isBlank()) "Choose your city to see the weather. It comes from Open-Meteo, a free service; nothing is sent except the place."
                    else "Getting the weather for $place…",
                    color = Color(0xB3FFFFFF), fontSize = 14.sp
                )
            } else {
                val w = weather
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    // Left: now, hourly, 5-day.
                    Column(modifier = Modifier.weight(1.15f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text(w.place.ifBlank { place }, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(w.temp(fahrenheit), color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Light)
                            Text(w.summary, color = Color(0xE6FFFFFF), fontSize = 14.sp)
                            Text("H:${w.high(fahrenheit)}  L:${w.low(fahrenheit)}", color = Color(0xB3FFFFFF), fontSize = 13.sp)
                        }
                        if (w.hourly.isNotEmpty()) {
                            SectionTitle("HOURLY FORECAST")
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                w.hourly.take(7).forEach { h ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(h.hour, color = Color(0xCCFFFFFF), fontSize = 11.sp)
                                        Icon(weatherIcon(h.code, h.isDay), null, tint = Color.White, modifier = Modifier.padding(vertical = 4.dp).size(18.dp))
                                        Text(fmtTemp(h.tempC, fahrenheit), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        if (w.daily.isNotEmpty()) {
                            SectionTitle("${w.daily.size.coerceAtMost(6)}-DAY FORECAST")
                            val lo = w.daily.minOf { it.minC }
                            val hi = w.daily.maxOf { it.maxC }
                            w.daily.take(6).forEach { d ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(24.dp)) {
                                    Text(d.day, color = Color.White, fontSize = 13.sp, modifier = Modifier.width(54.dp))
                                    Icon(weatherIcon(d.code, true), null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(fmtTemp(d.minC, fahrenheit), color = Color(0x99FFFFFF), fontSize = 12.sp, modifier = Modifier.width(34.dp))
                                    RangeBar(((d.minC - lo) / (hi - lo).coerceAtLeast(1.0)).toFloat(), ((d.maxC - lo) / (hi - lo).coerceAtLeast(1.0)).toFloat(), Modifier.weight(1f))
                                    Text(fmtTemp(d.maxC, fahrenheit), color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp).width(34.dp))
                                }
                            }
                        }
                    }
                    // Right: detail tiles.
                    val tiles = buildList {
                        w.feelsC?.let { add(Triple("FEELS LIKE", fmtTemp(it, fahrenheit), if (it < w.tempC - 1) "Wind makes it feel cooler" else if (it > w.tempC + 1) "Humidity makes it feel warmer" else "Similar to the actual temperature")) }
                        w.uvMax?.takeIf { !it.isNaN() }?.let { add(Triple("UV INDEX", "${Math.round(it)}", uvWord(it))) }
                        add(Triple("SUNRISE", w.sunrise12(), "Sunset ${w.sunset12()}"))
                        add(Triple("SUNSET", w.sunset12(), "Sun goes down"))
                        w.aqi?.let { add(Triple("AIR QUALITY", "$it", aqiWord(it))) }
                        w.rainChance?.let { add(Triple("RAIN CHANCE", "$it%", "Today")) }
                        w.humidity?.let { add(Triple("HUMIDITY", "$it%", if (it > 70) "Humid" else if (it < 30) "Dry" else "Comfortable")) }
                        w.windKmh?.let { add(Triple("WIND", "${Math.round(it)} km/h", if (it < 6) "Calm" else if (it < 20) "Light breeze" else "Windy")) }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        tiles.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { (t, v, sub) -> DetailTile(t, v, sub, Modifier.weight(1f)) }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Text(
                    "Open-Meteo · Updated ${SimpleDateFormat("h:mm a", Locale.US).format(Date(w.fetchedAtMs))}",
                    color = Color(0x80FFFFFF), fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                buttons.forEachIndexed { i, b ->
                    val f = i == sel
                    val (icon, label) = when (b) {
                        "PLACE" -> Icons.Rounded.LocationOn to (if (place.isBlank()) "Choose City" else "Change City")
                        "UNIT" -> Icons.Rounded.Thermostat to (if (fahrenheit) "Show °C" else "Show °F")
                        else -> Icons.Rounded.Refresh to "Refresh"
                    }
                    CardButton(icon, label, f)
                }
                Spacer(Modifier.weight(1f))
                Text("Back closes", color = Color(0x66FFFFFF), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterVertically))
            }
        }
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, color = Color(0x99FFFFFF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
}

@Composable
private fun RangeBar(from: Float, to: Float, modifier: Modifier) {
    BoxWithConstraints(modifier.height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x33FFFFFF))) {
        val start = maxWidth * from.coerceIn(0f, 1f)
        val w = (maxWidth * (to - from).coerceIn(0.05f, 1f))
        Box(
            Modifier.offset(x = start).width(w).fillMaxHeight().clip(RoundedCornerShape(3.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF64D2FF), Color(0xFFFFD60A), Color(0xFFFF9F0A))))
        )
    }
}

@Composable
private fun DetailTile(title: String, value: String, sub: String, modifier: Modifier) {
    Column(
        modifier = modifier.height(76.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x26FFFFFF)).padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(title, color = Color(0x99FFFFFF), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(sub, color = Color(0xB3FFFFFF), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CardButton(icon: ImageVector, label: String, focused: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.height(34.dp).clip(RoundedCornerShape(50))
            .background(if (focused) Color.White else Color(0x29FFFFFF)).padding(horizontal = 14.dp)
    ) {
        val fg = if (focused) Color(0xFF111111) else Color.White
        Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun uvWord(uv: Double) = when { uv < 3 -> "Low"; uv < 6 -> "Moderate"; uv < 8 -> "High"; uv < 11 -> "Very high"; else -> "Extreme" }
private fun aqiWord(a: Int) = when { a <= 50 -> "Good"; a <= 100 -> "Moderate"; a <= 150 -> "Unhealthy for some"; a <= 200 -> "Unhealthy"; else -> "Very unhealthy" }
