package com.telugutv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telugutv.app.Constants
import com.telugutv.app.ui.MainViewModel
import com.telugutv.app.ui.components.TvButton
import com.telugutv.app.ui.theme.Accent
import com.telugutv.app.ui.theme.Bg
import com.telugutv.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    var urlText by rememberSaveable { mutableStateOf(vm.playlistUrl) }
    LaunchedEffect(vm.playlistUrl) { urlText = vm.playlistUrl }

    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "1.0.0"
    }
    val updated = vm.ui.updatedAt?.let {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(it))
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 48.dp, vertical = 24.dp),
    ) {
        Text("Settings", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)

        Section("Playlist")
        Text(
            "Default: ${Constants.DEFAULT_PLAYLIST_URL}",
            color = TextSecondary, fontSize = 13.sp,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = urlText,
            onValueChange = { urlText = it },
            singleLine = true,
            label = { Text("M3U playlist URL", color = TextSecondary) },
            textStyle = TextStyle(fontSize = 16.sp, color = Color.White),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Accent,
                unfocusedBorderColor = Color(0xFF555555),
                cursorColor = Accent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(text = "Use this playlist", onClick = { vm.updatePlaylistUrl(urlText) })
            TvButton(text = "Reset to default", onClick = { vm.resetPlaylistUrl() })
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(
                text = if (vm.ui.refreshing) "Refreshing…" else "Refresh playlist",
                icon = Icons.Filled.Refresh,
                onClick = { vm.loadPlaylist(force = true) },
            )
            TvButton(text = "Clear cache", onClick = { vm.clearCache() })
        }
        Spacer(Modifier.height(6.dp))
        Text(
            buildString {
                append("${vm.ui.channels.size} channels")
                if (updated != null) append("  •  updated $updated")
                if (vm.ui.fromCache) append("  •  from saved copy")
            },
            color = TextSecondary, fontSize = 13.sp,
        )

        Section("Playback")
        Text("Buffering – use \"Stable\" if your internet is slow.", color = TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(text = "Fast start", selected = vm.bufferMode == 0, onClick = { vm.updateBufferMode(0) })
            TvButton(text = "Balanced", selected = vm.bufferMode == 1, onClick = { vm.updateBufferMode(1) })
            TvButton(text = "Stable (slow internet)", selected = vm.bufferMode == 2, onClick = { vm.updateBufferMode(2) })
        }

        Section("About")
        Text("Telugu TV  •  version $version", color = Color.White, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "This app only plays the streams listed in the playlist you provide. It does not bypass " +
                "subscriptions, DRM, logins or geo-restrictions. Many free streams go offline or change " +
                "from time to time – that is normal.",
            color = TextSecondary, fontSize = 13.sp,
        )
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(22.dp))
    Text(title, color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}
