package com.micinematic.launcher.ui

import android.media.AudioManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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

/**
 * Settings building blocks in the reference's style: grouped rows on a translucent card,
 * the focused row turns solid white with dark text; values sit on the right in grey with a
 * chevron; switches are iOS green.
 */

val RowFocusBg = Color(0xF5FFFFFF)
val RowFocusText = Color(0xFF111111)
val RowFocusSub = Color(0x99111111)
val RowText = Color.White
val RowSub = Color(0x8CFFFFFF)

/** Plays the TV's own click when "Interface Sounds" is on. */
val LocalUiSounds = compositionLocalOf { false }

@Composable
fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                header, color = RowSub, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 14.dp, bottom = 6.dp)
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x1FFFFFFF))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(16.dp))
                .padding(4.dp)
        ) { content() }
        if (footer != null) {
            Text(
                footer, color = RowSub, fontSize = 11.sp, lineHeight = 15.sp,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp)
            )
        }
    }
}

@Composable
fun SettingsIconBadge(icon: ImageVector, color: Color, size: Int = 26) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size.dp)
    ) {
        // Plain glyph in the row's colour: no background box (Phase 5).
        Icon(icon, null, tint = color, modifier = Modifier.size((size * 0.82f).dp))
    }
}

@Composable
private fun RowShell(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onKeyLeft: (() -> Unit)? = null,
    onKeyRight: (() -> Unit)? = null,
    content: @Composable RowScope.(focused: Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val sounds = LocalUiSounds.current
    val context = LocalContext.current
    val audio = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager }
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .onPreviewKeyEvent { ev ->
                if (!focused || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionLeft -> onKeyLeft?.let { it(); true } ?: false
                    Key.DirectionRight -> onKeyRight?.let { it(); true } ?: false
                    else -> false
                }
            }
            .onFocusChanged {
                if (it.isFocused && !focused && sounds) runCatching { audio.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_DOWN) }
                focused = it.isFocused
            }
            .clip(shape)
            .background(if (focused) RowFocusBg else Color.Transparent)
            .clickable(enabled = enabled) {
                if (sounds) runCatching { audio.playSoundEffect(AudioManager.FX_KEY_CLICK) }
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) { content(focused) }
}

@Composable
fun SettingsDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 50.dp, end = 12.dp).height(0.6.dp).background(Color(0x1AFFFFFF)))
}

/** Row that opens something: icon, title, optional value, chevron. */
@Composable
fun NavRow(
    title: String,
    value: String? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = Color(0xFF8E8E93),
    modifier: Modifier = Modifier,
    chevron: Boolean = true,
    titleColor: Color? = null,
    trailing: (@Composable (focused: Boolean) -> Unit)? = null,
    onClick: () -> Unit
) {
    RowShell(modifier = modifier, onClick = onClick) { focused ->
        if (icon != null) SettingsIconBadge(icon, iconColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (focused) RowFocusText else titleColor ?: RowText, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = if (focused) RowFocusSub else RowSub, fontSize = 11.sp, lineHeight = 14.sp)
        }
        trailing?.invoke(focused)
        if (value != null) Text(value, color = if (focused) RowFocusSub else RowSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 260.dp))
        if (chevron) Icon(Icons.Rounded.ChevronRight, null, tint = if (focused) RowFocusSub else RowSub, modifier = Modifier.size(18.dp))
    }
}

/** iOS switch row: OK toggles. */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = Color(0xFF8E8E93),
    modifier: Modifier = Modifier,
    onToggle: (Boolean) -> Unit
) {
    RowShell(modifier = modifier, onClick = { onToggle(!checked) }) { focused ->
        if (icon != null) SettingsIconBadge(icon, iconColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (focused) RowFocusText else RowText, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = if (focused) RowFocusSub else RowSub, fontSize = 11.sp, lineHeight = 14.sp)
        }
        IosSwitch(checked)
    }
}

@Composable
fun IosSwitch(checked: Boolean) {
    val knob by animateDpAsState(if (checked) 20.dp else 2.dp, tween(160), label = "switchKnob")
    Box(
        modifier = Modifier.size(width = 44.dp, height = 26.dp).clip(RoundedCornerShape(50))
            .background(if (checked) Color(0xFF34C759) else Color(0x5978788C))
    ) {
        Box(Modifier.padding(start = knob, top = 2.dp).size(22.dp).clip(CircleShape).background(Color.White))
    }
}

/** A setting with a list of values: ◀ ▶ (or OK) changes it. Shows "‹ value ›" while focused. */
@Composable
fun <T> ChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    current: T,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = Color(0xFF8E8E93),
    modifier: Modifier = Modifier,
    onChange: (T) -> Unit
) {
    val idx = options.indexOfFirst { it.first == current }.let { if (it < 0) 0 else it }
    fun step(d: Int) {
        if (options.isEmpty()) return
        val n = (idx + d).coerceIn(0, options.lastIndex)
        if (n != idx) onChange(options[n].first)
    }
    RowShell(
        modifier = modifier,
        onClick = { if (options.isNotEmpty()) onChange(options[(idx + 1) % options.size].first) },
        onKeyLeft = { step(-1) },
        onKeyRight = { step(1) }
    ) { focused ->
        if (icon != null) SettingsIconBadge(icon, iconColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (focused) RowFocusText else RowText, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = if (focused) RowFocusSub else RowSub, fontSize = 11.sp, lineHeight = 14.sp)
        }
        if (focused) Icon(Icons.Rounded.ChevronLeft, null, tint = if (idx > 0) RowFocusText else Color(0x33111111), modifier = Modifier.size(18.dp))
        Text(
            options.getOrNull(idx)?.second ?: "",
            color = if (focused) RowFocusText else RowSub, fontSize = 13.sp,
            fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal
        )
        Icon(Icons.Rounded.ChevronRight, null, tint = if (!focused) RowSub else if (idx < options.lastIndex) RowFocusText else Color(0x33111111), modifier = Modifier.size(18.dp))
    }
}

/** Row in a pick-one list: checkmark when selected. */
@Composable
fun CheckRow(
    title: String,
    selected: Boolean,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = Color(0xFF8E8E93),
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    RowShell(modifier = modifier, onClick = onClick) { focused ->
        if (icon != null) SettingsIconBadge(icon, iconColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (focused) RowFocusText else RowText, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = if (focused) RowFocusSub else RowSub, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) Icon(Icons.Rounded.Check, null, tint = if (focused) Color(0xFF0A84FF) else Color(0xFF34C759), modifier = Modifier.size(20.dp))
    }
}

/** Plain text row (information, not focusable). */
@Composable
fun InfoRow(title: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(title, color = RowText, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = RowSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
