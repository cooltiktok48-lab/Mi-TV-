package com.micinematic.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.LauncherProfileConfig
import kotlinx.coroutines.delay

/**
 * First-run welcome tour: name, look (glass and icon size), the permissions the launcher
 * can use, and making it the Home app. Every step can be skipped; all of it is in Settings later.
 */
@Composable
fun SetupFlow(
    profile: LauncherProfileConfig,
    isDefaultLauncher: Boolean,
    hasUsageAccess: Boolean,
    notificationAccessOn: Boolean,
    hasLocation: Boolean,
    onEditName: () -> Unit,
    update: ((LauncherProfileConfig) -> LauncherProfileConfig) -> Unit,
    openUsageAccess: () -> Unit,
    openNotificationAccess: () -> Unit,
    requestLocation: () -> Unit,
    openDefaultHome: () -> Unit,
    onFinish: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    BackHandler { if (step > 0) step-- }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        BlurredWallpaperLayer(dim = Color(0x99000000))
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
            label = "setupStep"
        ) { s ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.width(560.dp).glassShadow(30.dp).liquidGlass(RoundedCornerShape(30.dp), strong = true).padding(28.dp)
            ) {
                val first = remember { FocusRequester() }
                LaunchedEffect(s) { delay(150); runCatching { first.requestFocus() } }
                Text("Step ${s + 1} of 4", color = Color(0x99FFFFFF), fontSize = 12.sp)
                when (s) {
                    0 -> {
                        Text("Welcome", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Text("Press the center button to get started.", color = Color(0xCCFFFFFF), fontSize = 14.sp, textAlign = TextAlign.Center)
                        SetupButton("Your name: ${profile.name}", Icons.Rounded.Badge, Modifier, onClick = onEditName)
                        SetupButton("Continue", Icons.Rounded.ArrowForward, Modifier.focusRequester(first), primary = true) { step = 1 }
                    }
                    1 -> {
                        Text("Pick a look", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text("You can change all of this later in Settings > Appearance and Home Screen.", color = Color(0xCCFFFFFF), fontSize = 13.sp, textAlign = TextAlign.Center)
                        SetupChoice("Liquid Glass", "Clear glass with a bright rim", profile.glassStyle == "LIQUID", Modifier.focusRequester(first)) { update { it.copy(glassStyle = "LIQUID") } }
                        SetupChoice("Frosted Glass", "Classic soft blurred surface", profile.glassStyle == "FROSTED", Modifier) { update { it.copy(glassStyle = "FROSTED") } }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(132 to "Small", 154 to "Default", 176 to "Large").forEach { (w, label) ->
                                SetupChoice("Dock: $label", null, profile.tileWidthDp == w, Modifier.weight(1f)) { update { it.copy(tileWidthDp = w) } }
                            }
                        }
                        SetupButton("Continue", Icons.Rounded.ArrowForward, Modifier, primary = true) { step = 2 }
                    }
                    2 -> {
                        Text("Permissions", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text("Each one is optional and stays on this TV.", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                        SetupChoice("Usage Access", "Recent Apps shows apps you opened", hasUsageAccess, Modifier.focusRequester(first), onClick = openUsageAccess)
                        SetupChoice("Notification Access", "Shows the song playing in music apps", notificationAccessOn, Modifier, onClick = openNotificationAccess)
                        SetupChoice("Location", "Lists Wi-Fi networks and Bluetooth devices", hasLocation, Modifier, onClick = requestLocation)
                        SetupButton("Continue", Icons.Rounded.ArrowForward, Modifier, primary = true) { step = 3 }
                    }
                    else -> {
                        Text("Make it your Home screen", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (isDefaultLauncher) "All set. The Home button opens this launcher."
                            else "Choose MI CINEMATIC LAUNCHER in the TV's Home app list so the Home button opens it. The TV's own launcher stays installed.",
                            color = Color(0xCCFFFFFF), fontSize = 13.sp, textAlign = TextAlign.Center
                        )
                        if (!isDefaultLauncher) SetupButton("Set as Home app", Icons.Rounded.Home, Modifier.focusRequester(first), onClick = openDefaultHome)
                        SetupButton("Done", Icons.Rounded.Check, if (isDefaultLauncher) Modifier.focusRequester(first) else Modifier, primary = true, onClick = onFinish)
                    }
                }
                if (s < 3) Text("Skip for Now", color = Color(0x99FFFFFF), fontSize = 12.sp, modifier = Modifier.clickable(onClick = onFinish).padding(6.dp))
            }
        }
    }
}

@Composable
private fun SetupButton(label: String, icon: ImageVector, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier.fillMaxWidth().height(46.dp)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color.White else if (primary) Color(0xFF0A84FF) else Color(0x33FFFFFF))
            .clickable(onClick = onClick)
    ) {
        val fg = if (focused) Color(0xFF111111) else Color.White
        Text(label, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SetupChoice(title: String, subtitle: String?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) Color.White else Color(0x26FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (focused) Color(0xFF111111) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = if (focused) Color(0x99111111) else Color(0x99FFFFFF), fontSize = 12.sp)
        }
        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(20.dp))
    }
}
