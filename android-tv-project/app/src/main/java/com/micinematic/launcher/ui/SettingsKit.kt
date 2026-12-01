package com.micinematic.launcher.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** iOS Settings building blocks, sized for a TV and driven by the D-pad. */

@Composable
fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalLauncherColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                header.uppercase(), color = colors.subtext, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(18.dp), outline = 0.dp, strong = true)
        ) { content() }
        if (footer != null) {
            Text(
                footer, color = colors.subtext, fontSize = 11.sp, lineHeight = 15.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
            )
        }
    }
}

@Composable
fun SettingsIconBadge(icon: ImageVector, color: Color, size: Int = 26) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.26f).dp)).background(color)
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size((size * 0.62f).dp)) }
}

@Composable
private fun RowShell(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onKeyLeft: (() -> Unit)? = null,
    onKeyRight: (() -> Unit)? = null,
    content: @Composable RowScope.(focused: Boolean) -> Unit
) {
    val colors = LocalLauncherColors.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .onPreviewKeyEvent { ev ->
                if (!focused || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionLeft -> onKeyLeft?.let { it(); true } ?: false
                    Key.DirectionRight -> onKeyRight?.let { it(); true } ?: false
                    else -> false
                }
            }
            .onFocusChanged { focused = it.isFocused }
            .tvFocusable(shape = shape, focusScale = 1.0f, ring = true, onClick = onClick)
            .clip(shape)
            .background(if (focused) colors.rowFocus else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) { content(focused) }
}

@Composable
fun SettingsDivider() {
    val colors = LocalLauncherColors.current
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.6.dp).background(colors.divider))
}

/** Row that opens something: title, optional value, chevron. */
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
    onClick: () -> Unit
) {
    val colors = LocalLauncherColors.current
    RowShell(modifier = modifier, onClick = onClick) {
        if (icon != null) SettingsIconBadge(icon, iconColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = titleColor ?: colors.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = colors.subtext, fontSize = 11.sp, lineHeight = 14.sp)
        }
        if (value != null) Text(value, color = colors.subtext, fontSize = 14.sp, maxLines = 1)
        if (chevron) Icon(Icons.Rounded.ChevronRight, null, tint = colors.subtext, modifier = Modifier.size(18.dp))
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
    val colors = LocalLauncherColors.current
    RowShell(modifier = modifier, onClick = { onToggle(!checked) }) {
        if (icon != null) SettingsIconBadge(icon, iconColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.text, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = colors.subtext, fontSize = 11.sp, lineHeight = 14.sp)
        }
        IosSwitch(checked)
    }
}

@Composable
fun IosSwitch(checked: Boolean) {
    val knob by animateDpAsState(if (checked) 20.dp else 2.dp, tween(140), label = "switchKnob")
    Box(
        modifier = Modifier.size(width = 44.dp, height = 26.dp).clip(RoundedCornerShape(50))
            .background(if (checked) Color(0xFF34C759) else Color(0x5978788C))
    ) {
        Box(Modifier.padding(start = knob, top = 2.dp).size(22.dp).clip(CircleShape).background(Color.White))
    }
}

/**
 * A setting with a list of values: ◀ ▶ (or OK) changes it. Shows "‹ value ›".
 */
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
    val colors = LocalLauncherColors.current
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
            Text(title, color = colors.text, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = colors.subtext, fontSize = 11.sp, lineHeight = 14.sp)
        }
        if (focused) Icon(Icons.Rounded.ChevronLeft, null, tint = if (idx > 0) colors.text else colors.divider, modifier = Modifier.size(18.dp))
        Text(options.getOrNull(idx)?.second ?: "", color = if (focused) colors.text else colors.subtext, fontSize = 14.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal)
        if (focused) Icon(Icons.Rounded.ChevronRight, null, tint = if (idx < options.lastIndex) colors.text else colors.divider, modifier = Modifier.size(18.dp))
    }
}

/** Row in a pick-one list (wallpaper source, icon pack...): checkmark when selected. */
@Composable
fun CheckRow(
    title: String,
    selected: Boolean,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalLauncherColors.current
    RowShell(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.text, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = colors.subtext, fontSize = 11.sp)
        }
        if (selected) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(20.dp))
    }
}
