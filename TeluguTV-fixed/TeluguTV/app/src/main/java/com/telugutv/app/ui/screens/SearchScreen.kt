package com.telugutv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telugutv.app.ui.MainViewModel
import com.telugutv.app.ui.components.ChannelGrid
import com.telugutv.app.ui.theme.Accent
import com.telugutv.app.ui.theme.Bg
import com.telugutv.app.ui.theme.TextSecondary
import com.telugutv.app.util.ChannelFilter
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(vm: MainViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val channels = vm.ui.channels
    val results = remember(channels, query) { ChannelFilter.search(channels, query) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        delay(150)
        runCatching { focus.requestFocus() }
    }

    Column(Modifier.fillMaxSize().background(Bg).padding(top = 24.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = Accent, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(14.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 20.sp, color = Color.White),
                placeholder = { Text("Search by channel name or category (e.g. ETV, Movies)", color = TextSecondary) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.moveFocus(FocusDirection.Down) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Color(0xFF555555),
                    cursorColor = Accent,
                ),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        Text(
            if (query.isBlank()) "All channels (${results.size}) – start typing to filter"
            else "${results.size} result(s) for \"$query\"",
            color = TextSecondary,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 96.dp, top = 8.dp, bottom = 4.dp),
        )
        if (results.isEmpty()) {
            Text(
                "No matching channels in the playlist.",
                color = Color.White,
                fontSize = 18.sp,
                modifier = Modifier.padding(start = 96.dp, top = 20.dp),
            )
        } else {
            ChannelGrid(
                channels = results,
                favourites = vm.favourites,
                onPlay = { vm.playChannel(it, results, if (query.isBlank()) "All Channels" else "Search: $query") },
                onToggleFavourite = { vm.toggleFavourite(it) },
            )
        }
    }
}
