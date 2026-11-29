package com.micinematic.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.data.AppDiscoveryRepository
import com.micinematic.launcher.data.DeviceImageItem
import com.micinematic.launcher.data.DynamicClockConfig
import com.micinematic.launcher.data.InstalledTvApp
import java.io.File

@Composable
fun TvGlassButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = Color(0xFF3B82F6),
    danger: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = tween(160),
        label = "btnScale"
    )
    val bgColor = when {
        focused && danger -> Color(0xFFDC2626)
        focused -> accentColor
        danger -> Color(0x38DC2626)
        selected -> accentColor.copy(alpha = 0.36f)
        else -> Color(0x4D0D1526)
    }
    val borderColor = when {
        focused -> Color.White
        selected -> accentColor.copy(alpha = 0.8f)
        else -> Color(0x2EFFFFFF)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (focused) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TvToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onToggle: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) Color(0x333B82F6) else Color(0x420A101E))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onToggle)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, color = Color(0xB3CBD5E1), fontSize = 12.sp)
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) accentColor else Color(0x2EFFFFFF))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (checked) "ON" else "OFF",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TvStepperRow(
    title: String,
    valueText: String,
    accentColor: Color,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x420A101E))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = valueText, color = Color(0xFF93C5FD), fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvGlassButton(label = " - ", accentColor = accentColor, onClick = onDecrease)
            TvGlassButton(label = " + ", accentColor = accentColor, onClick = onIncrease)
        }
    }
}

@Composable
fun DynamicIslandClockPill(
    formattedTime: String,
    config: DynamicClockConfig,
    parallaxX: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val corner = config.cornerRadiusDp.dp
    val shiftX = if (config.depthCoupled) parallaxX * -0.45f else 0f

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = shiftX
                scaleX = if (focused) 1.05f else 1f
                scaleY = if (focused) 1.05f else 1f
            }
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF121A2E).copy(alpha = (config.glassAlpha + 0.14f).coerceIn(0.18f, 0.92f)),
                        Color(0xFF070B14).copy(alpha = (config.glassAlpha + 0.08f).coerceIn(0.14f, 0.9f))
                    )
                )
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = config.borderAlpha.coerceIn(0.08f, 0.5f)),
                shape = RoundedCornerShape(corner)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(
                horizontal = (22f * config.sizeScale).dp,
                vertical = (10f * config.sizeScale).dp
            )
    ) {
        AnimatedContent(
            targetState = formattedTime,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(200)) },
            label = "clockText"
        ) { timeStr ->
            Text(
                text = timeStr,
                color = Color.White,
                fontSize = (21f * config.sizeScale).sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@Composable
fun AppTileCard(
    app: InstalledTvApp,
    appRepo: AppDiscoveryRepository,
    iconSizeDp: Int,
    showLabel: Boolean,
    accentColor: Color,
    isFavorite: Boolean = false,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = tween(170),
        label = "appScale"
    )
    val bitmap = remember(app.packageName, app.iconDrawable) {
        app.iconDrawable?.let { runCatching { appRepo.drawableToBitmap(it).asImageBitmap() }.getOrNull() }
    }
    val tileWidth: Dp = (iconSizeDp + 48).dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(tileWidth)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (focused) accentColor.copy(alpha = 0.28f)
                else Color(0x7A090E1A)
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color(0x26FFFFFF),
                shape = RoundedCornerShape(20.dp)
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(iconSizeDp.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0E1525))
                .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
        ) {
            if (app.customIconFilePath != null && File(app.customIconFilePath).exists()) {
                AsyncImage(
                    model = File(app.customIconFilePath),
                    contentDescription = app.displayLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = app.displayLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(6.dp)
                )
            } else {
                Text(
                    text = app.displayLabel.take(2).uppercase(),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isFavorite) "★ ${app.displayLabel}" else app.displayLabel,
                color = if (focused) Color.White else Color(0xE6E2E8F0),
                fontSize = 12.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvOnScreenKeyboardDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    val keys = remember {
        listOf(
            "A", "B", "C", "D", "E", "F", "G", "H", "I", "J",
            "K", "L", "M", "N", "O", "P", "Q", "R", "S", "T",
            "U", "V", "W", "X", "Y", "Z", "0", "1", "2", "3",
            "4", "5", "6", "7", "8", "9"
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD905070C))
            .padding(36.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF50B101B))
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(24.dp))
                .padding(24.dp)
        ) {
            Text(text = title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF05070C))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = text.ifEmpty { placeholder },
                    color = if (text.isEmpty()) Color(0x80CBD5E1) else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(10),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(190.dp)
            ) {
                items(keys) { key ->
                    TvGlassButton(label = key, accentColor = accentColor) {
                        text += if (text.isEmpty() || text.endsWith(" ")) key else key.lowercase()
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TvGlassButton(label = "Space", accentColor = accentColor, modifier = Modifier.weight(1f)) {
                    text += " "
                }
                TvGlassButton(label = "Backspace", accentColor = accentColor) {
                    if (text.isNotEmpty()) text = text.dropLast(1)
                }
                TvGlassButton(label = "Clear", accentColor = accentColor) {
                    text = ""
                }
                TvGlassButton(label = "Cancel", accentColor = accentColor, onClick = onDismiss)
                TvGlassButton(label = "Save", selected = true, accentColor = accentColor) {
                    onConfirm(text.trim())
                }
            }
        }
    }
}

@Composable
fun LocalImagePickerDialog(
    title: String,
    hasPermission: Boolean,
    images: List<DeviceImageItem>,
    accentColor: Color,
    onRequestPermission: () -> Unit,
    onRefreshScan: () -> Unit,
    onOpenSystemPicker: () -> Unit,
    onSelectImage: (DeviceImageItem) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE005070C))
            .padding(32.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF50B101B))
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(24.dp))
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(text = title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Choose any photo stored locally on your Mi TV or USB drive (never uploaded).",
                        color = Color(0xB3CBD5E1),
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvGlassButton(label = "System Picker", accentColor = accentColor, onClick = onOpenSystemPicker)
                    TvGlassButton(label = "Refresh", accentColor = accentColor, onClick = onRefreshScan)
                    TvGlassButton(label = "Close", accentColor = accentColor, onClick = onDismiss)
                }
            }

            if (!hasPermission) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x331E3A8A))
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Local Storage Permission Needed",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Grant storage access so Mi Cinematic Launcher can browse images in Pictures, Download, DCIM, or USB drives directly with your TV remote.",
                        color = Color(0xD9E2E8F0),
                        fontSize = 13.sp
                    )
                    TvGlassButton(
                        label = "Grant Storage Permission",
                        selected = true,
                        accentColor = accentColor,
                        onClick = onRequestPermission
                    )
                }
            } else if (images.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = "No local images found on TV storage yet. Copy JPG/PNG photos into Pictures or Download, or try System Picker.",
                        color = Color(0xB3CBD5E1),
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(images, key = { it.id }) { img ->
                        var focused by remember { mutableStateOf(false) }
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0E1525))
                                .border(
                                    if (focused) 2.dp else 1.dp,
                                    if (focused) Color.White else Color(0x26FFFFFF),
                                    RoundedCornerShape(16.dp)
                                )
                                .onFocusChanged { focused = it.isFocused }
                                .focusable()
                                .clickable { onSelectImage(img) }
                        ) {
                            AsyncImage(
                                model = img.uri,
                                contentDescription = img.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            )
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = img.displayName,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = img.folderName,
                                    color = Color(0x99CBD5E1),
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
