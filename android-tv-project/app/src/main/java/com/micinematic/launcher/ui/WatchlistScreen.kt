package com.micinematic.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.micinematic.launcher.data.InstalledTvApp
import com.micinematic.launcher.data.LauncherProfileConfig
import com.micinematic.launcher.data.WatchlistRecord

@Composable
fun WatchlistScreen(
    profile: LauncherProfileConfig,
    installedApps: List<InstalledTvApp>,
    accentColor: Color,
    onAddWatchlistItem: (title: String, app: InstalledTvApp, availability: String) -> Unit,
    onToggleWatchedItem: (String) -> Unit,
    onRemoveWatchlistItem: (String) -> Unit,
    onOpenApp: (String) -> Unit
) {
    var showAddStepTitle by remember { mutableStateOf(false) }
    var pendingTitle by remember { mutableStateOf("") }
    var showPickAppModal by remember { mutableStateOf(false) }
    var chosenAvailability by remember { mutableStateOf("INCLUDED") }
    var filterTag by remember { mutableStateOf("ALL") }

    val filteredList = remember(profile.watchlist, filterTag) {
        when (filterTag) {
            "WATCHED" -> profile.watchlist.filter { it.watched }
            "UNWATCHED" -> profile.watchlist.filter { !it.watched }
            "INCLUDED", "RENT", "BUY" -> profile.watchlist.filter { it.availability == filterTag }
            else -> profile.watchlist
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 66.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "Watchlist (${profile.watchlist.size})",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Your personal saved titles — opens directly in the original installed TV app.",
                        color = Color(0xB3CBD5E1),
                        fontSize = 13.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "ALL" to "All",
                        "UNWATCHED" to "To Watch",
                        "INCLUDED" to "Included",
                        "RENT" to "Rent",
                        "BUY" to "Buy",
                        "WATCHED" to "✓ Watched"
                    ).forEach { (code, label) ->
                        TvGlassButton(
                            label = label,
                            selected = filterTag == code,
                            accentColor = accentColor
                        ) { filterTag = code }
                    }
                    TvGlassButton(label = "+ Add Title", selected = true, accentColor = accentColor) {
                        pendingTitle = ""
                        chosenAvailability = "INCLUDED"
                        showAddStepTitle = true
                    }
                }
            }

            if (filteredList.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0x70070B14))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(24.dp))
                        .padding(32.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("No watchlist titles in this view", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Select '+ Add Title' to save movies or series with their installed streaming app.",
                            color = Color(0xB3CBD5E1),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredList, key = { it.id }) { item: WatchlistRecord ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0x90090E1A))
                                .border(1.dp, if (item.watched) Color(0x4410B981) else Color(0x24FFFFFF), RoundedCornerShape(18.dp))
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (item.watched) "✓ ${item.title}" else item.title,
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${item.appName.ifBlank { item.packageName }} · Availability: ${item.availability}${if (item.watched) " · Watched" else ""}",
                                    color = Color(0xB3CBD5E1),
                                    fontSize = 12.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TvGlassButton(label = "Open in ${item.appName.ifBlank { "App" }}", selected = true, accentColor = accentColor) {
                                    onOpenApp(item.packageName)
                                }
                                TvGlassButton(
                                    label = if (item.watched) "Mark Unwatched" else "✓ Watched",
                                    selected = item.watched,
                                    accentColor = Color(0xFF10B981)
                                ) {
                                    onToggleWatchedItem(item.id)
                                }
                                TvGlassButton(label = "Remove", danger = true) {
                                    onRemoveWatchlistItem(item.id)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddStepTitle) {
            TvOnScreenKeyboardDialog(
                title = "Add to Watchlist — Enter Title",
                initialValue = pendingTitle,
                placeholder = "Movie or show name",
                accentColor = accentColor,
                onDismiss = { showAddStepTitle = false },
                onConfirm = { entered ->
                    if (entered.isNotBlank()) {
                        pendingTitle = entered
                        showAddStepTitle = false
                        showPickAppModal = true
                    } else {
                        showAddStepTitle = false
                    }
                }
            )
        }

        if (showPickAppModal) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD905070C))
                    .padding(32.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xF50B101B))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Save \"$pendingTitle\"",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("1. Availability Tag (honest manual status):", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("INCLUDED", "RENT", "BUY", "UNKNOWN").forEach { tag ->
                            TvGlassButton(label = tag, selected = chosenAvailability == tag, accentColor = accentColor) {
                                chosenAvailability = tag
                            }
                        }
                    }

                    Text("2. Select Original Installed TV App:", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(installedApps.take(24), key = { it.packageName }) { app ->
                            TvGlassButton(label = app.displayLabel, accentColor = accentColor) {
                                onAddWatchlistItem(pendingTitle, app, chosenAvailability)
                                showPickAppModal = false
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TvGlassButton("Cancel", accentColor = accentColor) { showPickAppModal = false }
                    }
                }
            }
        }
    }
}
