package com.telugutv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telugutv.app.data.Channel
import com.telugutv.app.ui.MainViewModel
import com.telugutv.app.ui.Screen
import com.telugutv.app.ui.components.ChannelCard
import com.telugutv.app.ui.components.ChannelGrid
import com.telugutv.app.ui.components.TvButton
import com.telugutv.app.ui.theme.Accent
import com.telugutv.app.ui.theme.Bg
import com.telugutv.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private val TABS = listOf("Home", "Favourites", "Telugu", "English", "Movies", "All")

@Composable
fun HomeScreen(vm: MainViewModel) {
    val ui = vm.ui
    val favs = vm.favourites
    val channels = ui.channels

    val tabFocus = remember { FocusRequester() }
    val initialTab = remember { vm.homeTab }
    LaunchedEffect(Unit) {
        delay(100)
        runCatching { tabFocus.requestFocus() }
    }

    val favChannels = remember(channels, favs) { channels.filter { it.id in favs } }
    val telugu = remember(channels) { channels.filter { it.language == "Telugu" } }
    val english = remember(channels) { channels.filter { it.language == "English" } }
    val movies = remember(channels) {
        channels.filter { ch -> ch.categories.any { it.contains("movie", ignoreCase = true) } }
    }
    val entertainment = remember(channels) {
        channels.filter { ch -> ch.categories.any { it.contains("entertainment", ignoreCase = true) } }
    }
    // Other categories that actually exist in the playlist (largest first).
    val others = remember(channels) {
        channels
            .flatMap { ch -> ch.categories.map { it to ch } }
            .groupBy({ it.first }, { it.second })
            .filterKeys { !it.contains("movie", true) && !it.contains("entertainment", true) }
            .entries
            .sortedByDescending { it.value.size }
            .take(6)
            .map { it.key to it.value }
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        TopBar(vm, tabFocus, initialTab)
        when (vm.homeTab) {
            0 -> HomeRows(vm, channels, favChannels, telugu, english, movies, entertainment, others, favs)
            1 -> GridSection(
                "Favourites", favChannels, favs, vm,
                "No favourites yet. Hold OK on a channel (or press ▶ while watching) to add one.",
            )
            2 -> GridSection("Telugu", telugu, favs, vm, "No Telugu channels loaded.")
            3 -> GridSection("English", english, favs, vm, "No English channels loaded.")
            4 -> GridSection("Movies", movies, favs, vm, "No movie channels in this playlist.")
            else -> GridSection("All Channels", channels, favs, vm, "No channels.")
        }
    }
}

@Composable
private fun TopBar(vm: MainViewModel, tabFocus: FocusRequester, initialTab: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("TELUGU TV", color = Accent, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Spacer(Modifier.width(16.dp))
        TABS.forEachIndexed { i, label ->
            TvButton(
                text = label,
                selected = vm.homeTab == i,
                focusRequester = if (i == initialTab) tabFocus else null,
                onFocused = { vm.homeTab = i },
                onClick = { vm.homeTab = i },
            )
            Spacer(Modifier.width(6.dp))
        }
        Spacer(Modifier.weight(1f))
        if (vm.ui.refreshing) {
            Text("Updating…", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.width(12.dp))
        }
        TvButton(icon = Icons.Filled.Search, text = null, onClick = { vm.navigate(Screen.SEARCH) })
        Spacer(Modifier.width(6.dp))
        TvButton(icon = Icons.Filled.Settings, text = null, onClick = { vm.navigate(Screen.SETTINGS) })
    }
}

@Composable
private fun GridSection(
    title: String,
    channels: List<Channel>,
    favs: Set<String>,
    vm: MainViewModel,
    emptyText: String,
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            "$title (${channels.size})",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 48.dp, top = 8.dp),
        )
        if (channels.isEmpty()) {
            Text(
                emptyText,
                color = TextSecondary,
                fontSize = 16.sp,
                modifier = Modifier.padding(start = 48.dp, top = 24.dp, end = 48.dp),
            )
        } else {
            ChannelGrid(
                channels = channels,
                favourites = favs,
                onPlay = { vm.playChannel(it, channels, title) },
                onToggleFavourite = { vm.toggleFavourite(it) },
            )
        }
    }
}

@Composable
private fun HomeRows(
    vm: MainViewModel,
    all: List<Channel>,
    favChannels: List<Channel>,
    telugu: List<Channel>,
    english: List<Channel>,
    movies: List<Channel>,
    entertainment: List<Channel>,
    others: List<Pair<String, List<Channel>>>,
    favs: Set<String>,
) {
    var hero by remember { mutableStateOf<Channel?>(null) }
    val onFocus: (Channel) -> Unit = { hero = it }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item(key = "hero") { Hero(hero, all.size) }
        if (favChannels.isNotEmpty()) {
            item(key = "row:fav") { ChannelRow("My Favourites", favChannels, favs, vm, onFocus) }
        }
        if (telugu.isNotEmpty()) {
            item(key = "row:tel") { ChannelRow("Telugu", telugu, favs, vm, onFocus) }
        }
        if (english.isNotEmpty()) {
            item(key = "row:eng") { ChannelRow("English", english, favs, vm, onFocus) }
        }
        if (movies.isNotEmpty()) {
            item(key = "row:movies") { ChannelRow("Movies", movies, favs, vm, onFocus) }
        }
        if (entertainment.isNotEmpty()) {
            item(key = "row:ent") { ChannelRow("Entertainment", entertainment, favs, vm, onFocus) }
        }
        items(others, key = { "cat:" + it.first }) { (name, list) ->
            ChannelRow(name, list, favs, vm, onFocus)
        }
        item(key = "row:all") { ChannelRow("All Channels", all, favs, vm, onFocus) }
    }
}

@Composable
private fun Hero(channel: Channel?, total: Int) {
    Box(Modifier.fillMaxWidth().height(86.dp).padding(horizontal = 48.dp)) {
        Column(Modifier.align(Alignment.CenterStart)) {
            Text(
                channel?.name ?: "Welcome to TELUGU TV",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                if (channel != null) "${channel.subtitle}   •   OK to watch   •   Hold OK for favourite"
                else "$total channels loaded from your playlist",
                color = TextSecondary,
                fontSize = 14.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ChannelRow(
    title: String,
    channels: List<Channel>,
    favs: Set<String>,
    vm: MainViewModel,
    onFocus: (Channel) -> Unit,
) {
    Column {
        Text(
            "$title  (${channels.size})",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 48.dp, top = 4.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(channels, key = { it.id }) { ch ->
                ChannelCard(
                    channel = ch,
                    isFavourite = ch.id in favs,
                    onClick = { vm.playChannel(ch, channels, title) },
                    onToggleFavourite = { vm.toggleFavourite(ch) },
                    onFocused = { onFocus(ch) },
                    modifier = Modifier.width(200.dp),
                )
            }
        }
    }
}
