package com.telugutv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telugutv.app.ui.MainViewModel
import com.telugutv.app.ui.Screen
import com.telugutv.app.ui.components.TvButton
import com.telugutv.app.ui.theme.Accent
import com.telugutv.app.ui.theme.Bg
import com.telugutv.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun LoadingScreen() {
    Column(
        Modifier.fillMaxSize().background(Bg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("TELUGU TV", color = Accent, fontSize = 48.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
        Spacer(Modifier.height(28.dp))
        CircularProgressIndicator(color = Accent, strokeWidth = 4.dp, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(20.dp))
        Text("Loading channels…", color = Color.White, fontSize = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text("The first load can take a few seconds on slow internet.", color = TextSecondary, fontSize = 14.sp)
    }
}

@Composable
fun ErrorScreen(vm: MainViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(100)
        runCatching { focus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().background(Bg).padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("TELUGU TV", color = Accent, fontSize = 40.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
        Spacer(Modifier.height(24.dp))
        Text("Couldn't load channels", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            vm.ui.error ?: "The playlist is empty.",
            color = TextSecondary,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(text = "Retry", focusRequester = focus, onClick = { vm.loadPlaylist(force = true) })
            TvButton(text = "Use default playlist", onClick = { vm.resetPlaylistUrl() })
            TvButton(text = "Settings", onClick = { vm.navigate(Screen.SETTINGS) })
        }
    }
}
