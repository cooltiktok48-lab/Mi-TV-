package com.micinematic.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Full on-screen keyboard for the remote: lower case, upper case and symbols, so Wi-Fi
 * passwords and place names can be typed. [password] shows dots except the last letter.
 */
@Composable
fun TvKeyboardDialog(
    title: String,
    initialValue: String = "",
    placeholder: String = "",
    password: Boolean = false,
    confirmLabel: String = "Done",
    emojiFirst: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    KeyLayer(Unit)
    var text by remember { mutableStateOf(initialValue) }
    var mode by remember { mutableIntStateOf(if (emojiFirst) 3 else 0) } // 0 abc, 1 ABC, 2 123, 3 emoji
    var reveal by remember { mutableStateOf(false) }
    val rows: List<List<String>> = when (mode) {
        0 -> listOf("1234567890", "qwertyuiop", "asdfghjkl@", "zxcvbnm.-_").map { r -> r.map { it.toString() } }
        1 -> listOf("1234567890", "QWERTYUIOP", "ASDFGHJKL@", "ZXCVBNM.-_").map { r -> r.map { it.toString() } }
        2 -> listOf("1234567890", "!#$%&*()+=", "?/:;'\"<>[]", "{}^~`|\\,€₹").map { r -> r.map { it.toString() } }
        else -> KEYBOARD_EMOJI
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }

    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(Color(0xCC000000))) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                .liquidGlass(RoundedCornerShape(28.dp), strong = true)
                .padding(22.dp)
        ) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            val shown = when {
                text.isEmpty() -> placeholder
                password && !reveal -> "•".repeat(text.length - 1) + text.last()
                else -> text
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x66000000))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp)
            ) { Text(shown, color = if (text.isEmpty()) Color(0x80FFFFFF) else Color.White, fontSize = 18.sp) }
            rows.forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEachIndexed { i, ch ->
                        Key(ch, Modifier.weight(1f).then(if (r == 1 && i == 0) Modifier.focusRequester(first) else Modifier)) {
                            text += ch
                            if (mode == 1) mode = 0
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Key(if (mode == 2) "abc" else if (mode == 1) "abc" else "ABC", Modifier.weight(1.2f)) { mode = if (mode == 0) 1 else 0 }
                Key("123#", Modifier.weight(1.2f)) { mode = 2 }
                Key("😀", Modifier.weight(1f)) { mode = 3 }
                Key("Space", Modifier.weight(3f)) { text += " " }
                Key("⌫", Modifier.weight(1.2f)) {
                    if (text.isNotEmpty()) {
                        // Delete a whole emoji / character, not half of one.
                        val it = java.text.BreakIterator.getCharacterInstance(); it.setText(text)
                        text = text.substring(0, it.preceding(text.length).coerceAtLeast(0))
                    }
                }
                if (password) Key(if (reveal) "Hide" else "Show", Modifier.weight(1.2f)) { reveal = !reveal }
                Key("Cancel", Modifier.weight(1.5f), onClick = onDismiss)
                Key(confirmLabel, Modifier.weight(1.5f), strong = true) { onConfirm(text) }
            }
        }
    }
}

@Composable
private fun Key(label: String, modifier: Modifier, strong: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.height(40.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    focused -> Color.White
                    strong -> Color(0xFF0A84FF)
                    else -> Color(0x26FFFFFF)
                }
            )
            .clickable(onClick = onClick)
    ) {
        Text(label, color = if (focused) Color(0xFF111111) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Four-digit PIN pad (Kids Mode). */
@Composable
fun PinDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    KeyLayer(Unit)
    var pin by remember { mutableStateOf("") }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
    LaunchedEffect(pin) { if (pin.length == 4) { delay(150); onDone(pin); pin = "" } }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(Color(0xCC000000))) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.width(340.dp).liquidGlass(RoundedCornerShape(28.dp), strong = true).padding(22.dp)
        ) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color(0xB3FFFFFF), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    Box(Modifier.size(14.dp).clip(RoundedCornerShape(50)).background(if (i < pin.length) Color.White else Color(0x40FFFFFF)))
                }
            }
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "✕")).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { c, k ->
                        Key(k, Modifier.size(70.dp, 48.dp).then(if (r == 0 && c == 0) Modifier.focusRequester(first) else Modifier)) {
                            when (k) {
                                "⌫" -> pin = pin.dropLast(1)
                                "✕" -> onDismiss()
                                else -> if (pin.length < 4) pin += k
                            }
                        }
                    }
                }
            }
        }
    }
}

private val KEYBOARD_EMOJI: List<List<String>> = listOf(
    listOf("❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "⭐", "✨"),
    listOf("🦊", "🐼", "🐯", "🦁", "🐨", "🐶", "🐱", "🐸", "🐧", "🦄"),
    listOf("🌸", "🌻", "🍀", "🌙", "☀️", "🌊", "🔥", "⚡", "❄️", "🌈"),
    listOf("🍿", "🎬", "🎮", "🎧", "⚽", "🏏", "🚀", "🪔", "🎉", "😀")
)
