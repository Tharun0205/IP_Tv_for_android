package com.telugutv.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.telugutv.app.ui.MainViewModel
import com.telugutv.app.ui.Screen
import com.telugutv.app.ui.screens.ErrorScreen
import com.telugutv.app.ui.screens.HomeScreen
import com.telugutv.app.ui.screens.LoadingScreen
import com.telugutv.app.ui.screens.PlayerScreen
import com.telugutv.app.ui.screens.SearchScreen
import com.telugutv.app.ui.screens.SettingsScreen
import com.telugutv.app.ui.theme.Bg
import com.telugutv.app.ui.theme.TeluguTvTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            // Normalise the layout to a 960dp-wide canvas on every TV (720p, 1080p, 4K),
            // so cards and text look the same size everywhere.
            val dm = LocalContext.current.resources.displayMetrics
            val density = Density(
                density = maxOf(dm.widthPixels, dm.heightPixels) / 960f,
                fontScale = 1f,
            )
            CompositionLocalProvider(LocalDensity provides density) {
                TeluguTvTheme { AppRoot(vm) }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.events.collect { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    BackHandler(enabled = vm.screen != Screen.HOME) { vm.onBack() }

    Surface(modifier = Modifier.fillMaxSize(), color = Bg, contentColor = Color.White) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            when (vm.screen) {
                Screen.PLAYER -> PlayerScreen(vm)
                Screen.SETTINGS -> SettingsScreen(vm)
                Screen.SEARCH -> SearchScreen(vm)
                Screen.HOME -> when {
                    vm.ui.loading -> LoadingScreen()
                    vm.ui.channels.isEmpty() -> ErrorScreen(vm)
                    else -> HomeScreen(vm)
                }
            }
        }
    }
}
