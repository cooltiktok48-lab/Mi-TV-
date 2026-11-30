package com.micinematic.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.micinematic.launcher.data.AppDiscoveryRepository
import com.micinematic.launcher.data.DeviceImageItem
import com.micinematic.launcher.data.DynamicClockConfig
import com.micinematic.launcher.data.FolderRecord
import com.micinematic.launcher.data.InstalledTvApp
import java.io.File

/**
 * Icon-only circular or rounded-square frosted glass button (matches Photo 1 & Photo 4).
 */
@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 40.dp,
    iconSizeDp: Dp = 20.dp,
    shape: RoundedCornerShape = RoundedCornerShape(999.dp),
    containerColor: Color = Color(0x38FFFFFF),
    focusedContainerColor: Color = Color(0xFF38BDF8),
    iconTint: Color = Color.White,
    focusedIconTint: Color = Color.White,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1f,
        animationSpec = tween(150),
        label = "iconBtnScale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                when {
                    focused -> focusedContainerColor
                    selected -> focusedContainerColor.copy(alpha = 0.35f)
                    else -> containerColor
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else if (selected) focusedContainerColor else Color(0x28FFFFFF),
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) focusedIconTint else iconTint,
            modifier = Modifier.size(iconSizeDp)
        )
    }
}

@Composable
fun TvGlassButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = Color(0xFF38BDF8),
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

/**
 * iPhone Lock-Screen Depth Clock + Black Dynamic Island Pill (Photo 2: Screenshot_2026-11-30-04-27-08-87...jpg).
 *
 * Renders the black iPhone Dynamic Island pill above giant, tall, bold translucent iOS lock-screen
 * clock digits ("9:41" / "8:45") that sit in the middle depth layer BEHIND the main subjects
 * (e.g., behind Lord Ram and Goddess Sita!).
 */
@Composable
fun DynamicIslandClockPill(
    formattedTime: String,
    config: DynamicClockConfig,
    accentColor: Color,
    parallaxX: Float,
    mediaPlaying: Boolean = false,
    mediaTitle: String = "",
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shiftX = if (config.depthCoupled) parallaxX * -0.45f else 0f
    val isDepthStyle = config.style == "IPHONE_DEPTH"
    val parts = formattedTime.split(" ")
    val timeDigits = parts.firstOrNull() ?: formattedTime

    val resolvedWeight = when (config.fontWeightStyle) {
        "ULTRA_THIN" -> FontWeight.Thin
        "LIGHT" -> FontWeight.Light
        "MEDIUM" -> FontWeight.Medium
        else -> FontWeight.Bold
    }

    if (isDepthStyle) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
                .graphicsLayer {
                    translationX = shiftX
                    scaleX = if (focused) 1.03f else 1f
                    scaleY = if (focused) 1.03f else 1f
                }
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .clickable(onClick = onClick)
        ) {
            // Top iPhone Black Dynamic Island Capsule (Photo 2)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(28.dp)
                    .widthIn(min = 112.dp, max = 260.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xF204060A))
                    .border(
                        width = if (focused) 1.5.dp else 1.dp,
                        color = if (focused) Color.White else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (mediaPlaying) accentColor else Color(0xFF1E293B))
                    )
                    if (mediaPlaying && mediaTitle.isNotBlank()) {
                        Text(
                            text = mediaTitle,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF334155), CircleShape)
                        )
                    }
                }
            }

            // Giant iPhone Lock-Screen Depth Numerals (Photo 2: 9:41 behind the person)
            AnimatedContent(
                targetState = timeDigits,
                transitionSpec = {
                    when (config.animationStyle) {
                        "SLIDE" -> (slideInVertically { it / 3 } + fadeIn(tween(260))) togetherWith
                            (slideOutVertically { -it / 3 } + fadeOut(tween(200)))
                        "CRISP" -> fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                        else -> fadeIn(tween(320)) togetherWith fadeOut(tween(220))
                    }
                },
                label = "iphoneLockClock"
            ) { digits ->
                Text(
                    text = digits,
                    color = Color(0xFFFFF7ED).copy(alpha = (0.48f + config.glassAlpha * 0.42f).coerceIn(0.52f, 0.88f)),
                    fontSize = (132f * config.sizeScale).sp,
                    fontWeight = resolvedWeight,
                    letterSpacing = (-3).sp,
                    modifier = Modifier.offset(y = (-14).dp)
                )
            }
        }
    } else {
        val corner = config.cornerRadiusDp.dp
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
                    color = if (focused) Color.White else Color.White.copy(alpha = config.borderAlpha.coerceIn(0.12f, 0.5f)),
                    shape = RoundedCornerShape(corner)
                )
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            AnimatedContent(
                targetState = formattedTime,
                transitionSpec = {
                    when (config.animationStyle) {
                        "SLIDE" -> (slideInVertically { it / 2 } + fadeIn(tween(260))) togetherWith
                            (slideOutVertically { -it / 2 } + fadeOut(tween(200)))
                        "CRISP" -> fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                        else -> fadeIn(tween(320)) togetherWith fadeOut(tween(220))
                    }
                },
                label = "glassPillClock"
            ) { time ->
                Text(
                    text = time,
                    color = Color.White,
                    fontSize = (20f * config.sizeScale).sp,
                    fontWeight = resolvedWeight,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Curated 3D Frosted Glass Color Themes (Photo 3 & Photo 4).
 */
fun resolveTvOsPresetColors(presetKey: String, autoBrandHex: Long): Pair<Color, Color> {
    val theme = presetKey.substringBefore(":", "AUTO")
    return when (theme) {
        "OBSIDIAN" -> Color(0xFF334155) to Color(0xFF0B0F19)
        "CRIMSON" -> Color(0xFFEF4444) to Color(0xFF1E0B10)
        "GOLD" -> Color(0xFFF59E0B) to Color(0xFF231709)
        "SAPPHIRE" -> Color(0xFF38BDF8) to Color(0xFF0B192C)
        "EMERALD" -> Color(0xFF10B981) to Color(0xFF07221B)
        "VIOLET" -> Color(0xFF8B5CF6) to Color(0xFF19102C)
        "ROSE" -> Color(0xFFEC4899) to Color(0xFF280B1E)
        else -> {
            val glow = Color(autoBrandHex)
            val base = Color(0xFF0D1322)
            glow to base
        }
    }
}

/**
 * 3D Frosted-Glass Squircle App Tile (Exact match to Photo 3 `Screenshot_2026-11-30-04-26-06-48...jpg`
 * and Photo 4 `file_00000000b3648211a197a67528b73f3e_3f823063.png`).
 *
 * Features:
 * - Translucent dark frosted acrylic squircle with 3D diagonal specular rim
 * - Radial inner brand glow behind the centered colorful 3D app emblem
 * - Clean single-line app label inside the lower portion of the card
 * - Bright glowing cyan/white neon focus border & halo on D-pad selection (like the YouTube tile in Photo 4)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTileCard(
    app: InstalledTvApp,
    appRepo: AppDiscoveryRepository,
    iconSizeDp: Int,
    showLabel: Boolean,
    selectedOnlyLabels: Boolean = false,
    iconShapeStyle: String = "TVOS_SQUIRCLE",
    tvOsGlossSheen: Boolean = true,
    customPreset: String? = null,
    accentColor: Color = Color(0xFF38BDF8),
    isFavorite: Boolean = false,
    isExternallyFocused: Boolean = false,
    onFocused: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val activeFocus = focused || isExternallyFocused

    val scale by animateFloatAsState(
        targetValue = if (activeFocus) 1.08f else 1f,
        animationSpec = tween(170),
        label = "tileScale"
    )
    val liftY by animateFloatAsState(
        targetValue = if (activeFocus) -5f else 0f,
        animationSpec = tween(170),
        label = "tileLift"
    )

    val iconBitmap = remember(app.packageName, app.iconDrawable) {
        app.iconDrawable?.let { runCatching { appRepo.drawableToBitmap(it).asImageBitmap() }.getOrNull() }
    }
    val bannerBitmap = remember(app.packageName, app.bannerDrawable) {
        app.bannerDrawable?.let { runCatching { appRepo.drawableToBitmap(it).asImageBitmap() }.getOrNull() }
    }

    val presetStr = customPreset.orEmpty()
    val fitMode = presetStr.substringAfter(":", "AUTO")
    val (brandGlow, darkBase) = remember(presetStr, app.dominantColorHex) {
        resolveTvOsPresetColors(presetStr, app.dominantColorHex)
    }

    val tileWidth: Dp = (iconSizeDp * 1.48f).dp
    val tileHeight: Dp = (iconSizeDp * 1.24f).dp
    val cornerRadius = 22.dp
    val neonFocusColor = Color(0xFF7DD3FC) // Glowing icy cyan-white neon focus rim from Photo 4

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(tileWidth)
            .height(tileHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftY
            }
            .then(
                if (activeFocus) {
                    Modifier.shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(cornerRadius),
                        ambientColor = neonFocusColor,
                        spotColor = neonFocusColor
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        brandGlow.copy(alpha = if (activeFocus) 0.58f else 0.40f),
                        darkBase.copy(alpha = 0.88f),
                        Color(0xE6080C15)
                    )
                )
            )
            .border(
                width = if (activeFocus) 2.5.dp else 1.2.dp,
                brush = if (activeFocus) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White,
                            neonFocusColor,
                            Color.White
                        )
                    )
                } else {
                    // Photo 3 3D Frosted Acrylic Specular Bevel Rim
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.24f)
                        )
                    )
                },
                shape = RoundedCornerShape(cornerRadius)
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // Photo 3 Diagonal Frosted Glass Acrylic Sheen
        if (tvOsGlossSheen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (activeFocus) 0.22f else 0.14f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.25f)
                            )
                        )
                    )
            )
        }

        val hasCustomFile = app.customIconFilePath != null && File(app.customIconFilePath).exists()
        if (hasCustomFile && fitMode == "COVER") {
            AsyncImage(
                model = File(app.customIconFilePath!!),
                contentDescription = app.displayLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (fitMode == "COVER" && bannerBitmap != null) {
            Image(
                bitmap = bannerBitmap,
                contentDescription = app.displayLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Centered 3D Emblem + Inside-Bottom Clean Label (Exact match to Photo 4 dock tiles)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size((iconSizeDp * 0.62f).dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    when {
                        hasCustomFile -> {
                            AsyncImage(
                                model = File(app.customIconFilePath!!),
                                contentDescription = app.displayLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        fitMode == "MONOGRAM" -> {
                            Text(
                                text = app.displayLabel.take(2).uppercase(),
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        iconBitmap != null -> {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = app.displayLabel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Text(
                                text = app.displayLabel.take(2).uppercase(),
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (showLabel && (!selectedOnlyLabels || activeFocus)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = app.displayLabel,
                        color = if (activeFocus) Color.White else Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        fontWeight = if (activeFocus) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * The dedicated 8th tile on the right end of the Home Dock (Photo 4: 9-dots grid icon + "All Apps").
 */
@Composable
fun AllAppsDockTile(
    iconSizeDp: Int,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = tween(170),
        label = "allAppsScale"
    )
    val liftY by animateFloatAsState(
        targetValue = if (focused) -5f else 0f,
        animationSpec = tween(170),
        label = "allAppsLift"
    )
    val tileWidth: Dp = (iconSizeDp * 1.48f).dp
    val tileHeight: Dp = (iconSizeDp * 1.24f).dp
    val cornerRadius = 22.dp
    val neonFocusColor = Color(0xFF7DD3FC)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(tileWidth)
            .height(tileHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftY
            }
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1E293B).copy(alpha = if (focused) 0.72f else 0.50f),
                        Color(0xE60B0F1A)
                    )
                )
            )
            .border(
                width = if (focused) 2.5.dp else 1.2.dp,
                brush = if (focused) {
                    Brush.linearGradient(listOf(Color.White, neonFocusColor, Color.White))
                } else {
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.38f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.22f)
                        )
                    )
                },
                shape = RoundedCornerShape(cornerRadius)
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = "All Apps",
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size((iconSizeDp * 0.48f).dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "All Apps",
                color = if (focused) Color.White else Color(0xFFE2E8F0),
                fontSize = 12.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Small section switcher (Home / All Apps / Watchlist / Settings). Unobtrusive text chips that
 * stay reachable with the D-pad; the selected section is underlined, the focused one lit up.
 */
@Composable
fun BottomPageSliderDots(
    activeIndex: Int,
    pageCount: Int = 4,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labels: List<String> = listOf("Home", "All Apps", "Watchlist", "Settings")
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0x660B0F19))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        for (i in 0 until pageCount) {
            val isSelected = i == activeIndex
            var chipFocused by remember { mutableStateOf(false) }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (chipFocused) Color.White else Color.Transparent)
                    .onFocusChanged { chipFocused = it.isFocused }
                    .focusable()
                    .clickable { onSelectPage(i) }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = labels.getOrElse(i) { "${i + 1}" },
                    color = when {
                        chipFocused -> Color(0xFF090D16)
                        isSelected -> Color.White
                        else -> Color.White.copy(alpha = 0.55f)
                    },
                    fontSize = 11.sp,
                    fontWeight = if (isSelected || chipFocused) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(if (isSelected) 16.dp else 0.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (chipFocused) Color(0xFF090D16) else Color.White)
                )
            }
        }
    }
}

/**
 * Complete 3D Frosted Glass & tvOS App Icon Customization Studio.
 */
@Composable
fun TvAppCustomizationDialog(
    app: InstalledTvApp,
    appRepo: AppDiscoveryRepository,
    iconSizeDp: Int,
    iconShapeStyle: String,
    tvOsGlossSheen: Boolean,
    currentPreset: String?,
    isFavorite: Boolean,
    isHidden: Boolean,
    folders: List<FolderRecord>,
    accentColor: Color,
    onLaunchApp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveFavorite: (Int) -> Unit,
    onPickLocalCustomIcon: () -> Unit,
    onOpenSystemIconPicker: () -> Unit,
    onSelectIconPreset: (String) -> Unit,
    onRestoreDefaultIcon: () -> Unit,
    onRenameApp: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeTheme = currentPreset?.substringBefore(":", "AUTO") ?: "AUTO"
    val activeFit = currentPreset?.substringAfter(":", "AUTO") ?: "AUTO"

    val themes = remember {
        listOf(
            "AUTO" to "Auto Brand Glow",
            "OBSIDIAN" to "3D Dark Glass",
            "CRIMSON" to "Crimson Glow",
            "GOLD" to "Golden Amber",
            "SAPPHIRE" to "Sapphire Neon",
            "EMERALD" to "Emerald Glass",
            "VIOLET" to "Cyber Violet",
            "ROSE" to "Sunset Rose"
        )
    }
    val fitModes = remember {
        listOf(
            "AUTO" to "3D Frosted Squircle",
            "EMBLEM" to "Centered 3D Logo",
            "COVER" to "Full-Bleed Artwork",
            "MONOGRAM" to "Minimal Monogram"
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE605070C))
            .padding(28.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF80B101B))
                .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(26.dp))
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    AppTileCard(
                        app = app,
                        appRepo = appRepo,
                        iconSizeDp = iconSizeDp.coerceIn(64, 78),
                        showLabel = true,
                        iconShapeStyle = iconShapeStyle,
                        tvOsGlossSheen = tvOsGlossSheen,
                        customPreset = currentPreset,
                        accentColor = accentColor,
                        isFavorite = isFavorite,
                        onClick = onLaunchApp
                    )
                    Column {
                        Text(
                            text = "3D Glass Icon Studio · ${app.displayLabel}",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = app.packageName,
                            color = Color(0x99CBD5E1),
                            fontSize = 12.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvGlassButton("Launch App", selected = true, accentColor = accentColor, onClick = onLaunchApp)
                    TvGlassButton("Done", accentColor = accentColor, onClick = onDismiss)
                }
            }

            Text("1. Custom Icon Image (Local TV Storage / USB or System Picker):", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvGlassButton("Browse TV Gallery Image", selected = true, accentColor = accentColor, onClick = onPickLocalCustomIcon)
                TvGlassButton("System File Picker", accentColor = accentColor, onClick = onOpenSystemIconPicker)
                if (app.customIconFilePath != null || currentPreset != null) {
                    TvGlassButton("Restore Default Icon", danger = true, accentColor = accentColor, onClick = onRestoreDefaultIcon)
                }
            }

            Text("2. 3D Frosted Glass Glow Theme:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(themes, key = { it.first }) { (themeCode, label) ->
                    val (swatchColor, _) = resolveTvOsPresetColors("$themeCode:$activeFit", app.dominantColorHex)
                    TvGlassButton(
                        label = label,
                        selected = activeTheme == themeCode,
                        accentColor = swatchColor
                    ) {
                        onSelectIconPreset("$themeCode:$activeFit")
                    }
                }
            }

            Text("3. Icon Layout Mode:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(fitModes, key = { it.first }) { (fitCode, label) ->
                    TvGlassButton(
                        label = label,
                        selected = activeFit == fitCode,
                        accentColor = accentColor
                    ) {
                        onSelectIconPreset("$activeTheme:$fitCode")
                    }
                }
            }

            Text("4. Home Dock, Label & Visibility:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvGlassButton(
                    label = if (isFavorite) "★ Unpin Favorite" else "☆ Pin to Home Dock",
                    selected = isFavorite,
                    accentColor = accentColor,
                    onClick = onToggleFavorite
                )
                if (isFavorite) {
                    TvGlassButton("← Move Left", accentColor = accentColor) { onMoveFavorite(-1) }
                    TvGlassButton("Move Right →", accentColor = accentColor) { onMoveFavorite(1) }
                }
                TvGlassButton("Rename App", accentColor = accentColor, onClick = onRenameApp)
                TvGlassButton(
                    label = if (isHidden) "Unhide App" else "Hide App",
                    danger = !isHidden,
                    accentColor = accentColor,
                    onClick = onToggleHidden
                )
            }

            if (folders.isNotEmpty()) {
                Text("5. Assign to App Folders:", color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        val inFolder = app.packageName in folder.packages
                        TvGlassButton(
                            label = "${if (inFolder) "✓ " else "+ "}${folder.name}",
                            selected = inFolder,
                            accentColor = accentColor
                        ) {
                            onToggleFolder(folder.id)
                        }
                    }
                }
            }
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
